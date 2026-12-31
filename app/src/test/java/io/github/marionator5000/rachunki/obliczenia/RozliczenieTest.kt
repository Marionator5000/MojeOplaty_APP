package io.github.marionator5000.rachunki.obliczenia

import io.github.marionator5000.rachunki.dane.Dane
import io.github.marionator5000.rachunki.dane.OdczytWody
import io.github.marionator5000.rachunki.dane.Pozycja
import io.github.marionator5000.rachunki.dane.RodzajPozycji
import io.github.marionator5000.rachunki.dane.RodzajPozycji.ENERGIA
import io.github.marionator5000.rachunki.dane.RodzajPozycji.KOGENERACYJNA
import io.github.marionator5000.rachunki.dane.RodzajPozycji.SIECIOWA_STALA
import io.github.marionator5000.rachunki.dane.SposobLiczenia
import io.github.marionator5000.rachunki.dane.Zrodlo
import io.github.marionator5000.rachunki.dane.rachunek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class RozliczenieTest {
    private var nr = 0L
    private fun poz(rodzaj: RodzajPozycji, ilosc: Long, cena: Long, vat: Int? = 23, doDnia: String? = null, rachunek: Long = 1): Pozycja {
        val zaMiesiac = rodzaj == SIECIOWA_STALA
        return Pozycja(
            ++nr, rachunek, nr.toInt(), rodzaj.name, rodzaj, if (zaMiesiac) SposobLiczenia.ZA_MIESIAC else SposobLiczenia.ZA_JEDNOSTKE,
            null, doDnia, ilosc, cena, Math.round(ilosc * cena / 1_000_000.0), vat, Zrodlo.Z_FAKTURY,
        )
    }
    private val przyklad = listOf(poz(ENERGIA, 300_000, 50_000), poz(SIECIOWA_STALA, 2_000, 1_000_000))

    @Test fun `przykład z projektu`() {
        val r = rozlicz(20_910, 300_000, przyklad)!!
        assertEquals(Rozliczenie(20_910, 300_000, zaZuzycie = 18_450, stale = 2_460, korekty = 0, cenaJednostki = 61_500, staleNaMiesiac = 1_230), r)
        assertEquals(-910L, rozlicz(20_000, 300_000, przyklad)!!.korekty)
    }

    @Test fun `każda stawka VAT liczy się osobno, a ceny brutto bez doliczania`() {
        val r = rozlicz(0, 200_000, listOf(poz(ENERGIA, 100_000, 100_000, 23), poz(ENERGIA, 100_000, 100_000, 5), poz(ENERGIA, 1_000, 100_000, null)))!!
        assertEquals(12_300L + 10_500 + 100, r.zaZuzycie)
    }

    @Test fun `cena jest z ostatniego odcinka, bez składnika, który zniknął`() {
        val r = rozlicz(0, 300_000, listOf(
            poz(ENERGIA, 100_000, 50_000, 0, "2025-12-31"), poz(KOGENERACYJNA, 100_000, 500, 0, "2025-12-31"), poz(ENERGIA, 200_000, 60_000, 0, "2026-01-20"),
        ))!!
        assertEquals(60_000L, r.cenaJednostki)
        assertNull("nie było opłat stałych", r.staleNaMiesiac)
    }

    @Test fun `rachunek bez pozycji nie ma rozliczenia`() {
        assertNull(rozlicz(100, 300_000, emptyList()))
        assertEquals(0L, rozlicz(20_910, null, przyklad)!!.zuzycie)
    }

    private fun r(kwota: Long, zuzycie: Long, zaZuzycie: Long, stale: Long = 0) = Rozliczenie(kwota, zuzycie, zaZuzycie, stale, kwota - zaZuzycie - stale, null, null)

    @Test fun `przykład przyczyn z projektu`() {
        assertEquals(
            listOf(SkladnikZmiany(RodzajZmiany.CENA, 1_100), SkladnikZmiany(RodzajZmiany.ZUZYCIE, 2_100)),
            skadZmiana(listOf(r(10_000, 100_000, 10_000)), listOf(r(13_200, 120_000, 13_200))),
        )
    }

    @Test fun `przyczyny zawsze sumują się do całej zmiany`() {
        val los = Random(7)
        repeat(200) {
            fun lista() = List(los.nextInt(1, 7)) { val v = los.nextLong(1, 90_000); val s = los.nextLong(0, 9_000); r(v + s + los.nextLong(-5_000, 5_000), los.nextLong(1, 900_000), v, s) }
            val a = lista(); val b = lista()
            val zmiana = b.sumOf { it.kwota } - a.sumOf { it.kwota }
            val s = skadZmiana(a, b)!!
            assertEquals(zmiana, s.sumOf { it.kwota })
            assertEquals(Math.floorDiv(zmiana + 50, 100L), zlotowki(s.map { it.kwota }).sum())
        }
    }

    @Test fun `bez zużycia po jednej stronie nie zgadujemy przyczyn`() {
        assertNull(skadZmiana(listOf(r(100, 0, 100)), listOf(r(200, 5, 200))))
        assertNull(skadZmiana(emptyList(), listOf(r(200, 5, 200))))
    }

    @Test fun `zaokrąglenie do złotych nie psuje sumy`() {
        assertEquals(listOf(11L, 11, 17), zlotowki(listOf(1_145, 1_049, 1_706)))
        assertEquals(listOf(-1L, 3), zlotowki(listOf(-149, 349)))
        assertEquals(emptyList<Long>(), zlotowki(emptyList()))
    }

    private fun woda(cena: Double, vararg odczyty: Pair<Long, Long>) =
        odczyty.map { (c, z) -> RachunekZaWode(Math.round(((c + z) * 18.12 + c * 28.0) * cena / 10), c, z) }
    private val wagi = WagiWody(zimna = 1_812_000, ciepla = 4_612_000)

    @Test fun `wagi wody są z ostatniego rachunku z pozycjami`() {
        fun wodne(rachunek: Long, woda: Long, podgrzanie: Long) = listOf(
            poz(RodzajPozycji.WODA_I_SCIEKI, 5_000, woda, null, rachunek = rachunek), poz(RodzajPozycji.WODA_I_SCIEKI, 5_000, 1_069_000, null, rachunek = rachunek),
            poz(RodzajPozycji.PODGRZANIE, 2_000, podgrzanie, null, rachunek = rachunek),
        )
        val dane = Dane(
            rachunki = listOf(rachunek(1, 4, "2026-12", 1), rachunek(2, 4, "2026-06", 1), rachunek(3, 4, "2027-01", 1)),
            odczytyWody = listOf(OdczytWody(1, 2_000, 3_000), OdczytWody(2, 2_000, 3_000), OdczytWody(3, 1, 1)),
            pozycje = wodne(1, 743_000, 2_800_000) + wodne(2, 1, 1),
        )
        assertEquals(wagi, wagiWody(dane))
        assertNull(wagiWody(dane.copy(pozycje = emptyList())))
    }

    @Test fun `poziom cen nie zależy od udziału ciepłej wody`() {
        assertEquals(1_000, poziomCen(woda(1.0, 2_000L to 4_000L, 3_000L to 1_000L), wagi))
        assertEquals(1_100, poziomCen(woda(1.1, 100L to 9_000L), wagi))
        assertEquals(1_100, poziomCen(woda(1.1, 9_000L to 100L), wagi))
        assertNull(poziomCen(listOf(RachunekZaWode(500, 0, 0)), wagi))
    }

    @Test fun `przyczyny zmiany wody`() {
        val tyleSamo = skadZmianaWody(woda(1.0, 2_000L to 4_000L), woda(1.1, 2_000L to 4_000L), wagi)!!
        assertTrue("$tyleSamo", abs(tyleSamo.first { it.rodzaj == RodzajZmiany.ZUZYCIE }.kwota) <= 1)
        val teSameCeny = skadZmianaWody(woda(1.0, 2_000L to 4_000L), woda(1.0, 3_000L to 4_000L), wagi)!!
        assertTrue("$teSameCeny", abs(teSameCeny.first { it.rodzaj == RodzajZmiany.CENA }.kwota) <= 1)
        assertEquals(4_612L, teSameCeny.sumOf { it.kwota })
    }
}
