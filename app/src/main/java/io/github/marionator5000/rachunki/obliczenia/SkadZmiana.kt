package io.github.marionator5000.rachunki.obliczenia

import kotlin.math.roundToLong

enum class RodzajZmiany { CENA, ZUZYCIE, STALE, KOREKTY }

data class SkladnikZmiany(val rodzaj: RodzajZmiany, val kwota: Long)

/**
 * Rozkłada różnicę dwóch okresów na przyczyny. Zawsze sumują się do całej zmiany, a zerowe opłaty stałe i korekty są pomijane.
 * Null, gdy któryś okres nie ma zużycia: wtedy nie wiadomo, czy zmieniła się cena, czy ilość.
 */
fun skadZmiana(przed: List<Rozliczenie>, po: List<Rozliczenie>): List<SkladnikZmiany>? = rozloz(
    przed.sumOf { it.kwota }, przed.sumOf { it.zuzycie }.toDouble(), przed.sumOf { it.zaZuzycie }, przed.sumOf { it.stale },
    po.sumOf { it.kwota }, po.sumOf { it.zuzycie }.toDouble(), po.sumOf { it.zaZuzycie }, po.sumOf { it.stale },
)

/** Punkt 7.4 projektu: c to koszt jednostki bez opłat stałych, u to zużycie. Połowa wspólnej części idzie do ceny, połowa do zużycia. */
internal fun rozloz(kwota1: Long, u1: Double, v1: Long, stale1: Long, kwota2: Long, u2: Double, v2: Long, stale2: Long): List<SkladnikZmiany>? {
    if (u1 <= 0 || u2 <= 0) return null
    val c1 = v1 / u1
    val c2 = v2 / u2
    val cena = ((c2 - c1) * (u1 + u2) / 2).roundToLong()
    val zuzycie = (v2 - v1) - cena
    val stale = stale2 - stale1
    val korekty = (kwota2 - kwota1) - cena - zuzycie - stale
    return listOf(
        SkladnikZmiany(RodzajZmiany.CENA, cena), SkladnikZmiany(RodzajZmiany.ZUZYCIE, zuzycie),
        SkladnikZmiany(RodzajZmiany.STALE, stale), SkladnikZmiany(RodzajZmiany.KOREKTY, korekty),
    ).filter { it.kwota != 0L || it.rodzaj == RodzajZmiany.CENA || it.rodzaj == RodzajZmiany.ZUZYCIE }
}

/** Złote z groszy tak, żeby zaokrąglone składniki dalej dawały zaokrągloną sumę. Resztę dostają te z największym ułamkiem. */
fun zlotowki(skladniki: List<Long>): List<Long> {
    val wDol = skladniki.map { Math.floorDiv(it, 100L) }
    val brakuje = (Math.floorDiv(skladniki.sum() + 50, 100L) - wDol.sum()).toInt()
    val wGore = skladniki.indices.sortedByDescending { Math.floorMod(skladniki[it], 100L) }.take(brakuje).toSet()
    return wDol.mapIndexed { i, z -> if (i in wGore) z + 1 else z }
}
