package io.github.marionator5000.rachunki.nawigacja

import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Test

class StosTest {
    private val stos = mutableListOf<NavKey>(Ekran.Platnosci)

    @Test fun `zakładka leży tuż nad startem`() {
        stos.przejdzDo(Ekran.Rok)
        stos.przejdzDo(Ekran.Ustawienia)
        assertEquals(listOf(Ekran.Platnosci, Ekran.Ustawienia), stos)
        stos.przejdzDo(Ekran.Platnosci)
        assertEquals(listOf(Ekran.Platnosci), stos)
    }

    @Test fun `sąsiedni rachunek zastępuje obecny, a wstecz wraca do tabeli`() {
        val a = Ekran.Rachunek(1, "2026-10"); val b = Ekran.Rachunek(1, "2026-12", 7)
        stos.przejdzDo(Ekran.Rok); stos.otworz(a)
        stos.zamien(a, b)
        stos.zamien(a, a)
        assertEquals(listOf(Ekran.Platnosci, Ekran.Rok, b), stos)
        stos.wstecz()
        assertEquals(Ekran.Rok, stos.last())
    }

    @Test fun `podwójne dotknięcie otwiera ekran raz`() {
        stos.przejdzDo(Ekran.Ustawienia)
        stos.otworz(Ekran.Logi)
        stos.otworz(Ekran.Logi)
        assertEquals(listOf(Ekran.Platnosci, Ekran.Ustawienia, Ekran.Logi), stos)
    }

    @Test fun `kilka szybkich dotknięć „Wróć” zamyka tylko ten jeden ekran`() {
        stos.przejdzDo(Ekran.Ustawienia)
        stos.otworz(Ekran.Logi)
        repeat(5) { stos.zamknij(Ekran.Logi) }
        assertEquals(listOf(Ekran.Platnosci, Ekran.Ustawienia), stos)
    }

    @Test fun `gest „wstecz” nigdy nie opróżnia stosu`() {
        stos.przejdzDo(Ekran.Rok)
        repeat(5) { stos.wstecz() }
        assertEquals(listOf(Ekran.Platnosci), stos)
    }
}
