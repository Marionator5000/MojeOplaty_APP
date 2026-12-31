package io.github.marionator5000.rachunki.wyglad

import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.absoluteValue

private const val NIELAMLIWA = '\u00A0'

/** Kwota z groszy, np. „−1 234,50 zł”. Odstępy są niełamliwe, więc liczba nie rozpadnie się na dwa wiersze. */
fun zlote(grosze: Long): String {
    val calosc = (grosze.absoluteValue / 100).toString().reversed().chunked(3).joinToString("$NIELAMLIWA").reversed()
    val reszta = (grosze.absoluteValue % 100).toString().padStart(2, '0')
    return "${if (grosze < 0) "−" else ""}$calosc,$reszta${NIELAMLIWA}zł"
}

private val DATA_I_GODZINA = DateTimeFormatter.ofPattern("d.MM.yyyy, HH:mm")

/** Chwila w strefie tabletu, np. „31.12.2026, 12:05”. */
fun dataIGodzina(chwila: OffsetDateTime): String = DATA_I_GODZINA.format(chwila.atZoneSameInstant(ZoneId.systemDefault()))
