package io.github.marionator5000.rachunki.kopia

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

class KtoreKopieUsunacTest {
    private val strefa = ZoneId.of("Europe/Warsaw")
    private var n = 0
    private fun kopia(kiedy: LocalDateTime) = KopiaNaDysku("k${n++}", "", kiedy.atZone(strefa).toInstant(), null)
    private fun zostaje(kopie: List<KopiaNaDysku>) = (kopie - kopieDoUsuniecia(kopie, strefa).toSet()).sortedByDescending { it.utworzono }

    @Test fun `z jednego dnia zostaje 18 najnowszych`() {
        val kopie = List(30) { kopia(LocalDateTime.of(2026, 12, 31, 10, it)) }
        assertEquals(kopie.takeLast(18).reversed(), zostaje(kopie.shuffled()))
    }

    @Test fun `z 14 wcześniejszych miesięcy zostaje najnowsza z 12 ostatnich`() {
        val dzis = List(18) { kopia(LocalDateTime.of(2026, 12, 31, 10, it)) }
        val stare = (1..14).flatMap { m -> (1..5).map { d -> kopia(YearMonth.of(2026, 12).minusMonths(m.toLong()).atDay(d).atTime(12, 0)) } }
        val wynik = zostaje((dzis + stare).shuffled())
        assertEquals(30, wynik.size)
        val oczekiwane = (1..12).map { YearMonth.of(2026, 12).minusMonths(it.toLong()).atDay(5).atTime(12, 0).atZone(strefa).toInstant() }
        assertEquals(oczekiwane, wynik.drop(18).map { it.utworzono })
    }

    @Test fun `przerwa w kopiach nie zmniejsza liczby miesięcy`() {
        val dzis = List(18) { kopia(LocalDateTime.of(2026, 12, 31, 10, it)) }
        val stare = (0L..23L).filter { it % 2 == 0L }.map { kopia(LocalDateTime.of(2024, 1, 15, 12, 0).plusMonths(it)) }
        assertEquals(30, zostaje(dzis + stare).size)
    }

    @Test fun `nigdy nie zostaje więcej niż 30, a najnowsza zostaje zawsze`() {
        val kopie = List(900) { kopia(LocalDateTime.of(2024, 1, 1, 0, 0).plusHours(it * 29L)) }
        assertTrue(zostaje(kopie).size <= 30)
        assertEquals(kopie.last(), zostaje(kopie).first())
    }

    @Test fun `miesiąc liczy się w czasie tabletu`() {
        val dzis = List(18) { kopia(LocalDateTime.of(2026, 12, 31, 10, it)) }
        // 30.09 o 23:30 UTC to w Warszawie już październik.
        val a = KopiaNaDysku("a", "", Instant.parse("2026-09-30T23:30:00Z"), null)
        val b = KopiaNaDysku("b", "", Instant.parse("2026-10-20T10:00:00Z"), null)
        assertEquals(listOf(b), zostaje(dzis + a + b).drop(18))
    }

    @Test fun `zero i jedna kopia nic nie usuwają`() {
        assertEquals(emptyList<KopiaNaDysku>(), kopieDoUsuniecia(emptyList(), strefa))
        assertEquals(emptyList<KopiaNaDysku>(), kopieDoUsuniecia(listOf(kopia(LocalDateTime.of(2020, 1, 1, 0, 0))), strefa))
    }
}
