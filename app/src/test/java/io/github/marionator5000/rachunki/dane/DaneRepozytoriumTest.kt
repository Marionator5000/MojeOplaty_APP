package io.github.marionator5000.rachunki.dane

import android.app.Application
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DaneRepozytoriumTest {
    private val baza = Room.inMemoryDatabaseBuilder<BazaOplat>(ApplicationProvider.getApplicationContext<Application>())
        .setDriver(AndroidSQLiteDriver()).build()
    private var zmiany = 0
    private val repo = DaneRepozytorium(baza) { zmiany++ }

    @After fun zamknij() = baza.close()

    private val inne = Dane(kategorie = listOf(Kategoria(7, "Kredyty", 1, 3)), oplaty = listOf(oplata(9, "Kredyt", 7)), rachunki = listOf(rachunek(11, 9, "2020-05", 100)))

    @Test fun `nowa baza jest pusta`() = runBlocking {
        assertEquals(Dane(), repo.wszystko())
        assertEquals(Podsumowanie(0, emptyMap()), repo.podsumowanie.first())
    }

    @Test fun `podmiana zastępuje wszystko i zachowuje identyfikatory`() = runBlocking {
        repo.podmien(PRZYKLAD)
        assertEquals(PRZYKLAD, repo.wszystko())
        repo.podmien(inne)
        assertEquals(inne, repo.wszystko())
        assertEquals(2, zmiany)
    }

    @Test fun `błąd podmiany zostawia stare dane`() = runBlocking {
        repo.podmien(PRZYKLAD)
        val zle = inne.copy(rachunki = inne.rachunki + rachunek(12, oplata = 404, "2020-06", 100))
        assertTrue(runCatching { repo.podmien(zle) }.isFailure)
        assertEquals(PRZYKLAD, repo.wszystko())
        assertEquals(1, zmiany)
    }

    @Test fun `sumy lat liczą zwroty i nie mylą grudnia ze styczniem`() = runBlocking {
        repo.podmien(
            PRZYKLAD.copy(
                rachunki = listOf(
                    rachunek(1, 1, "2024-02", 10000), rachunek(2, 2, "2024-04", -2025), rachunek(3, 3, "2024-12", 5050), rachunek(4, 3, "2025-01", 700),
                ),
                zuzycia = emptyList(), odczytyWody = emptyList(), pozycje = emptyList(),
            ),
        )
        assertEquals(Podsumowanie(4, mapOf(2024 to 13025L, 2025 to 700L)), repo.podsumowanie.first())
    }

    @Test fun `zmiana samej nazwy opłaty odświeża dane`() = runBlocking {
        repo.podmien(PRZYKLAD)
        val nazwy = async(Dispatchers.Default) { repo.dane.map { d -> d.oplaty.map { it.nazwa } }.first { "Światło" in it } }
        delay(100)
        repo.podmien(PRZYKLAD.copy(oplaty = PRZYKLAD.oplaty.map { if (it.id == 1L) it.copy(nazwa = "Światło") else it }))
        assertEquals("Światło", withTimeout(5_000) { nazwy.await() }.first())
    }

    @Test fun `nazwy opłat i kategorii są niepowtarzalne`() = runBlocking {
        assertTrue(runCatching { repo.podmien(PRZYKLAD.copy(oplaty = PRZYKLAD.oplaty + oplata(5, "Prąd"))) }.isFailure)
        assertTrue(runCatching { repo.podmien(PRZYKLAD.copy(kategorie = PRZYKLAD.kategorie + Kategoria(3, "Media", 3, 3))) }.isFailure)
    }
}
