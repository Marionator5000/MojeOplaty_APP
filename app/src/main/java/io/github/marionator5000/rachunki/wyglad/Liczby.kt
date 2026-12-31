package io.github.marionator5000.rachunki.wyglad

import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.absoluteValue

private const val NIELAMLIWA = '\u00A0'

/** Kwota z groszy, np. „−1 234,50 zł”. Odstępy są niełamliwe, więc liczba nie rozpadnie się na dwa wiersze. */
fun zlote(grosze: Long): String {
    val calosc = grupami(grosze.absoluteValue / 100)
    val reszta = (grosze.absoluteValue % 100).toString().padStart(2, '0')
    return "${if (grosze < 0) "−" else ""}$calosc,$reszta${NIELAMLIWA}zł"
}

/** Pełne złote bez waluty, np. „−1 235”. */
fun pelneZlote(grosze: Long): String {
    val zlotych = (grosze.absoluteValue + 50) / 100
    return "${if (grosze < 0 && zlotych > 0) "−" else ""}${grupami(zlotych)}"
}

/** Zmiana ze znakiem, np. „+12”. Zero nie ma znaku. */
fun zeZnakiem(tekst: String): String = if (tekst.startsWith("−") || tekst.all { it in "0,\u00A0złkWhm³" }) tekst else "+$tekst"

/** Ilość z tysięcznych, bez zbędnych zer, np. „319” albo „2,709”. */
fun ilosc(tysieczne: Long): String = dziesietnie(tysieczne, 3, najmniejMiejsc = 0)

/** Cena jednostkowa ze stutysięcznych złotego, np. „0,5018” albo „10,69”. Ułamki złotego mają cztery miejsca, jak na fakturze. */
fun cena(stutysieczne: Long): String = dziesietnie(stutysieczne, 5, najmniejMiejsc = if (stutysieczne.absoluteValue < 100_000) 4 else 2)

private fun dziesietnie(liczba: Long, miejsc: Int, najmniejMiejsc: Int): String {
    val cyfry = liczba.absoluteValue.toString().padStart(miejsc + 1, '0')
    val ulamek = cyfry.takeLast(miejsc).trimEnd('0').padEnd(najmniejMiejsc, '0')
    return "${if (liczba < 0) "−" else ""}${grupami(cyfry.dropLast(miejsc).toLong())}${if (ulamek.isEmpty()) "" else ",$ulamek"}"
}

/** Data z zapisu rrrr-mm-dd, np. „25.09.2026”. */
fun dzien(data: String): String = data.split("-").reversed().joinToString(".")

private fun grupami(liczba: Long) = liczba.toString().reversed().chunked(3).joinToString("$NIELAMLIWA").reversed()

private val DATA_I_GODZINA = DateTimeFormatter.ofPattern("d.MM.yyyy, HH:mm")

/** Chwila w strefie tabletu, np. „31.12.2026, 12:05”. */
fun dataIGodzina(chwila: OffsetDateTime): String = DATA_I_GODZINA.format(chwila.atZoneSameInstant(ZoneId.systemDefault()))
