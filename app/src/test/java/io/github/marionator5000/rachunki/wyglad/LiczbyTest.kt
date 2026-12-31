package io.github.marionator5000.rachunki.wyglad

import org.junit.Assert.assertEquals
import org.junit.Test

class LiczbyTest {
    @Test fun `ilości i ceny nie mają zbędnych zer`() {
        assertEquals(listOf("319", "2,709", "0,5", "−1", "0", "1\u00A0234"), listOf(319_000L, 2_709, 500, -1_000, 0, 1_234_000).map(::ilosc))
        assertEquals(listOf("0,5018", "0,0030", "10,69", "28,00", "0,00251"), listOf(50_180L, 300, 1_069_000, 2_800_000, 251).map(::cena))
        assertEquals("25.09.2026", dzien("2026-09-25"))
    }

    @Test fun `pełne złote zaokrąglają się od połowy i nie mają minusa przy zerze`() {
        assertEquals(listOf("0", "1", "0", "−1", "12\u00A0346"), listOf(49L, 50, -49, -50, 1_234_550).map(::pelneZlote))
        assertEquals(listOf("+12", "−12", "0", "0,00\u00A0zł", "+0,07\u00A0zł"), listOf("12", "−12", "0", zlote(0), zlote(7)).map(::zeZnakiem))
    }

    @Test fun `kwoty mają odstęp co trzy cyfry i dwa miejsca`() {
        val s = "\u00A0"
        assertEquals("0,00${s}zł", zlote(0))
        assertEquals("0,07${s}zł", zlote(7))
        assertEquals("−0,07${s}zł", zlote(-7))
        assertEquals("999,99${s}zł", zlote(99_999))
        assertEquals("1${s}234,50${s}zł", zlote(123_450))
        assertEquals("−12${s}345${s}678,01${s}zł", zlote(-1_234_567_801))
    }
}
