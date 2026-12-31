package io.github.marionator5000.rachunki.kopia

import io.github.marionator5000.rachunki.dane.PRZYKLAD
import io.github.marionator5000.rachunki.dane.rachunek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlikCsvTest {
    private val csv = zapiszCsv(PRZYKLAD.copy(rachunki = PRZYKLAD.rachunki + rachunek(6, 3, "2023-01", -7)))
    private val wiersze = csv.removePrefix("\uFEFF").split("\r\n")

    @Test fun `Excel rozpozna polskie znaki i kolumny`() {
        assertTrue(csv.startsWith("\uFEFFMiesiąc;Kategoria;Opłata;Kwota;Zużycie;Jednostka;Termin;Zapłacono;Data zapłaty;Uwaga\r\n"))
    }

    @Test fun `rachunki są od najstarszego, z przecinkiem w kwocie`() {
        assertEquals("2023-01;Media;Internet;-0,07;;;;tak;;", wiersze[1])
        assertTrue(wiersze[2], wiersze[2].startsWith("2024-02;Mieszkanie;Prąd;209,10;300;kWh;;tak;;"))
        assertTrue(csv, "2024-04;Mieszkanie;Zwrot za ogrzewanie;-20,25;;;;tak;;\r\n" in csv)
        assertTrue(csv, "2025-01;Media;Internet;50,50;;;2025-01-10;nie;;\r\n" in csv)
        assertTrue(csv, "2025-01;Mieszkanie;Woda;30,00;3,5;m³;;tak;;\r\n" in csv)
    }

    @Test fun `średnik, cudzysłów i nowa linia nie psują tabeli`() {
        assertTrue(csv, ";\"Zażółć \"\"gęślą\"\"; jaźń\ndrugi wiersz\"\r\n" in csv)
    }

    @Test fun `nazwa wyglądająca jak formuła zostaje tekstem`() {
        val zlosliwe = PRZYKLAD.copy(oplaty = PRZYKLAD.oplaty.map { if (it.id == 3L) it.copy(nazwa = "=1+1") else it })
        assertTrue(";'=1+1;" in zapiszCsv(zlosliwe))
    }
}
