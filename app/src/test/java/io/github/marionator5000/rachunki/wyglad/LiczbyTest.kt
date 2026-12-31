package io.github.marionator5000.rachunki.wyglad

import org.junit.Assert.assertEquals
import org.junit.Test

class LiczbyTest {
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
