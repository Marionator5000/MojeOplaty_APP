package io.github.marionator5000.rachunki.kopia

import io.github.marionator5000.rachunki.kopia.PowodBleduDysku.BRAK_DOSTEPU
import io.github.marionator5000.rachunki.kopia.PowodBleduDysku.BRAK_MIEJSCA
import io.github.marionator5000.rachunki.kopia.PowodBleduDysku.BRAK_SIECI
import io.github.marionator5000.rachunki.kopia.PowodBleduDysku.INNY
import io.github.marionator5000.rachunki.kopia.PowodBleduDysku.NIE_MA_PLIKU
import io.github.marionator5000.rachunki.kopia.PowodBleduDysku.ZAJETY
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class DyskTest {
    private val serwer = SztucznyDysk()
    private val zgoda = SztucznaZgoda(serwer)
    private fun dysk(adres: String = serwer.adres, test: Boolean = false) = Dysk(zgoda, KlientDysku(adres, tylkoHttps = false), "Moje Opłaty – kopie", if (test) "test-moje-oplaty" else "moje-oplaty")
    private val dysk = dysk()

    @After fun stop() = serwer.close()

    private fun blad(praca: suspend () -> Unit): BladDysku {
        val e = runBlocking { runCatching { praca() } }.exceptionOrNull()
        assertTrue("oczekiwano BladDysku, jest $e", e is BladDysku)
        return e as BladDysku
    }

    @Test fun `folder powstaje raz, a kopia do niego trafia`() = runBlocking {
        dysk.wyslijKopie("moje-oplaty-2026-12-31-1200.json", "{\"a\":\"zażółć\"}", 977)
        dysk.wyslijKopie("moje-oplaty-2026-12-31-1300.json", "{}", 978)
        val folder = serwer.pliki.single { it.typ == "application/vnd.google-apps.folder" }
        assertEquals("Moje Opłaty – kopie", folder.nazwa)
        assertEquals(listOf(folder.id, folder.id), serwer.kopie().map { it.rodzic })
        assertEquals("{\"a\":\"zażółć\"}", serwer.kopie()[0].tresc.decodeToString())
    }

    @Test fun `folder w koszu nie jest używany`() = runBlocking {
        dysk.wyslijKopie("moje-oplaty-2026-12-31-1200.json", "{}", 1)
        val stary = serwer.pliki.first().also { it.wKoszu = true }
        dysk.wyslijKopie("moje-oplaty-2026-12-31-1300.json", "{}", 1)
        assertFalse(serwer.kopie().last().rodzic == stary.id)
    }

    @Test fun `lista zbiera wszystkie strony, od najnowszej, i pomija obce pliki`() = runBlocking {
        for (i in 1..5) serwer.dodaj("moje-oplaty-2026-12-0$i-1200.json", kiedy = Instant.parse("2026-12-0${i}T11:00:00Z"))
        serwer.dodaj("test-moje-oplaty-2026-12-31-1200.json")
        serwer.dodaj("moje-oplaty-start.json")
        serwer.dodaj("moje-oplaty-2026-12-30-1200.json").wKoszu = true
        dysk.wyslijKopie("moje-oplaty-2026-12-31-1200.json", "{}", 977)
        serwer.odmawiaj = Regex("contains")
        val lista = dysk.kopie()
        assertEquals(listOf("31", "05", "04", "03", "02", "01"), lista.map { it.nazwa.substring(20, 22) })
        assertEquals(listOf(977, null), lista.take(2).map { it.rachunkow })
        assertEquals(listOf("test-moje-oplaty-2026-12-31-1200.json"), dysk(test = true).kopie().map { it.nazwa })
    }

    @Test fun `pobranie oddaje treść`() = runBlocking {
        val f = serwer.dodaj("moje-oplaty-2026-12-31-1200.json", "zażółć")
        assertEquals("zażółć", dysk.pobierz(f.id).readBytes().decodeToString())
    }

    @Test fun `CSV jest zawsze jeden`() = runBlocking {
        dysk.wyslijCsv("a;1"); dysk.wyslijCsv("a;2")
        assertEquals(listOf("moje-oplaty.csv" to "a;2"), serwer.pliki.filter { it.typ == "text/csv" }.map { it.nazwa to it.tresc.decodeToString() })
    }

    @Test fun `inna suma kontrolna na Dysku to błąd`() {
        serwer.psujSume = true
        assertEquals(INNY, blad { dysk.wyslijKopie("moje-oplaty-2026-12-31-1200.json", "{}", 1) }.powod)
    }

    @Test fun `wygasły token jest odświeżany raz`() = runBlocking {
        zgoda.wydawany = "stary"
        assertEquals(emptyList<KopiaNaDysku>(), dysk.kopie())
        assertEquals(listOf("stary"), zgoda.uniewaznione)
        serwer.token = "nikt-go-nie-zna"
        zgoda.wynik = WynikZgody.Token("zly")
        assertEquals(BRAK_DOSTEPU, blad { dysk.kopie() }.powod)
        assertEquals("dokładnie jedno ponowienie", 4, serwer.zapytania.size)
    }

    @Test fun `każdy rodzaj błędu ma swój powód`() {
        val przypadki = listOf(
            Triple(403, "storageQuotaExceeded", BRAK_MIEJSCA), Triple(403, "insufficientFilePermissions", BRAK_DOSTEPU), Triple(403, "userRateLimitExceeded", ZAJETY),
            Triple(403, "rateLimitExceeded", ZAJETY), Triple(429, "rateLimitExceeded", ZAJETY), Triple(500, "backendError", ZAJETY), Triple(503, "x", ZAJETY),
            Triple(404, "notFound", NIE_MA_PLIKU), Triple(400, "badRequest", INNY), Triple(403, "accessNotConfigured", INNY),
        )
        for ((kod, powod, oczekiwany) in przypadki) {
            repeat(2) { serwer.bledy += Triple(Regex("GET"), kod, powod) }
            assertEquals("$kod $powod", oczekiwany, blad { dysk.kopie() }.powod)
            serwer.bledy.clear()
        }
        assertEquals(BRAK_SIECI, blad { dysk("http://127.0.0.1:1").kopie() }.powod)
    }

    @Test fun `błąd nie zawiera tokenu ani adresu konta`() {
        serwer.bledy += Triple(Regex("GET"), 400, "badRequest")
        val e = blad { dysk.kopie() }
        val calosc = e.stackTraceToString() + WynikZgody.Token("dobry-token")
        assertFalse(calosc, "dobry-token" in calosc || "example.com" in calosc || "Tajna" in calosc)
        assertTrue(calosc, "400 badRequest" in calosc)
    }

    @Test fun `brak zgody przerywa przed połączeniem`() {
        zgoda.wynik = WynikZgody.Niedostepna("ApiException 7")
        assertTrue(runBlocking { runCatching { dysk.kopie() } }.exceptionOrNull() is BrakZgodyGoogle)
        assertEquals(0, serwer.zapytania.size)
    }

    @Test fun `poza testami klient odmawia połączenia bez HTTPS`() {
        val e = blad { Dysk(zgoda, KlientDysku(serwer.adres), "f", "moje-oplaty").kopie() }
        assertEquals(INNY, e.powod)
        assertEquals(0, serwer.zapytania.size)
    }

    @Test fun `adres konta przychodzi z Dysku`() = runBlocking { assertEquals("osoba@example.com", dysk.konto()) }
}
