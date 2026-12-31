package io.github.marionator5000.rachunki.obliczenia

import io.github.marionator5000.rachunki.dane.Kategoria
import io.github.marionator5000.rachunki.dane.Oplata
import io.github.marionator5000.rachunki.dane.Pozycja
import io.github.marionator5000.rachunki.dane.Rachunek
import io.github.marionator5000.rachunki.dane.RodzajPozycji
import io.github.marionator5000.rachunki.dane.SposobLiczenia

/** [zRazem]: kategoria ma kilka opłat, więc jest sens oglądać ją w całości. */
data class GrupaWyboru(val kategoria: Kategoria, val oplaty: List<Oplata>, val zRazem: Boolean)

/** Zakończone opłaty też tu są, bo mają historię. Nie ma tylko tych, które nigdy nie miały rachunku. */
fun Historia.wyborAnalizy(): List<GrupaWyboru> =
    kategorie.map { k -> oplaty(k.id).let { GrupaWyboru(k, it, it.size > 1) } }.filter { it.oplaty.isNotEmpty() }

/** Składniki rachunku za prąd w kolejności kolorów na wykresie. */
enum class CzescPradu { ENERGIA, DYSTRYBUCJA, STALE, MOCOWA }

/** [skladniki] brutto, w kolejności [CzescPradu]. */
data class RokZuzycia(val rok: Int, val koszt: Long, val zuzycie: Long, val ciepla: Long, val zimna: Long, val skladniki: List<Long>, val poziomCen: Int?)

/** [jednostki] w stutysięcznych złotego za kWh, [staleNaMiesiac] w groszach. Obie brutto. */
data class CenaZRachunku(val miesiac: String, val jednostki: Long?, val staleNaMiesiac: Long?)
data class PunktRachunku(val rachunek: Rachunek, val zuzycie: Long)
data class AnalizaZuzycia(val lata: List<RokZuzycia>, val ceny: List<CenaZRachunku>, val punkty: List<PunktRachunku>)

fun Historia.analizaZuzycia(oplata: Long): AnalizaZuzycia {
    val wszystkie = rachunki(oplata)
    return AnalizaZuzycia(
        lata.map { rok ->
            val r = rachunki(oplata, rok)
            val woda = r.mapNotNull { x -> odczyt(x.id)?.let { RachunekZaWode(x.kwota, it.ciepla, it.zimna) } }
            val pozycje = r.flatMap { x -> pozycje(x.id).groupBy(::czescPradu).map { (c, p) -> c to brutto(p) } }
            RokZuzycia(
                rok, r.sumOf { it.kwota }, r.sumOf { ilosc(it.id) ?: 0 }, woda.sumOf { it.ciepla }, woda.sumOf { it.zimna },
                CzescPradu.entries.map { c -> pozycje.filter { it.first == c }.sumOf { it.second } }, wagiWody?.let { poziomCen(woda, it) },
            )
        },
        wszystkie.mapNotNull { r -> rozliczenie(r)?.let { CenaZRachunku(r.miesiac, it.cenaJednostki, it.staleNaMiesiac) } },
        wszystkie.mapNotNull { r -> ilosc(r.id)?.takeIf { it > 0 }?.let { PunktRachunku(r, it) } },
    )
}

private fun czescPradu(p: Pozycja) = when {
    p.rodzaj == RodzajPozycji.ENERGIA -> CzescPradu.ENERGIA
    p.rodzaj == RodzajPozycji.MOCOWA -> CzescPradu.MOCOWA
    p.sposob == SposobLiczenia.ZA_JEDNOSTKE -> CzescPradu.DYSTRYBUCJA
    else -> CzescPradu.STALE
}

/** Null w pierwszym roku i wtedy, gdy któryś rachunek nie ma pozycji albo zużycia. */
fun Historia.przyczynyRoku(oplata: Long, rok: Int): List<SkladnikZmiany>? {
    val ile = if (rok == lata.lastOrNull()) rachunki(oplata, rok).maxOfOrNull { it.miesiac.drop(5).toInt() } ?: return null else 12
    fun czesc(r: Int) = rachunki(oplata, r).filter { it.miesiac.drop(5).toInt() <= ile }
    return przyczyny(czesc(rok - 1), czesc(rok))
}

fun Historia.sredniaMiesieczna(zakres: Zakres, rok: Int): Long = porownywaneMiesiace(rok).let { if (it == 0) 0 else podziel(kwota(zakres, rok), it.toLong()) }
