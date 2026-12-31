package io.github.marionator5000.rachunki.aktualizacje

import io.github.marionator5000.rachunki.logi.Dziennik
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class AktualizacjeRepozytoriumTest {
    @get:Rule val folder = TemporaryFolder()

    private class Siec(var odpowiedz: () -> String) : Pobieracz {
        var pobran = 0
        var brama: CompletableDeferred<Unit>? = null
        var bladPliku: BladPobierania? = null
        override suspend fun tekst(url: String, maksBajtow: Int) = odpowiedz()
        override suspend fun plik(url: String, cel: File, maksBajtow: Long, postep: (Int) -> Unit) {
            pobran++
            brama?.await()
            bladPliku?.let { throw it }
            cel.writeText("apk")
            postep(100)
        }
    }

    private class Pamiec(var kiedy: Long? = null) : PamiecSprawdzen {
        var pelnyDysk = false
        override suspend fun ostatnieSprawdzenie() = kiedy
        override suspend fun zapiszSprawdzenie(ms: Long) {
            if (pelnyDysk) throw IOException("brak miejsca")
            kiedy = ms
        }
    }

    private class Montaz(var zgoda: Boolean = true) : Instalator {
        val pliki = mutableListOf<File>()
        override fun maZgode() = zgoda
        override suspend fun zainstaluj(apk: File) { pliki += apk }
    }

    private object Cisza : Dziennik {
        override fun info(modul: String, tresc: String) = Unit
        override fun ostrzez(modul: String, tresc: String, blad: Throwable?) = Unit
        override fun blad(modul: String, tresc: String, blad: Throwable?) = Unit
    }

    private val pamiec = Pamiec()
    private val montaz = Montaz()
    private var weryfikacja: WynikWeryfikacji = WynikWeryfikacji.Dobry
    private val teraz = 1_800_000_000_000L

    private fun json(kod: Int) = """{"versionCode":$kod,"versionName":"${nazwaWersji(kod)}","sha256":"${"ab".repeat(32)}",
        "url":"https://github.com/Marionator5000/MojeOplaty_APP/releases/download/v${nazwaWersji(kod)}/a.apk","zmiany":"opis"}"""

    private fun TestScope.repo(siec: Siec, wlaczone: Boolean = true) = AktualizacjeRepozytorium(
        siec, pamiec, montaz, { _, _ -> weryfikacja }, folder.root, 1, Cisza, wlaczone, StandardTestDispatcher(testScheduler),
    ) { teraz }

    @Test fun `nowsza wersja jest dostępna`() = runTest {
        val r = repo(Siec { json(2) })
        r.sprawdz(recznie = false)
        assertEquals(2, (r.stan.value as StanAktualizacji.Dostepna).wydanie.versionCode)
        assertEquals(teraz, pamiec.kiedy)
    }

    @Test fun `ta sama wersja to brak aktualizacji`() = runTest {
        val r = repo(Siec { json(1) })
        r.sprawdz(recznie = true)
        assertEquals(StanAktualizacji.Aktualna, r.stan.value)
    }

    @Test fun `brak sieci przy ręcznym sprawdzeniu jest widoczny, przy automatycznym nie`() = runTest {
        val r = repo(Siec { throw BladPobierania(null, "brak sieci") })
        r.sprawdz(recznie = false)
        assertEquals(StanAktualizacji.Nieznany, r.stan.value)
        assertEquals("nieudana próba bez sieci nie blokuje następnej", null, pamiec.kiedy)
        r.sprawdz(recznie = true)
        assertEquals(StanAktualizacji.Blad(PowodBledu.BRAK_SIECI, null), r.stan.value)
    }

    @Test fun `zła odpowiedź to błąd, nie awaria`() = runTest {
        val r = repo(Siec { "<html>" })
        r.sprawdz(recznie = true)
        assertEquals(StanAktualizacji.Blad(PowodBledu.ZLA_ODPOWIEDZ, null), r.stan.value)
    }

    @Test fun `pełny dysk nie zawiesza sprawdzania`() = runTest {
        pamiec.pelnyDysk = true
        val r = repo(Siec { json(2) })
        r.sprawdz(recznie = true)
        assertTrue("${r.stan.value}", r.stan.value is StanAktualizacji.Dostepna)
    }

    @Test fun `automatycznie najwyżej raz na dobę, ręcznie zawsze`() = runTest {
        pamiec.kiedy = teraz - 1000
        val r = repo(Siec { json(2) })
        r.sprawdz(recznie = false)
        assertEquals(StanAktualizacji.Nieznany, r.stan.value)
        r.sprawdz(recznie = true)
        assertTrue(r.stan.value is StanAktualizacji.Dostepna)
    }

    @Test fun `dobry plik trafia do instalatora`() = runTest {
        val r = repo(Siec { json(2) })
        r.sprawdz(true)
        r.pobierzIZainstaluj()
        assertEquals(1, montaz.pliki.size)
        assertTrue(r.stan.value is StanAktualizacji.Instalowanie)
    }

    @Test fun `zły plik jest usuwany i nie trafia do instalatora`() = runTest {
        weryfikacja = WynikWeryfikacji.Zly(Powod.PODPIS)
        val r = repo(Siec { json(2) })
        r.sprawdz(true)
        r.pobierzIZainstaluj()
        assertTrue(montaz.pliki.isEmpty())
        assertEquals(0, folder.root.listFiles()!!.size)
        assertEquals(PowodBledu.WERYFIKACJA, (r.stan.value as StanAktualizacji.Blad).powod)
    }

    @Test fun `po nieudanym pobieraniu można spróbować ponownie`() = runTest {
        val siec = Siec { json(2) }.apply { bladPliku = BladPobierania(null, "urwane") }
        val r = repo(siec)
        r.sprawdz(true)
        r.pobierzIZainstaluj()
        assertEquals(PowodBledu.POBIERANIE, (r.stan.value as StanAktualizacji.Blad).powod)
        siec.bladPliku = null
        r.pobierzIZainstaluj()
        assertEquals(1, montaz.pliki.size)
    }

    @Test fun `dwa szybkie dotknięcia pobierają raz`() = runTest {
        val siec = Siec { json(2) }.apply { brama = CompletableDeferred() }
        val r = repo(siec)
        r.sprawdz(true)
        launch { r.pobierzIZainstaluj() }
        launch { r.pobierzIZainstaluj() }
        runCurrent()
        siec.brama!!.complete(Unit)
        runCurrent()
        assertEquals(1, siec.pobran)
    }

    @Test fun `bez zgody na instalowanie niczego nie pobiera`() = runTest {
        montaz.zgoda = false
        val siec = Siec { json(2) }
        val r = repo(siec)
        r.sprawdz(true)
        r.pobierzIZainstaluj()
        assertTrue(r.stan.value is StanAktualizacji.BrakZgody)
        assertEquals(0, siec.pobran)
        montaz.zgoda = true
        r.pobierzIZainstaluj()
        assertEquals(1, montaz.pliki.size)
    }

    @Test fun `anulowanie w oknie systemu wraca do dostępnej wersji`() = runTest {
        val r = repo(Siec { json(2) })
        r.sprawdz(true)
        r.pobierzIZainstaluj()
        r.wynikInstalacji(WynikInstalacji.Anulowana)
        assertTrue(r.stan.value is StanAktualizacji.Dostepna)
        r.pobierzIZainstaluj()
        r.wynikInstalacji(WynikInstalacji.Nieudana("INSTALL_FAILED"))
        assertEquals(PowodBledu.INSTALACJA, (r.stan.value as StanAktualizacji.Blad).powod)
    }

    @Test fun `build testowy nigdy nie pyta sieci`() = runTest {
        var pytania = 0
        val r = repo(Siec { pytania++; json(2) }, wlaczone = false)
        assertEquals(StanAktualizacji.Wylaczona, r.stan.value)
        r.sprawdz(true)
        r.pobierzIZainstaluj()
        assertEquals(0, pytania)
        assertFalse(r.stan.value is StanAktualizacji.Blad)
    }
}
