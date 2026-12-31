package io.github.marionator5000.rachunki.obliczenia

import io.github.marionator5000.rachunki.dane.Dane
import io.github.marionator5000.rachunki.dane.RodzajPozycji
import kotlin.math.roundToInt

/** Cena 1 m³ brutto w stutysięcznych złotego. Ciepła zawiera wodę, ścieki i podgrzanie, zimna wodę i ścieki. */
data class WagiWody(val zimna: Long, val ciepla: Long)

/** Zużycie w tysięcznych m³. */
data class RachunekZaWode(val kwota: Long, val ciepla: Long, val zimna: Long)

/** Ceny z ostatniego rachunku, który ma pozycje. To wspólna miara, dzięki której ciepły m³ waży więcej niż zimny. */
fun wagiWody(dane: Dane): WagiWody? {
    val zOdczytem = dane.odczytyWody.mapTo(HashSet()) { it.rachunek }
    val pozycje = dane.pozycje.filter { it.rachunek in zOdczytem && it.cena != null }.groupBy { it.rachunek }
    val ostatni = dane.rachunki.filter { it.id in pozycje }.maxByOrNull { it.miesiac } ?: return null
    fun cena(rodzaj: RodzajPozycji) = pozycje.getValue(ostatni.id).filter { it.rodzaj == rodzaj }.sumOf { it.cena ?: 0 }
    val zimna = cena(RodzajPozycji.WODA_I_SCIEKI)
    return WagiWody(zimna, zimna + cena(RodzajPozycji.PODGRZANIE)).takeIf { it.zimna > 0 }
}

private fun koszyk(r: List<RachunekZaWode>, w: WagiWody) = r.sumOf { it.zimna * w.zimna + it.ciepla * w.ciepla } / 1_000_000.0

/** Poziom cen w promilach: 1000 to ceny z [wagi]. Null, gdy nie było zużycia. */
fun poziomCen(rachunki: List<RachunekZaWode>, wagi: WagiWody): Int? {
    val poCenachZWag = koszyk(rachunki, wagi)
    return if (poCenachZWag > 0) (rachunki.sumOf { it.kwota } * 1000 / poCenachZWag).roundToInt() else null
}

fun skadZmianaWody(przed: List<RachunekZaWode>, po: List<RachunekZaWode>, wagi: WagiWody): List<SkladnikZmiany>? {
    val k1 = przed.sumOf { it.kwota }
    val k2 = po.sumOf { it.kwota }
    return rozloz(k1, koszyk(przed, wagi), k1, 0, k2, koszyk(po, wagi), k2, 0)
}
