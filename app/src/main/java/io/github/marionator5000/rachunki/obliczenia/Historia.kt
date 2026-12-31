package io.github.marionator5000.rachunki.obliczenia

import io.github.marionator5000.rachunki.dane.Dane
import io.github.marionator5000.rachunki.dane.Kategoria
import io.github.marionator5000.rachunki.dane.Oplata
import io.github.marionator5000.rachunki.dane.Rachunek
import kotlin.math.absoluteValue

sealed interface StanHistorii {
    data object Ladowanie : StanHistorii
    data object Pusto : StanHistorii
    data object Blad : StanHistorii
    data class Jest(val historia: Historia) : StanHistorii
}

/** Czego dotyczy suma. Wszystkie kwoty w tym pakiecie są w groszach. */
sealed interface Zakres {
    data class Oplata(val id: Long) : Zakres
    data class Kategoria(val id: Long) : Zakres
    data object Wszystko : Zakres
}

/** [miesiace] ma 12 pozycji; null to brak rachunku, a zero to rachunek na 0 zł. [zmiana] jest pusta w pierwszym roku. [lata] odpowiada [Historia.lata]. */
data class Wiersz(val miesiace: List<Long?>, val suma: Long, val zmiana: Long?, val lata: List<Long>)
data class WierszOplaty(val oplata: Oplata, val wiersz: Wiersz)
data class WierszKategorii(val kategoria: Kategoria, val wiersz: Wiersz, val oplaty: List<WierszOplaty>)
data class TabelaRoku(val rok: Int, val porownywaneMiesiace: Int, val kategorie: List<WierszKategorii>, val razem: Wiersz)

/** [miesiace] ma 12 list, każda z kwotami w kolejności [kategorie]. */
data class WydatkiRoku(val kategorie: List<Kategoria>, val miesiace: List<List<Long>>)
data class PorownanieLat(val ten: List<Long?>, val poprzedni: List<Long>?)

class Historia(val dane: Dane) {
    val kategorie: List<Kategoria> = dane.kategorie.sortedWith(compareBy({ it.kolejnosc }, { it.id }))
    private val kategoriaOplaty = dane.oplaty.associate { it.id to it.kategoria }
    private val sumy: Map<Zakres, Map<Int, Array<Long?>>> = buildMap<Zakres, MutableMap<Int, Array<Long?>>> {
        for (r in dane.rachunki) {
            val rok = r.miesiac.take(4).toInt()
            val m = r.miesiac.drop(5).toInt() - 1
            for (z in listOf(Zakres.Oplata(r.oplata), Zakres.Kategoria(kategoriaOplaty.getValue(r.oplata)), Zakres.Wszystko)) {
                val miesiace = getOrPut(z) { mutableMapOf() }.getOrPut(rok) { arrayOfNulls(12) }
                miesiace[m] = (miesiace[m] ?: 0) + r.kwota
            }
        }
    }

    /** Od pierwszego do ostatniego roku z rachunkiem, bez dziur. */
    val lata: List<Int> = sumy[Zakres.Wszystko]?.keys?.let { (it.min()..it.max()).toList() }.orEmpty()

    fun miesiace(zakres: Zakres, rok: Int): List<Long?> = sumy[zakres]?.get(rok)?.asList() ?: List(12) { null }

    fun kwota(zakres: Zakres, rok: Int, miesiac: Int? = null): Long =
        if (miesiac == null) miesiace(zakres, rok).sumOf { it ?: 0 } else miesiace(zakres, rok)[miesiac - 1] ?: 0

    /** Ostatni rok zwykle trwa, więc z poprzednim porównujemy tylko miesiące, które już mają rachunki. */
    fun porownywaneMiesiace(rok: Int): Int =
        if (rok == lata.lastOrNull()) miesiace(Zakres.Wszystko, rok).indexOfLast { it != null } + 1 else 12

    fun zmiana(zakres: Zakres, rok: Int): Long? {
        if (rok - 1 !in lata) return null
        val ile = porownywaneMiesiace(rok)
        fun doTeraz(r: Int) = miesiace(zakres, r).take(ile).sumOf { it ?: 0 }
        return doTeraz(rok) - doTeraz(rok - 1)
    }

    /** Opłaty kategorii, które kiedykolwiek miały rachunek. */
    fun oplaty(kategoria: Long): List<Oplata> = dane.oplaty.filter { it.kategoria == kategoria && Zakres.Oplata(it.id) in sumy }

    fun tabela(rok: Int): TabelaRoku {
        fun jest(z: Zakres) = miesiace(z, rok).any { it != null }
        return TabelaRoku(
            rok, porownywaneMiesiace(rok),
            kategorie.filter { jest(Zakres.Kategoria(it.id)) }.map { k ->
                WierszKategorii(k, wiersz(Zakres.Kategoria(k.id), rok), oplaty(k.id).filter { jest(Zakres.Oplata(it.id)) }.map { WierszOplaty(it, wiersz(Zakres.Oplata(it.id), rok)) })
            },
            wiersz(Zakres.Wszystko, rok),
        )
    }

    /** Kwoty kategorii w kolejnych miesiącach. Kategorie są według numeru koloru, żeby na wykresie zawsze leżały tak samo. */
    fun wydatki(rok: Int): WydatkiRoku {
        val widoczne = kategorie.filter { k -> miesiace(Zakres.Kategoria(k.id), rok).any { it != null } }.sortedWith(compareBy({ it.kolor }, { it.id }))
        return WydatkiRoku(widoczne, (1..12).map { m -> widoczne.map { kwota(Zakres.Kategoria(it.id), rok, m) } })
    }

    /** [pominiete] kategorie nie liczą się w żadnym z lat. Miesiące, których jeszcze nie było, są puste, a nie zerowe. */
    fun porownanie(rok: Int, pominiete: Set<Long>): PorownanieLat {
        val wliczone = kategorie.filter { it.id !in pominiete }
        fun suma(r: Int, m: Int) = wliczone.sumOf { kwota(Zakres.Kategoria(it.id), r, m) }
        val ile = porownywaneMiesiace(rok)
        return PorownanieLat((1..12).map { m -> if (m <= ile) suma(rok, m) else null }, if (rok - 1 in lata) (1..12).map { suma(rok - 1, it) } else null)
    }

    private fun wiersz(z: Zakres, rok: Int) = Wiersz(miesiace(z, rok), kwota(z, rok), zmiana(z, rok), lata.map { kwota(z, it) })
}

private const val KRYCIE_MIN = 0.07f
private const val KRYCIE_MAX = 0.40f

/** Krycie tła komórek: od najtańszego do najdroższego miesiąca. Prawie stała kwota dostaje jeden jasny odcień. */
fun krycie(miesiace: List<Long?>): List<Float?> {
    val wielkosci = miesiace.map { it?.absoluteValue?.takeIf { w -> w > 0 } }
    val najwieksza = wielkosci.maxOfOrNull { it ?: 0 } ?: 0
    val najmniejsza = wielkosci.filterNotNull().minOrNull() ?: 0
    val roznica = najwieksza - najmniejsza
    val stala = roznica * 100 <= najwieksza * 3
    return wielkosci.map { w -> w?.let { if (stala) KRYCIE_MIN else KRYCIE_MIN + (KRYCIE_MAX - KRYCIE_MIN) * (it - najmniejsza) / roznica } }
}

data class ZmianaKwoty(val miesiac: String, val przed: Long, val po: Long)

/** Jednorazowo inna kwota to nie podwyżka. Liczy się dopiero wartość, która powtórzyła się w następnym rachunku. Od najnowszej. */
fun zmianyKwoty(rachunki: List<Rachunek>): List<ZmianaKwoty> {
    val poKolei = rachunki.sortedBy { it.miesiac }
    var obecna = poKolei.firstOrNull()?.kwota ?: return emptyList()
    return buildList {
        for ((r, nastepny) in poKolei.zipWithNext()) {
            if (r.kwota != obecna && r.kwota == nastepny.kwota) {
                add(ZmianaKwoty(r.miesiac, obecna, r.kwota))
                obecna = r.kwota
            }
        }
    }.reversed()
}
