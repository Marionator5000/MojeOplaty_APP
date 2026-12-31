package io.github.marionator5000.rachunki.kopia

import android.app.Application
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import io.github.marionator5000.rachunki.dane.BazaOplat
import io.github.marionator5000.rachunki.dane.DaneRepozytorium
import io.github.marionator5000.rachunki.dane.PRZYKLAD
import io.github.marionator5000.rachunki.logi.DziennikDoTestow
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class KopiaRepozytoriumTest {
    private class Pamiec : PamiecKopii {
        override val zapis = MutableStateFlow(ZapisKopii(polaczono = true))
        override suspend fun zmien(jak: (ZapisKopii) -> ZapisKopii) = zapis.update(jak)
        val teraz get() = zapis.value
    }

    private class Plan : PlanKopii {
        val wezwania = mutableListOf<String>()
        override fun zaPiecMinut() { wezwania += "za 5 minut" }
        override fun jesliNieMa() { wezwania += "jeśli nie ma" }
    }

    private val baza = Room.inMemoryDatabaseBuilder<BazaOplat>(ApplicationProvider.getApplicationContext<Application>()).setDriver(AndroidSQLiteDriver()).build()
    private val repo = DaneRepozytorium(baza) {}
    private val serwer = SztucznyDysk()
    private val zgoda = SztucznaZgoda(serwer)
    private val pamiec = Pamiec()
    private val plan = Plan()
    private val dziennik = DziennikDoTestow()
    private var teraz = ZonedDateTime.of(2026, 12, 31, 12, 0, 0, 0, ZoneId.of("Europe/Warsaw"))
    private val kopia = KopiaRepozytorium(
        repo, Dysk(zgoda, KlientDysku(serwer.adres, tylkoHttps = false), "Moje Opłaty – kopie", "moje-oplaty"), pamiec, plan, "0.003", dziennik, teraz = { teraz },
    )

    @After fun stop() { serwer.close(); baza.close() }

    @Test fun `kopia zawiera wszystkie dane i tabelę CSV`() = runBlocking {
        repo.podmien(PRZYKLAD)
        assertEquals(WynikKopii.Zrobiona, kopia.zrobTeraz())
        val plik = serwer.kopie().single()
        assertEquals("moje-oplaty-2026-12-31-1200.json", plik.nazwa)
        assertEquals(PRZYKLAD, (odczytajKopie(plik.tresc.inputStream()) as WynikOdczytu.Dobra).dane)
        assertTrue("moje-oplaty.csv" in serwer.pliki.map { it.nazwa })
        assertEquals(teraz.toInstant().toEpochMilli(), pamiec.teraz.ostatniaKopia)
        assertEquals(5, kopia.lista().single().rachunkow)
    }

    @Test fun `pusta baza nie robi kopii i nie usuwa starych`() = runBlocking {
        repeat(40) { serwer.dodaj("moje-oplaty-2026-12-01-12${it.toString().padStart(2, '0')}.json") }
        assertEquals(WynikKopii.PustaBaza, kopia.zrobTeraz())
        assertEquals(40, serwer.kopie().size)
        assertEquals("nie było żadnego połączenia", 0, serwer.zapytania.size)
        assertNull(pamiec.teraz.ostatniaKopia)
    }

    @Test fun `nieudane wysłanie niczego nie usuwa`() = runBlocking {
        repo.podmien(PRZYKLAD)
        repeat(40) { serwer.dodaj("moje-oplaty-2026-12-01-12${it.toString().padStart(2, '0')}.json") }
        serwer.bledy += Triple(Regex("POST /upload"), 403, "storageQuotaExceeded")
        assertEquals(WynikKopii.Nieudana(PowodBleduDysku.BRAK_MIEJSCA), kopia.zrobTeraz())
        assertEquals(40, serwer.kopie().size)
        assertFalse(serwer.zapytania.any { it.startsWith("DELETE") })
        assertNull(pamiec.teraz.ostatniaKopia)
    }

    @Test fun `błąd CSV albo sprzątania nie psuje kopii`() = runBlocking {
        repo.podmien(PRZYKLAD)
        val stara = Instant.parse("2020-01-01T00:00:00Z")
        repeat(40) { serwer.dodaj("moje-oplaty-2020-01-01-12${it.toString().padStart(2, '0')}.json", kiedy = stara.plusSeconds(it.toLong())) }
        serwer.bledy += Triple(Regex("DELETE"), 500, "backendError")
        assertEquals(WynikKopii.Zrobiona, kopia.zrobTeraz())
        assertEquals(teraz.toInstant().toEpochMilli(), pamiec.teraz.ostatniaKopia)
        assertTrue(dziennik.wpisy.toString(), dziennik.wpisy.any { "nie usunięto starej kopii" in it })
        teraz = teraz.plusMinutes(1)
        assertEquals(WynikKopii.Zrobiona, kopia.zrobTeraz())
        assertEquals("przy następnej kopii sprzątanie się udaje: 2 nowe i 16 starych", 18, serwer.kopie().size)
    }

    @Test fun `dwa naciśnięcia naraz dają jedną kopię`() = runBlocking {
        repo.podmien(PRZYKLAD)
        val wyniki = listOf(async { kopia.zrobTeraz() }, async { kopia.zrobTeraz() }).awaitAll()
        assertEquals(setOf(WynikKopii.Zrobiona, WynikKopii.JuzTrwa), wyniki.toSet())
        assertEquals(1, serwer.kopie().size)
    }

    @Test fun `zmiana danych planuje kopię, ale tylko po połączeniu z Dyskiem`() = runBlocking {
        kopia.poZmianie()
        assertEquals(listOf("za 5 minut"), plan.wezwania)
        pamiec.zmien { it.copy(polaczono = false) }
        teraz = teraz.plusDays(1)
        kopia.poZmianie()
        assertEquals(1, plan.wezwania.size)
        assertEquals("liczy się pierwsza zmiana bez kopii", teraz.minusDays(1).toInstant().toEpochMilli(), pamiec.teraz.bezKopiiOd)
        assertEquals(teraz.toInstant().toEpochMilli(), pamiec.teraz.ostatniaZmiana)
    }

    @Test fun `po starcie zaległa kopia jest planowana, a aktualna nie`() = runBlocking {
        repo.podmien(PRZYKLAD)
        kopia.poZmianie()
        kopia.poStarcie()
        assertEquals(listOf("za 5 minut", "jeśli nie ma"), plan.wezwania)
        assertEquals(WynikKopii.Zrobiona, kopia.zrobTeraz())
        assertNull(pamiec.teraz.bezKopiiOd)
        kopia.poStarcie()
        assertEquals(2, plan.wezwania.size)
    }

    @Test fun `zmiana w trakcie wysyłania nie ginie`() = runBlocking {
        repo.podmien(PRZYKLAD)
        kopia.poZmianie()
        val poOdczycie = teraz.toInstant().toEpochMilli() + 1
        // Zmiana zapisana już po odczycie danych do kopii.
        pamiec.zmien { it.copy(ostatniaZmiana = poOdczycie) }
        assertEquals(WynikKopii.Zrobiona, kopia.zrobTeraz())
        assertEquals(poOdczycie, pamiec.teraz.bezKopiiOd)
    }

    @Test fun `cofnięta zgoda i błąd są zapamiętane do następnej udanej kopii`() = runBlocking {
        repo.podmien(PRZYKLAD)
        zgoda.wynik = WynikZgody.Niedostepna("ApiException 7")
        assertEquals(WynikKopii.BrakZgody(null), kopia.zrobTeraz())
        assertEquals("BRAK_ZGODY", pamiec.teraz.blad)
        assertEquals(PRZYKLAD, repo.wszystko())
        zgoda.wynik = null
        serwer.bledy += Triple(Regex("POST /upload"), 503, "backendError")
        assertEquals(WynikKopii.Nieudana(PowodBleduDysku.ZAJETY), kopia.zrobTeraz())
        assertEquals("ZAJETY", pamiec.teraz.blad)
        kopia.zrobTeraz()
        assertNull(pamiec.teraz.blad)
    }

    @Test fun `ostrzeżenie pojawia się, gdy zmiana czeka na kopię ponad 7 dni`() {
        val dzien = 86_400_000L
        assertFalse(ZapisKopii().zalegla(100 * dzien))
        assertFalse(ZapisKopii(bezKopiiOd = 94 * dzien).zalegla(100 * dzien))
        assertTrue(ZapisKopii(bezKopiiOd = 92 * dzien).zalegla(100 * dzien))
        assertFalse("stara kopia bez nowych zmian", ZapisKopii(ostatniaKopia = 1).zalegla(100 * dzien))
        assertFalse("cofnięty zegar", ZapisKopii(bezKopiiOd = 200 * dzien).zalegla(100 * dzien))
    }

    @Test fun `log nie zawiera nazw opłat, kwot ani konta`() = runBlocking {
        repo.podmien(PRZYKLAD)
        serwer.bledy += Triple(Regex("POST /upload"), 500, "backendError")
        kopia.zrobTeraz(); kopia.zrobTeraz()
        val log = dziennik.wpisy.joinToString("\n")
        for (x in listOf("Prąd", "Internet", "209", "50,50", "example.com", "dobry-token")) assertFalse(log, x in log)
        assertTrue(log, "kopia zapisana, rachunków: 5" in log)
        assertTrue(log, "500 backendError" in log)
    }
}
