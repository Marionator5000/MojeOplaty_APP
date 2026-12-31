package io.github.marionator5000.rachunki.obliczenia

import io.github.marionator5000.rachunki.dane.Pozycja
import io.github.marionator5000.rachunki.dane.SposobLiczenia

/**
 * Rachunek rozłożony na części, brutto. [korekty] to reszta: ulgi, wyrównania i zaokrąglenia.
 * [cenaJednostki] jest w stutysięcznych złotego, [staleNaMiesiac] w groszach. Obie są z ostatniego odcinka okresu.
 */
data class Rozliczenie(
    val kwota: Long, val zuzycie: Long, val zaZuzycie: Long, val stale: Long, val korekty: Long, val cenaJednostki: Long?, val staleNaMiesiac: Long?,
)

/** Null, gdy rachunek nie ma pozycji. */
fun rozlicz(kwota: Long, zuzycie: Long?, pozycje: List<Pozycja>): Rozliczenie? {
    if (pozycje.isEmpty()) return null
    val zaZuzycie = brutto(pozycje.filter { it.sposob == SposobLiczenia.ZA_JEDNOSTKE })
    val stale = brutto(pozycje.filter { it.sposob == SposobLiczenia.ZA_MIESIAC })
    val koniec = pozycje.mapNotNull { it.doDnia }.maxOrNull()
    val ostatnie = pozycje.filter { it.doDnia == koniec }
    return Rozliczenie(
        kwota, zuzycie ?: 0, zaZuzycie, stale, kwota - zaZuzycie - stale,
        cenaBrutto(ostatnie, SposobLiczenia.ZA_JEDNOSTKE), cenaBrutto(ostatnie, SposobLiczenia.ZA_MIESIAC)?.let { podziel(it, 1_000) },
    )
}

/** VAT liczy się od sumy netto osobno dla każdej stawki, tak jak na fakturze. */
fun brutto(pozycje: List<Pozycja>): Long = pozycje.groupBy { it.vat }.entries.sumOf { (vat, p) -> zVat(p.sumOf { it.wartosc }, vat) }

private fun zVat(netto: Long, vat: Int?) = if (vat == null) netto else podziel(netto * (100 + vat), 100)

private fun cenaBrutto(pozycje: List<Pozycja>, sposob: SposobLiczenia): Long? =
    pozycje.filter { it.sposob == sposob && it.cena != null }.takeIf { it.isNotEmpty() }?.sumOf { zVat(it.cena!!, it.vat) }

/** Dzielenie z zaokrągleniem połówek od zera, jak na rachunkach. */
internal fun podziel(licznik: Long, mianownik: Long): Long =
    if (licznik >= 0) (licznik + mianownik / 2) / mianownik else -((-licznik + mianownik / 2) / mianownik)
