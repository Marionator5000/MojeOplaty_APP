package io.github.marionator5000.rachunki.kopia

import java.time.YearMonth
import java.time.ZoneId

private const val NAJNOWSZYCH = 18
private const val MIESIECY = 12

/**
 * Zostaje 18 najnowszych kopii i po jednej, najnowszej, z 12 wcześniejszych miesięcy.
 * Dzięki temu błąd zauważony po kilku miesiącach nadal ma dobrą kopię.
 */
fun kopieDoUsuniecia(kopie: List<KopiaNaDysku>, strefa: ZoneId = ZoneId.systemDefault()): List<KopiaNaDysku> {
    fun miesiac(k: KopiaNaDysku) = YearMonth.from(k.utworzono.atZone(strefa))
    val odNajnowszej = kopie.sortedByDescending { it.utworzono }
    val najnowsze = odNajnowszej.take(NAJNOWSZYCH)
    val juzSa = najnowsze.map(::miesiac).toSet()
    val miesieczne = odNajnowszej.drop(NAJNOWSZYCH).distinctBy(::miesiac).filter { miesiac(it) !in juzSa }.take(MIESIECY)
    return odNajnowszej - (najnowsze + miesieczne).toSet()
}
