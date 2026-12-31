package io.github.marionator5000.rachunki.wykresy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeometriaTest {
    @Test fun `oś zaczyna się od zera i ma okrągłe kroki`() {
        assertEquals(listOf(0.0, 2000.0, 4000.0), podzialka(0.0, 4657.0))
        assertEquals(listOf(0.0, 1000.0, 2000.0), podzialka(0.0, 2404.0))
        assertEquals(listOf(0.0, 0.5, 1.0), podzialka(0.0, 1.1))
        assertEquals(listOf(0.0, 20.0), podzialka(0.0, 36.0))
        assertEquals(listOf(0.0), podzialka(0.0, 0.0))
        assertEquals("oś obejmuje zero także dla samych ujemnych", listOf(-500.0, 0.0), podzialka(-651.0, 0.0))
        for (m in listOf(0.003, 1.0, 9.99, 10.0, 156_000.0, 1e7)) assertTrue("$m: ${podzialka(0.0, m)}", podzialka(0.0, m).size in 2..5)
    }

    @Test fun `wartości ujemne schodzą poniżej zera`() {
        val p = Pole(0f, 0f, 100f, 100f, listOf(-651.0, 300.0))
        assertTrue(p.y(-651.0) > p.y(0.0) && p.y(0.0) > p.y(300.0))
        assertTrue(p.y(-651.0) <= 100f && p.y(300.0) >= 0f)
        val zera = Pole(0f, 0f, 100f, 100f, listOf(0.0, 0.0))
        assertEquals(100f, zera.y(0.0), 0.01f)
        assertEquals(100f, Pole(0f, 0f, 100f, 100f, emptyList()).y(0.0), 0.01f)
    }

    @Test fun `słupki nie nachodzą na siebie i mieszczą się w polu`() {
        for (n in listOf(1, 12, 156)) {
            val s = Pole(50f, 0f, 1050f, 100f, listOf(1.0)).kolumny(n)
            assertEquals(n, s.size)
            assertTrue(s.first().start >= 50f && s.last().endInclusive <= 1050f)
            s.zipWithNext { a, b -> assertTrue(a.endInclusive < b.start) }
        }
    }

    @Test fun `kaskada zaczyna każdy stopień tam, gdzie skończył się poprzedni, a suma stoi na zerze`() {
        assertEquals(listOf(0L to 12L, 12L to 22L, 22L to 195L, 0L to 195L), kaskada(listOf(12, 10, 173)))
        assertEquals(listOf(0L to -5L, -5L to 3L, 0L to 3L), kaskada(listOf(-5, 8)))
        assertEquals(listOf(0L to 0L), kaskada(emptyList()))
    }

    @Test fun `dotknięcie wybiera najbliższy znak`() {
        assertEquals(1, najblizszy(listOf(10f to 0f, 50f to 0f, 90f to 0f), 60f, 500f, tylkoX = true))
        assertEquals(0, najblizszy(listOf(10f to 0f, 11f to 100f), 11f, 5f, tylkoX = false))
        assertEquals(null, najblizszy(emptyList(), 1f, 1f, tylkoX = true))
    }

    @Test fun `liczba nad słupkiem omija sąsiadów, na których by leżała`() {
        val srodki = listOf(30f, 60f, 90f)
        assertEquals(listOf(1), zakryte(srodki, 60f, 15f, 100f))
        assertEquals(listOf(0, 1, 2), zakryte(srodki, 60f, 50f, 100f))
        assertEquals("przy brzegu napis jest dosunięty w lewo", listOf(1, 2), zakryte(srodki, 90f, 40f, 100f))
    }

    @Test fun `podpisy przerzedzają się, gdy brakuje miejsca`() {
        assertEquals(listOf(0, 1, 2, 3), ktorePodpisy(4, szerokosc = 20f, odstep = 30f))
        assertEquals(listOf(1, 3, 5, 7), ktorePodpisy(8, szerokosc = 50f, odstep = 30f))
        assertEquals(emptyList<Int>(), ktorePodpisy(0, 1f, 1f))
    }
}
