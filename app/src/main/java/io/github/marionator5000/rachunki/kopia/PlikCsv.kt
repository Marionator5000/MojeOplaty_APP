package io.github.marionator5000.rachunki.kopia

import io.github.marionator5000.rachunki.dane.Dane
import java.math.BigDecimal

/** Tabela dla polskiego Excela i Arkuszy: średnik, przecinek dziesiętny i znacznik UTF-8. Służy tylko do oglądania. */
fun zapiszCsv(dane: Dane): String {
    val oplaty = dane.oplaty.associateBy { it.id }
    val kategorie = dane.kategorie.associateBy { it.id }
    val zuzycie = dane.zuzycia.associate { it.rachunek to it.ilosc } + dane.odczytyWody.associate { it.rachunek to it.ciepla + it.zimna }
    return buildString {
        append('\uFEFF')
        wiersz("Miesiąc", "Kategoria", "Opłata", "Kwota", "Zużycie", "Jednostka", "Termin", "Zapłacono", "Data zapłaty", "Uwaga")
        for (r in dane.rachunki.sortedWith(compareBy({ it.miesiac }, { it.id }))) {
            val oplata = oplaty.getValue(r.oplata)
            val ile = zuzycie[r.id]
            wiersz(
                r.miesiac, tekst(kategorie.getValue(oplata.kategoria).nazwa), tekst(oplata.nazwa), dziesietnie(r.kwota, 2),
                ile?.let { dziesietnie(it, 3, bezZer = true) }, oplata.jednostka.takeIf { ile != null },
                r.termin, if (r.zaplacony) "tak" else "nie", r.dataZaplaty, r.uwaga?.let(::tekst),
            )
        }
    }
}

private fun StringBuilder.wiersz(vararg pola: String?) {
    pola.joinTo(this, ";", postfix = "\r\n") { p ->
        if (p != null && p.any { it in ";\"\r\n" }) "\"${p.replace("\"", "\"\"")}\"" else p.orEmpty()
    }
}

/** Arkusz uruchomiłby nazwę zaczynającą się jak formuła. Apostrof zostawia ją tekstem. */
private fun tekst(t: String) = if (t.firstOrNull()?.let { it in "=+-@\t\r" } == true) "'$t" else t

private fun dziesietnie(liczba: Long, miejsc: Int, bezZer: Boolean = false): String {
    val b = BigDecimal.valueOf(liczba, miejsc)
    return (if (bezZer) b.stripTrailingZeros() else b).toPlainString().replace('.', ',')
}
