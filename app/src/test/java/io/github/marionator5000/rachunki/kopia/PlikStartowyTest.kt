package io.github.marionator5000.rachunki.kopia

import android.app.Application
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import io.github.marionator5000.rachunki.dane.BazaOplat
import io.github.marionator5000.rachunki.dane.DaneRepozytorium
import io.github.marionator5000.rachunki.dane.podsumuj
import io.github.marionator5000.rachunki.obliczenia.Historia
import io.github.marionator5000.rachunki.obliczenia.RodzajOplaty
import io.github.marionator5000.rachunki.obliczenia.Zakres
import io.github.marionator5000.rachunki.obliczenia.analizaZuzycia
import io.github.marionator5000.rachunki.obliczenia.przyczynyRoku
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

    @Test fun `na prawdziwej historii tabela, analiza i przyczyny zgadzają się co do grosza`() {
        val sciezka = System.getenv("PLIK_STARTOWY")
        assumeTrue(sciezka != null)
        val dane = (File(sciezka!!).inputStream().use(::odczytajKopie) as WynikOdczytu.Dobra).dane
        val h = Historia(dane)
        assertTrue("tabela roku ma inne sumy niż arkusz", h.lata.associateWith { h.tabela(it).razem.suma } == dane.podsumuj().sumyLat)
        var par = 0
        for (o in dane.oplaty.filter { h.rodzaj(it.id) != RodzajOplaty.ZWYKLA }) {
            for (rok in h.lata.drop(1)) {
                val s = h.przyczynyRoku(o.id, rok)
                assertTrue("${o.nazwa} $rok: brak przyczyn", s != null)
                assertTrue("${o.nazwa} $rok: przyczyny nie sumują się do zmiany", s!!.sumOf { it.kwota } == h.zmiana(Zakres.Oplata(o.id), rok))
                par++
            }
            for (r in h.rachunki(o.id)) assertTrue(h.szczegoly(r.id) != null)
        }
        assertEquals("prąd i woda, po 12 par lat", 24, par)
        assertTrue("poziom cen wody nie jest pełny", h.analizaZuzycia(dane.oplaty.first { h.rodzaj(it.id) == RodzajOplaty.WODA }.id).lata.all { it.poziomCen != null })
    }
}
