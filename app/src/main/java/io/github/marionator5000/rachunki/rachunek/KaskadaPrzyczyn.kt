package io.github.marionator5000.rachunki.rachunek

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.marionator5000.rachunki.R
import io.github.marionator5000.rachunki.obliczenia.RodzajZmiany
import io.github.marionator5000.rachunki.obliczenia.SkladnikZmiany
import io.github.marionator5000.rachunki.obliczenia.zlotowki
import io.github.marionator5000.rachunki.wyglad.pelneZlote
import io.github.marionator5000.rachunki.wyglad.zeZnakiem
import io.github.marionator5000.rachunki.wyglad.zlote
import io.github.marionator5000.rachunki.wykresy.Kaskada

/** Składniki w pełnych złotych dalej sumują się do całości. Dokładne grosze są w dymku. */
@Composable
fun KaskadaPrzyczyn(przyczyny: List<SkladnikZmiany>, jednostka: String?) {
    val razem = stringResource(R.string.zmiana_razem)
    val nazwy = przyczyny.map {
        when (it.rodzaj) {
            RodzajZmiany.CENA -> stringResource(R.string.zmiana_cena, jednostka ?: "").trim()
            RodzajZmiany.ZUZYCIE -> stringResource(R.string.zuzycie)
            RodzajZmiany.STALE -> stringResource(R.string.zmiana_stale)
            RodzajZmiany.KOREKTY -> stringResource(R.string.zmiana_korekty)
        }
    }
    val dokladne = przyczyny.map { it.kwota }
    // Korekta mniejsza niż złotówka to zaokrąglenia, a nie przyczyna. Zostaje w sumie, ale nie zajmuje słupka.
    val pelne = zlotowki(dokladne)
    val widoczne = przyczyny.indices.filter { pelne[it] != 0L || przyczyny[it].rodzaj == RodzajZmiany.CENA || przyczyny[it].rodzaj == RodzajZmiany.ZUZYCIE }
    val opisy = widoczne.map { "${nazwy[it]}: ${zeZnakiem(zlote(dokladne[it]))}" } + "$razem: ${zeZnakiem(zlote(dokladne.sum()))}"
    Kaskada(stringResource(R.string.skad_zmiana) + ". " + opisy.joinToString(", "), widoczne.map { nazwy[it] to pelne[it] }, razem, { zeZnakiem(pelneZlote(it * 100)) }, opisy)
}
