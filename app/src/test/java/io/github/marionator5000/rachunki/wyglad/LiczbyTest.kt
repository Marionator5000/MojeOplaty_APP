package io.github.marionator5000.rachunki.wyglad

import org.junit.Assert.assertEquals
import org.junit.Test

class LiczbyTest {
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
