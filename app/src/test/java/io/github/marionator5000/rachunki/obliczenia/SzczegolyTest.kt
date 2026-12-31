package io.github.marionator5000.rachunki.obliczenia

import io.github.marionator5000.rachunki.dane.Dane
import io.github.marionator5000.rachunki.dane.Kategoria
import io.github.marionator5000.rachunki.dane.OdczytWody
import io.github.marionator5000.rachunki.dane.PRZYKLAD
import io.github.marionator5000.rachunki.dane.Pozycja
import io.github.marionator5000.rachunki.dane.RodzajPozycji
import io.github.marionator5000.rachunki.dane.SposobLiczenia
import io.github.marionator5000.rachunki.dane.Zrodlo
import io.github.marionator5000.rachunki.dane.Zuzycie
import io.github.marionator5000.rachunki.dane.oplata
import io.github.marionator5000.rachunki.dane.rachunek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SzczegolyTest {
    @Test fun `rachunek z pozycjami ma netto, VAT i ulgi`() {
        val h = Historia(PRZYKLAD.copy(rachunki = PRZYKLAD.rachunki.map { if (it.id == 1L) it.copy(kwota = 20_000) else it }))
        val s = h.szczegoly(1)!!
        assertEquals(17_000L, s.netto)
        assertEquals(listOf(23 to 3_910L), s.vat)
        assertEquals(-910L, s.rozliczenie!!.korekty)
        assertEquals("w PRZYKŁAD-zie nie ma rachunku z lutego 2023", null, s.sprzedRoku)
        assertNull(s.przyczyny)
        assertEquals(300_000L, s.zuzycie)
    }

    @Test fun `sąsiednie rachunki są tej samej opłaty`() {
        val s = Historia(PRZYKLAD).szczegoly(3)!!
        assertNull(s.poprzedni)
        assertEquals(4L, s.nastepny!!.id)
        assertEquals(3L, Historia(PRZYKLAD).szczegoly(4)!!.poprzedni!!.id)
    }

    @Test fun `rachunku, którego już nie ma, nie da się pokazać`() = assertNull(Historia(PRZYKLAD).szczegoly(404))

    private fun energia(rachunek: Long, kwh: Long, cena: Long) =
        Pozycja(rachunek, rachunek, 1, "Energia", RodzajPozycji.ENERGIA, SposobLiczenia.ZA_JEDNOSTKE, null, null, kwh * 1000, cena, kwh * cena / 1000, null, Zrodlo.Z_FAKTURY)

    @Test fun `przyczyny porównują ten sam miesiąc rok wcześniej`() {
        val d = Dane(
            listOf(Kategoria(1, "A", 1, 1)), listOf(oplata(1, "Prąd").copy(jednostka = "kWh")),
            rachunki = listOf(rachunek(1, 1, "2025-02", 10_000), rachunek(2, 1, "2025-04", 1), rachunek(3, 1, "2026-02", 13_200)),
            zuzycia = listOf(Zuzycie(1, null, null, 100_000), Zuzycie(3, null, null, 120_000)),
            pozycje = listOf(energia(1, 100, 100_000), energia(3, 120, 110_000)),
        )
        val s = Historia(d).szczegoly(3)!!
        assertEquals(1L, s.sprzedRoku!!.id)
        assertEquals(listOf(1_100L, 2_100L), s.przyczyny!!.map { it.kwota })
        val bezPozycji = Historia(d.copy(pozycje = d.pozycje.drop(1))).szczegoly(3)!!
        assertEquals(1L, bezPozycji.sprzedRoku!!.id)
        assertNull("bez pozycji sprzed roku nie zgadujemy", bezPozycji.przyczyny)
    }

    @Test fun `woda ma zużycie z obu liczników, a przyczyny liczy po wspólnych cenach`() {
        fun wodne(r: Long, m: Long) = listOf(
            Pozycja(r * 10, r, 1, "Woda", RodzajPozycji.WODA_I_SCIEKI, SposobLiczenia.ZA_JEDNOSTKE, null, null, m, 1_000_000, m / 10, null, Zrodlo.WYLICZONA),
            Pozycja(r * 10 + 1, r, 2, "Podgrzanie", RodzajPozycji.PODGRZANIE, SposobLiczenia.ZA_JEDNOSTKE, null, null, 1_000, 2_000_000, 200, null, Zrodlo.WYLICZONA),
        )
        val d = Dane(
            listOf(Kategoria(1, "A", 1, 1)), listOf(oplata(1, "Woda").copy(jednostka = "m³", stanyLicznikow = true)),
            rachunki = listOf(rachunek(1, 1, "2025-02", 3_500), rachunek(2, 1, "2026-02", 7_000)),
            odczytyWody = listOf(OdczytWody(1, 1_000, 4_000), OdczytWody(2, 1_000, 4_000)), pozycje = wodne(2, 5_000),
        )
        val s = Historia(d).szczegoly(2)!!
        assertEquals(5_000L, s.zuzycie)
        assertEquals("to samo zużycie, więc cała zmiana to cena", listOf(3_500L, 0L), s.przyczyny!!.map { it.kwota })
        assertEquals(RodzajOplaty.WODA, Historia(d).rodzaj(1))
        assertEquals(RodzajOplaty.PRAD, Historia(PRZYKLAD).rodzaj(1))
        assertEquals(RodzajOplaty.ZWYKLA, Historia(PRZYKLAD).rodzaj(3))
    }
}
