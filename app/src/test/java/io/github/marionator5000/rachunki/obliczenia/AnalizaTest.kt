package io.github.marionator5000.rachunki.obliczenia

import io.github.marionator5000.rachunki.dane.Dane
import io.github.marionator5000.rachunki.dane.Kategoria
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

class AnalizaTest {
    @Test fun `wybór ma „razem” tylko tam, gdzie jest co sumować, i pomija opłaty bez historii`() {
        val d = PRZYKLAD.copy(oplaty = PRZYKLAD.oplaty + oplata(9, "PS Plus", 2))
        val g = Historia(d).wyborAnalizy()
        assertEquals(listOf("Mieszkanie", "Media"), g.map { it.kategoria.nazwa })
        assertEquals(listOf(true, false), g.map { it.zRazem })
        assertEquals(listOf("Internet"), g[1].oplaty.map { it.nazwa })
    }

    private var nr = 0L
    private fun poz(r: Long, rodzaj: RodzajPozycji, ile: Long, cena: Long, sposob: SposobLiczenia = SposobLiczenia.ZA_JEDNOSTKE) =
        Pozycja(++nr, r, nr.toInt(), "$rodzaj", rodzaj, sposob, null, null, ile, cena, ile * cena / 1_000_000, null, Zrodlo.Z_FAKTURY)
    private val dane = Dane(
        listOf(Kategoria(1, "A", 1, 1)), listOf(oplata(1, "Prąd").copy(jednostka = "kWh")),
        rachunki = listOf(rachunek(1, 1, "2025-02", 13_000), rachunek(2, 1, "2025-04", 13_000), rachunek(3, 1, "2026-02", 18_000), rachunek(4, 1, "2026-06", 1_000)),
        zuzycia = listOf(Zuzycie(1, null, null, 100_000), Zuzycie(2, null, null, 100_000), Zuzycie(3, null, null, 120_000)),
        pozycje = (1L..3L).flatMap { r ->
            listOf(
                poz(r, RodzajPozycji.ENERGIA, 100_000, 60_000), poz(r, RodzajPozycji.SIECIOWA_ZMIENNA, 100_000, 40_000), poz(r, RodzajPozycji.OZE, 100_000, 1_000),
                poz(r, RodzajPozycji.SIECIOWA_STALA, 2_000, 1_000_000, SposobLiczenia.ZA_MIESIAC), poz(r, RodzajPozycji.MOCOWA, 2_000, 400_000, SposobLiczenia.ZA_MIESIAC),
            )
        },
    )

    @Test fun `lata prądu mają koszt, zużycie i składniki`() {
        val a = Historia(dane).analizaZuzycia(1)
        assertEquals(listOf(2025 to 26_000L, 2026 to 19_000L), a.lata.map { it.rok to it.koszt })
        assertEquals(listOf(200_000L, 120_000L), a.lata.map { it.zuzycie })
        assertEquals("energia, dystrybucja, stałe, mocowa", listOf(12_000L, 8_200L, 4_000L, 1_600L), a.lata[0].skladniki)
    }

    @Test fun `ceny są tylko z rachunków, które mają pozycje`() {
        val a = Historia(dane).analizaZuzycia(1)
        assertEquals(listOf("2025-02", "2025-04", "2026-02"), a.ceny.map { it.miesiac })
        assertEquals(101_000L, a.ceny[0].jednostki)
        assertEquals(1_400L, a.ceny[0].staleNaMiesiac)
        assertEquals("punkt wymaga zużycia", 3, a.punkty.size)
    }

    @Test fun `przyczyny roku liczą się tylko dla miesięcy, które już były, i tylko z kompletem pozycji`() {
        assertNull("czerwiec 2026 nie ma pozycji", Historia(dane).przyczynyRoku(1, 2026))
        val bezCzerwca = Historia(dane.copy(rachunki = dane.rachunki.dropLast(1)))
        // Rok 2026 ma na razie luty, więc kwiecień 2025 nie bierze udziału: 180 − 130 = 50 zł.
        assertEquals(5_000L, bezCzerwca.przyczynyRoku(1, 2026)!!.sumOf { it.kwota })
        assertNull(bezCzerwca.przyczynyRoku(1, 2025))
    }

    @Test fun `opłata ze stałą kwotą ma średnią z miesięcy, które już były`() {
        val h = Historia(PRZYKLAD)
        assertEquals(5_050L, h.sredniaMiesieczna(Zakres.Oplata(3), 2025))
        assertEquals(421L, h.sredniaMiesieczna(Zakres.Oplata(3), 2024))
    }
}
