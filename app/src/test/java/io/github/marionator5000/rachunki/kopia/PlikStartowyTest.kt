package io.github.marionator5000.rachunki.kopia

import android.app.Application
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import io.github.marionator5000.rachunki.dane.BazaOplat
import io.github.marionator5000.rachunki.dane.DaneRepozytorium
import io.github.marionator5000.rachunki.dane.podsumuj
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.ZonedDateTime

/** Prawdziwa historia jest poza repozytorium. Test działa tylko tam, gdzie PLIK_STARTOWY na nią wskazuje, i nie wypisuje treści. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class PlikStartowyTest {
    @Test fun `prawdziwa historia zgadza się z arkuszem przed bazą i po niej`() = runBlocking {
        val sciezka = System.getenv("PLIK_STARTOWY")
        assumeTrue(sciezka != null)
        val wynik = File(sciezka!!).inputStream().use(::odczytajKopie)
        assertTrue("plik odrzucony: ${(wynik as? WynikOdczytu.Zla)?.powod}", wynik is WynikOdczytu.Dobra)
        val dobra = wynik as WynikOdczytu.Dobra
        assertTrue("plik nie ma sum z arkusza", dobra.zArkuszem)
        val baza = Room.inMemoryDatabaseBuilder<BazaOplat>(ApplicationProvider.getApplicationContext<Application>()).setDriver(AndroidSQLiteDriver()).build()
        val repo = DaneRepozytorium(baza) {}
        repo.podmien(dobra.dane)
        assertTrue("sumy lat w bazie są inne", repo.podsumowanie.first() == dobra.dane.podsumuj())
        assertTrue("kopia z bazy różni się od pliku", (odczytajKopie(zapiszKopie(repo.wszystko(), "x", ZonedDateTime.now()).byteInputStream()) as WynikOdczytu.Dobra).dane == dobra.dane)
        assertEquals(1 + dobra.dane.rachunki.size, zapiszCsv(dobra.dane).trimEnd().split("\r\n").size)
        baza.close()
    }
}
