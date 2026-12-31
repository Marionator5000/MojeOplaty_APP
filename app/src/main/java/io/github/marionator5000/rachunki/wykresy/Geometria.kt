package io.github.marionator5000.rachunki.wykresy

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.pow

/** Okrągłe wartości na osi. Zero jest zawsze, żeby słupek dwa razy wyższy znaczył dwa razy więcej. */
fun podzialka(min: Double, maks: Double): List<Double> {
    val rozpietosc = maxOf(maks, 0.0) - minOf(min, 0.0)
    if (rozpietosc <= 0) return listOf(0.0)
    val najmniej = rozpietosc / 3
    val rzad = 10.0.pow(floor(log10(najmniej)))
    val mnoznik = listOf(1, 2, 5, 10).first { it * rzad >= najmniej * (1 - 1e-9) }
    val od = ceil(minOf(min, 0.0) / (mnoznik * rzad)).toInt()
    val doKrok = floor(maxOf(maks, 0.0) / (mnoznik * rzad) + 1e-9).toInt()
    // Mnożenie przed dzieleniem nie zostawia ogonów typu 0,30000000000000004.
    return (od..doKrok).map { if (rzad >= 1) it * mnoznik * rzad else it * mnoznik / (1 / rzad) }
}

/** Prostokąt na znaki wykresu. Nad najwyższym zostaje trochę miejsca na podpis. */
class Pole(val lewa: Float, val gora: Float, val prawa: Float, val dol: Float, wartosci: List<Double>) {
    private val min = minOf(0.0, wartosci.minOrNull() ?: 0.0)
    private val maks = maxOf(0.0, wartosci.maxOrNull() ?: 0.0)
    val podzialka = podzialka(min, maks)
    private val rozpietosc = (maks - min).takeIf { it > 0 } ?: 1.0

    fun y(wartosc: Double): Float = (dol - (dol - gora) * (wartosc - min) / rozpietosc).toFloat()

    fun x(czesc: Double): Float = (lewa + (prawa - lewa) * czesc).toFloat()

    /** Równe kolumny z odstępem jednej trzeciej szerokości. */
    fun kolumny(ile: Int): List<ClosedFloatingPointRange<Float>> {
        val krok = (prawa - lewa) / ile.coerceAtLeast(1)
        return List(ile) { i -> (lewa + krok * (i + 1 / 6f))..(lewa + krok * (i + 5 / 6f)) }
    }
}

/** Początek i koniec każdego stopnia. Ostatni to suma, liczona od zera. */
fun kaskada(skladniki: List<Long>): List<Pair<Long, Long>> {
    var poziom = 0L
    return skladniki.map { s -> (poziom to poziom + s).also { poziom += s } } + (0L to skladniki.sum())
}

fun najblizszy(znaki: List<Pair<Float, Float>>, x: Float, y: Float, tylkoX: Boolean): Int? =
    znaki.indices.minByOrNull { i -> hypot(znaki[i].first - x, if (tylkoX) 0f else znaki[i].second - y) }

/** Co który podpis się zmieści. Ostatni zostaje zawsze, bo to najnowsza wartość. */
fun ktorePodpisy(ile: Int, szerokosc: Float, odstep: Float): List<Int> {
    if (ile == 0) return emptyList()
    val co = ceil(szerokosc / odstep).toInt().coerceAtLeast(1)
    return (0 until ile).filter { (ile - 1 - it) % co == 0 }
}

/** Które kolumny zasłania napis o danej szerokości, wyśrodkowany na [x], ale dosunięty do brzegu wykresu. */
fun zakryte(srodki: List<Float>, x: Float, szerokosc: Float, szerokoscWykresu: Float): List<Int> {
    val polowaKolumny = if (srodki.size > 1) (srodki[1] - srodki[0]) / 3 else szerokoscWykresu
    val lewy = (x - szerokosc / 2).coerceIn(0f, maxOf(0f, szerokoscWykresu - szerokosc))
    return srodki.indices.filter { srodki[it] + polowaKolumny > lewy && srodki[it] - polowaKolumny < lewy + szerokosc }.ifEmpty { listOf(srodki.indexOf(x)) }
}
