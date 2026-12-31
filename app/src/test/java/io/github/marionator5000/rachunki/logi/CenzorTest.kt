package io.github.marionator5000.rachunki.logi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CenzorTest {
    private fun znika(tekst: String, sekret: String) {
        val wynik = Cenzor.oczysc(tekst)
        assertFalse("zostało: $wynik", wynik.contains(sekret))
    }

    private fun zostaje(tekst: String) = assertEquals(tekst, Cenzor.oczysc(tekst))

    @Test fun `ukrywa adres e-mail`() = znika("konto jan.kowalski+dom@example.com połączone", "kowalski")

    @Test fun `ukrywa tokeny`() {
        znika("Authorization: Bearer abc.DEF-123", "abc.DEF-123")
        znika("access_token=sekret123&x=1", "sekret123")
        znika("""{"refresh_token": "sekret123"}""", "sekret123")
        znika("nagłówek ya29.a0AfH6SMBx-1_2 koniec", "a0AfH6SMBx")
        znika("hasło: tajne1", "tajne1")
    }

    @Test fun `ukrywa kwoty`() {
        znika("rachunek 1 234,56 zł zapisany", "234")
        znika("rachunek 1\u00a0234,56\u00a0zł", "234")
        znika("suma 12.50 PLN", "12.50")
        znika("czynsz 500zł", "500")
        znika("zwrot -45,10 zł", "45,10")
    }

    @Test fun `ukrywa numer konta`() {
        znika("na 11 2222 3333 4444 5555 6666 7777", "2222")
        znika("PL11222233334444555566667777", "2222")
    }

    @Test fun `ukrywa parametry adresu, zostawia adres`() {
        val wynik = Cenzor.oczysc("GET https://example.com/plik.json?klucz=abc&x=1 200")
        assertTrue(wynik, wynik.startsWith("GET https://example.com/plik.json"))
        assertTrue(wynik, wynik.endsWith(" 200"))
        assertFalse(wynik, wynik.contains("abc"))
    }

    @Test fun `zostawia to, co potrzebne do szukania błędu`() {
        zostaje("HTTP 404, 1,2 s")
        zostaje("versionCode 12, wersja 0.012")
        zostaje("\tat io.github.marionator5000.rachunki.MainActivity.onCreate(MainActivity.kt:42)")
        zostaje("java.lang.IllegalStateException: Expected 3 items")
        zostaje("wysłano, 214 KB, 1,2 s")
    }
}
