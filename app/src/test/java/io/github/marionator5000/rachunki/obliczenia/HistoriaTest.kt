package io.github.marionator5000.rachunki.obliczenia

import io.github.marionator5000.rachunki.dane.Dane
import io.github.marionator5000.rachunki.dane.Kategoria
import io.github.marionator5000.rachunki.dane.oplata
import io.github.marionator5000.rachunki.dane.rachunek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HistoriaTest {
    private val dane = Dane(
        kategorie = listOf(Kategoria(1, "Mieszkanie", 2, 1), Kategoria(2, "Media", 1, 2), Kategoria(3, "Pusta", 3, 3)),
        oplaty = listOf(oplata(1, "Prąd", 1), oplata(2, "Zwrot", 1), oplata(3, "Internet", 2), oplata(4, "Dawna", 2)),
        rachunki = listOf(
            rachunek(1, 1, "2026-01", 10_000), rachunek(2, 1, "2026-03", 12_000), rachunek(3, 1, "2026-05", 50_000), rachunek(4, 3, "2026-01", 5_000),
            rachunek(5, 1, "2027-01", 11_000), rachunek(6, 2, "2027-03", -2_000), rachunek(7, 3, "2027-01", 0), rachunek(8, 1, "2027-01", 1_000),
            rachunek(9, 4, "2024-06", 700),
        ),
    )
    private val h = Historia(dane)

    @Test fun `lata są ciągłe, także gdy w środku nic nie ma`() {
        assertEquals(listOf(2024, 2025, 2026, 2027), h.lata)
        assertEquals(emptyList<Int>(), Historia(Dane()).lata)
    }

    @Test fun `kwoty sumują się po opłacie, kategorii i całości`() {
        assertEquals(12_000L, h.kwota(Zakres.Oplata(1), 2027, 1))
        assertEquals(12_000L, h.kwota(Zakres.Kategoria(1), 2027, 1))
        assertEquals(10_000L, h.kwota(Zakres.Kategoria(1), 2027))
        assertEquals(77_000L, h.kwota(Zakres.Wszystko, 2026))
        assertEquals(0L, h.kwota(Zakres.Wszystko, 1999))
    }

    @Test fun `rok w trakcie porównuje się tylko do ostatniego miesiąca z rachunkiem`() {
        assertEquals(3, h.porownywaneMiesiace(2027))
        assertEquals("dawny rok jest pełny", 12, h.porownywaneMiesiace(2026))
        // 2027 do marca: 10 000; 2026 do marca: 27 000, bez majowych 50 000.
        assertEquals(-17_000L, h.tabela(2027).razem.zmiana)
        assertEquals(3, h.tabela(2027).porownywaneMiesiace)
    }

    @Test fun `tabela ma kategorie w kolejności właściciela i tylko opłaty z rachunkiem`() {
        val t = h.tabela(2027)
        assertEquals(listOf("Media", "Mieszkanie"), t.kategorie.map { it.kategoria.nazwa })
        assertEquals(listOf("Prąd", "Zwrot"), t.kategorie[1].oplaty.map { it.oplata.nazwa })
        assertEquals(t.razem.suma, t.kategorie.sumOf { it.wiersz.suma })
        for (k in t.kategorie) assertEquals(k.wiersz.suma, k.oplaty.sumOf { it.wiersz.suma })
        assertEquals(10_000L, t.razem.suma)
    }

    @Test fun `brak rachunku to co innego niż rachunek na zero`() {
        val internet = h.tabela(2027).kategorie[0].oplaty.single().wiersz
        assertEquals(0L, internet.miesiace[0])
        assertNull(internet.miesiace[1])
    }

    @Test fun `pierwszy rok nie ma zmiany, a nowa opłata ma ją całą`() {
        assertNull(h.tabela(2024).razem.zmiana)
        assertEquals(77_000L, h.tabela(2026).razem.zmiana)
        assertEquals(listOf(0L, 0L, 72_000L, 12_000L), h.tabela(2027).kategorie[1].oplaty[0].wiersz.lata)
    }

    @Test fun `wydatki układają kategorie według koloru, a nie kolejności właściciela`() {
        val w = h.wydatki(2027)
        assertEquals(listOf("Mieszkanie", "Media"), w.kategorie.map { it.nazwa })
        assertEquals(listOf(12_000L, 0L), w.miesiace[0])
        assertEquals(listOf(-2_000L, 0L), w.miesiace[2])
        assertEquals(12, w.miesiace.size)
    }

    @Test fun `porównanie lat pomija wskazane kategorie i nie rysuje przyszłości`() {
        val p = h.porownanie(2027, pominiete = setOf(2L))
        assertEquals(listOf(12_000L, 0, -2_000) + List(9) { null }, p.ten)
        assertEquals("internet nie jest wliczony", 10_000L, p.poprzedni!![0])
        assertNull(h.porownanie(2024, emptySet()).poprzedni)
    }

    @Test fun `cieniowanie idzie od najtańszego do najdroższego`() {
        assertEquals(listOf(0.07f, null, 0.40f, 0.235f), krycie(listOf(1_000, null, 3_000, 2_000)).map { it?.let { k -> Math.round(k * 1000) / 1000f } })
        assertEquals("prawie stała kwota ma jeden odcień", listOf(0.07f, 0.07f), krycie(listOf(10_000, 10_200)))
        assertEquals("zwrot liczy się po wielkości", listOf(0.07f, 0.40f), krycie(listOf(-1_000, -5_000)))
        assertEquals("zero i brak nie mają tła", listOf(null, null), krycie(listOf(0, null)))
    }

    @Test fun `zmiana kwoty to wartość, która się powtórzyła`() {
        val r = listOf(100L, 100, 150, 100, 120, 120, 120, 90).mapIndexed { i, k -> rachunek(i + 1L, 1, "2026-%02d".format(i + 1), k) }
        assertEquals(listOf(ZmianaKwoty("2026-05", 100, 120)), zmianyKwoty(r.shuffled()))
        assertEquals(emptyList<ZmianaKwoty>(), zmianyKwoty(emptyList()))
    }
}
