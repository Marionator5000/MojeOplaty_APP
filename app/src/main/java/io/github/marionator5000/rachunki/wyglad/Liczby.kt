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

private fun grupami(liczba: Long) = liczba.toString().reversed().chunked(3).joinToString("$NIELAMLIWA").reversed()

private val DATA_I_GODZINA = DateTimeFormatter.ofPattern("d.MM.yyyy, HH:mm")

/** Chwila w strefie tabletu, np. „31.12.2026, 12:05”. */
fun dataIGodzina(chwila: OffsetDateTime): String = DATA_I_GODZINA.format(chwila.atZoneSameInstant(ZoneId.systemDefault()))
