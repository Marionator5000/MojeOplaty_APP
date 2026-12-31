package io.github.marionator5000.rachunki.kopia

import android.app.Application
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import io.github.marionator5000.rachunki.dane.BazaOplat
import io.github.marionator5000.rachunki.dane.Dane
import io.github.marionator5000.rachunki.dane.DaneRepozytorium
import io.github.marionator5000.rachunki.dane.PRZYKLAD
import io.github.marionator5000.rachunki.dane.rachunek
import io.github.marionator5000.rachunki.logi.DziennikDoTestow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class WczytywanieTest {
    @get:Rule val folder = TemporaryFolder()
    private val baza = Room.inMemoryDatabaseBuilder<BazaOplat>(ApplicationProvider.getApplicationContext<Application>())
        .setDriver(AndroidSQLiteDriver()).build()
    private val repo = DaneRepozytorium(baza) {}
    private val dziennik = DziennikDoTestow()
    private val teraz = ZonedDateTime.parse("2026-12-31T12:00:00+01:00")
    private val a = PRZYKLAD
    private val b = PRZYKLAD.copy(rachunki = PRZYKLAD.rachunki + rachunek(6, 3, "2026-01", 5050))

    private fun wczytywanie(plik: File = File(folder.root, "przed.json")) = Wczytywanie(repo, plik, "0.003", dziennik, teraz = { teraz })
    private fun kopia(dane: Dane) = odczytajKopie(zapiszKopie(dane, "0.003", teraz).byteInputStream()) as WynikOdczytu.Dobra

    @After fun zamknij() = baza.close()

    @Test fun `po wczytaniu da się wrócić do poprzednich danych`() = runBlocking {
        val w = wczytywanie()
        repo.podmien(a)
        w.zastosuj(kopia(b))
        assertEquals(b, repo.wszystko())
        assertEquals(a, kopia(a).dane)
        assertTrue(w.wrocDoPoprzednich())
        assertEquals(a, repo.wszystko())
        assertFalse("drugi raz nie ma do czego wracać", w.wrocDoPoprzednich())
        assertEquals(a, repo.wszystko())
    }

    @Test fun `po pierwszym wczytaniu da się wrócić do pustej bazy`() = runBlocking {
        val w = wczytywanie()
        w.zastosuj(kopia(a))
        assertTrue(w.wrocDoPoprzednich())
        assertEquals(Dane(), repo.wszystko())
    }

    @Test fun `bez pliku bezpieczeństwa podmiana się nie zaczyna`() = runBlocking {
        repo.podmien(a)
        val w = wczytywanie(File(folder.newFile("to-nie-katalog"), "przed.json"))
        assertTrue(runCatching { w.zastosuj(kopia(b)) }.exceptionOrNull() is IOException)
        assertEquals(a, repo.wszystko())
    }

    @Test fun `nieudana podmiana zostawia stare dane`() = runBlocking {
        repo.podmien(a)
        val zla = WynikOdczytu.Dobra(teraz.toOffsetDateTime(), "x", false, b.copy(oplaty = emptyList()))
        assertTrue(runCatching { wczytywanie().zastosuj(zla) }.isFailure)
        assertEquals(a, repo.wszystko())
    }

    @Test fun `w logu są liczby rachunków, a nie treść`() = runBlocking {
        val w = wczytywanie()
        w.sprawdz { "{\"format\":1,\"suma\":\"Tajna nazwa 123,45\"".byteInputStream() }
        w.sprawdz { zapiszKopie(a, "0.003", teraz).byteInputStream() }
        w.zastosuj(kopia(a))
        assertEquals(listOf("kopia plik odrzucony: USZKODZONY", "kopia plik poprawny, rachunków: 5", "kopia wczytano rachunków: 5, było: 0"), dziennik.wpisy)
    }
}
