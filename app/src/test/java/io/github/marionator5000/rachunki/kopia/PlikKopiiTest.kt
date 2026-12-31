package io.github.marionator5000.rachunki.kopia

import io.github.marionator5000.rachunki.dane.Dane
import io.github.marionator5000.rachunki.dane.PRZYKLAD
import io.github.marionator5000.rachunki.dane.rachunek
import io.github.marionator5000.rachunki.kopia.PowodOdrzucenia.NIEZGODNE_SUMY
import io.github.marionator5000.rachunki.kopia.PowodOdrzucenia.NIE_TEN_PLIK
import io.github.marionator5000.rachunki.kopia.PowodOdrzucenia.NOWSZA_WERSJA
import io.github.marionator5000.rachunki.kopia.PowodOdrzucenia.USZKODZONY
import io.github.marionator5000.rachunki.kopia.PowodOdrzucenia.ZA_DUZY
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.io.InputStream
import java.time.ZonedDateTime

class PlikKopiiTest {
    private val teraz = ZonedDateTime.parse("2026-12-31T12:00:00+01:00")
    private fun odczytaj(tekst: String) = odczytajKopie(tekst.byteInputStream())
    private fun zapis(dane: Dane = PRZYKLAD) = zapiszKopie(dane, "0.003", teraz)
    private val zPythona get() = javaClass.getResource("/kopia/z-pythona.json")!!.readText()

    @Test fun `zapis i odczyt oddają te same dane`() {
        assertEquals(WynikOdczytu.Dobra(teraz.toOffsetDateTime(), "0.003", false, PRZYKLAD), odczytaj(zapis()))
    }

    @Test fun `plik zapisany w Pythonie jest dobry`() {
        val wynik = odczytaj(zPythona)
        assertTrue("$wynik", wynik is WynikOdczytu.Dobra)
        assertTrue("sumy porównane z arkuszem", (wynik as WynikOdczytu.Dobra).zArkuszem)
        assertEquals(listOf(10000L, -2025L, 700L), wynik.dane.rachunki.map { it.kwota })
        assertEquals("Zażółć \"gęślą\" / jaźń\nnowa linia\t— …", wynik.dane.rachunki[0].uwaga)
    }

    @Test fun `obcy plik to nie ten plik`() {
        for (t in listOf("", "data;kwota\n1;2", "\u0089PNG\r\n\u001a", "[]", "{}", "{\"inne\":1}", "null", "[".repeat(200_000))) {
            assertEquals(t.take(20), WynikOdczytu.Zla(NIE_TEN_PLIK), odczytaj(t))
        }
    }

    @Test fun `ucięty i zmieniony plik jest uszkodzony`() {
        val dobry = zapis()
        assertEquals(WynikOdczytu.Zla(USZKODZONY), odczytaj(dobry.take(dobry.length / 2)))
        assertEquals(WynikOdczytu.Zla(USZKODZONY), odczytaj(dobry.replace("\"kwota\":20910", "\"kwota\":20911")))
        assertEquals(WynikOdczytu.Zla(USZKODZONY), odczytaj(dobry.replace("\"suma\":\"", "\"suma\":\"0")))
    }

    @Test fun `nowszy format prosi o aktualizację aplikacji`() {
        assertEquals(WynikOdczytu.Zla(NOWSZA_WERSJA), odczytaj(zapis().replace("\"format\":1", "\"format\":2")))
        assertEquals(WynikOdczytu.Zla(NOWSZA_WERSJA), odczytaj("{\"format\":7,\"dane\":\"zupełnie co innego\"}"))
    }

    @Test fun `za duży plik nie jest wczytywany do końca`() {
        var oddane = 0L
        val bezKonca = object : InputStream() {
            override fun read() = ' '.code.also { oddane++ }
            override fun read(b: ByteArray, off: Int, len: Int): Int { b.fill(' '.code.toByte(), off, off + len); oddane += len; return len }
        }
        assertEquals(WynikOdczytu.Zla(ZA_DUZY), odczytajKopie(bezKonca))
        assertTrue("$oddane", oddane < 21_000_000)
    }

    @Test fun `inna suma roku niż w arkuszu jest odrzucana`() {
        assertEquals(WynikOdczytu.Zla(NIEZGODNE_SUMY), odczytaj(zPythona.replace("\"2024\": 7975", "\"2024\": 7976")))
        assertEquals(WynikOdczytu.Zla(NIEZGODNE_SUMY), odczytaj(zPythona.replace("\"2025\": 700", "\"2026\": 700")))
    }

    @Test fun `zła treść jest odrzucana mimo dobrej sumy kontrolnej`() {
        val r = PRZYKLAD.rachunki
        val zle = mapOf(
            "miesiąc" to PRZYKLAD.copy(rachunki = r + rachunek(9, 1, "2024-13", 1)),
            "miesiąc bez zera" to PRZYKLAD.copy(rachunki = r + rachunek(9, 1, "2024-1", 1)),
            "dzień" to PRZYKLAD.copy(rachunki = r + rachunek(9, 1, "2024-02", 1).copy(termin = "2024-02-30")),
            "brak opłaty" to PRZYKLAD.copy(rachunki = r + rachunek(9, 404, "2024-02", 1)),
            "ten sam numer" to PRZYKLAD.copy(rachunki = r + rachunek(1, 1, "2024-02", 1)),
            "zużycie bez rachunku" to PRZYKLAD.copy(zuzycia = PRZYKLAD.zuzycia.map { it.copy(rachunek = 404) }),
            "ta sama nazwa" to PRZYKLAD.copy(oplaty = PRZYKLAD.oplaty.map { it.copy(nazwa = "Prąd") }),
            "okres na odwrót" to PRZYKLAD.copy(zuzycia = PRZYKLAD.zuzycia.map { it.copy(okresOd = "2024-02-01", okresDo = "2024-01-01") }),
        )
        for ((co, dane) in zle) assertEquals(co, WynikOdczytu.Zla(USZKODZONY), odczytaj(zapis(dane)))
    }

    @Test fun `przerwane czytanie zgłasza błąd wejścia, a nie zły plik`() {
        val zerwane = object : InputStream() { override fun read(): Int = throw IOException("zerwane") }
        assertTrue(runCatching { odczytajKopie(zerwane) }.exceptionOrNull() is IOException)
    }
}
