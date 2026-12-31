package io.github.marionator5000.rachunki.rok

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.marionator5000.rachunki.R
import io.github.marionator5000.rachunki.pusty.PustyEkran
import io.github.marionator5000.rachunki.wyglad.LocalKolory
import io.github.marionator5000.rachunki.wyglad.Panel
import io.github.marionator5000.rachunki.wyglad.Pismo
import io.github.marionator5000.rachunki.wyglad.PrzyciskGlowny
import io.github.marionator5000.rachunki.wyglad.PrzyciskZwykly
import io.github.marionator5000.rachunki.wyglad.Tekst
import io.github.marionator5000.rachunki.wyglad.zlote

@Composable
fun RokEkran(vm: RokViewModel, doUstawien: () -> Unit, otworzRachunek: ((oplata: Long, miesiac: String) -> Unit)? = null) {
    val stan by vm.stan.collectAsStateWithLifecycle()
    when (val s = stan) {
        StanRoku.Ladowanie -> Tekst(stringResource(R.string.ladowanie), Modifier.padding(24.dp), przygaszony = true)
        StanRoku.Pusto -> PustyEkran(R.string.pusto_dane_tytul, R.string.pusto_dane) {
            PrzyciskGlowny(stringResource(R.string.pusto_dane_dalej), akcja = doUstawien)
        }
        StanRoku.Blad -> PustyEkran(R.string.dane_blad, R.string.dane_blad_rada)
        is StanRoku.Jest -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp)) {
            WyborRoku(s.tabela.rok, s.lata, vm::zmienRok, stringResource(R.string.rok_razem, zlote(s.tabela.razem.suma)))
            WykresyRoku(s, vm::wliczKategorie)
            Panel(stringResource(R.string.rok_tabela), opis = stringResource(R.string.rok_tabela_opis)) {
                TabelaRokuWidok(s, vm::wyroznij, vm::przestaw, vm::przestawWszystkie, otworzRachunek)
            }
        }
    }
}

@Composable
fun WyborRoku(rok: Int, lata: List<Int>, zmien: (Int) -> Unit, podpis: String?) = Row(
    Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    val wstecz = stringResource(R.string.rok_poprzedni)
    val dalej = stringResource(R.string.rok_nastepny)
    PrzyciskZwykly("‹", Modifier.semantics { contentDescription = wstecz }, wlaczony = rok > lata.first()) { zmien(-1) }
    Text(rok.toString(), Modifier.semantics { heading() }, LocalKolory.current.tekst, style = Pismo.tytul)
    PrzyciskZwykly("›", Modifier.semantics { contentDescription = dalej }, wlaczony = rok < lata.last()) { zmien(1) }
    if (podpis != null) Tekst(podpis, przygaszony = true)
}
