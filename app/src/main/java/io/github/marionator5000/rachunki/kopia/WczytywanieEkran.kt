package io.github.marionator5000.rachunki.kopia

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.marionator5000.rachunki.R
import io.github.marionator5000.rachunki.dane.SumyLat
import io.github.marionator5000.rachunki.dane.WierszSumy
import io.github.marionator5000.rachunki.wyglad.Komunikat
import io.github.marionator5000.rachunki.wyglad.LocalKolory
import io.github.marionator5000.rachunki.wyglad.Panel
import io.github.marionator5000.rachunki.wyglad.Pismo
import io.github.marionator5000.rachunki.wyglad.PrzyciskGlowny
import io.github.marionator5000.rachunki.wyglad.PrzyciskZwykly
import io.github.marionator5000.rachunki.wyglad.Przyciski
import io.github.marionator5000.rachunki.wyglad.Tekst
import io.github.marionator5000.rachunki.wyglad.dataIGodzina

@Composable
fun WczytywanieEkran(vm: WczytywanieViewModel, wroc: () -> Unit) {
    val stan by vm.stan.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp).widthIn(max = 720.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.wczytywanie_tytul), Modifier.semantics { heading() }, LocalKolory.current.tekst, style = Pismo.tytul)
        when (val s = stan) {
            StanWczytywania.Czytanie -> Tekst(stringResource(R.string.wczytywanie_czytanie), przygaszony = true)
            StanWczytywania.Zapisywanie -> Tekst(stringResource(R.string.wczytywanie_zapisywanie), przygaszony = true)
            is StanWczytywania.ZlyPlik -> Komunikat(stringResource(tytul(s.powod)), stringResource(rada(s.powod)), ostrzezenie = true)
            StanWczytywania.BladOdczytu ->
                Komunikat(stringResource(R.string.wczytywanie_blad), stringResource(R.string.wczytywanie_blad_rada), ostrzezenie = true)
            StanWczytywania.Nieudane ->
                Komunikat(stringResource(R.string.wczytywanie_nieudane), stringResource(R.string.wczytywanie_nieudane_rada), ostrzezenie = true)
            StanWczytywania.Przywrocone -> Komunikat(stringResource(R.string.wczytywanie_przywrocone), null)
            is StanWczytywania.DoPotwierdzenia -> DoPotwierdzenia(s)
            is StanWczytywania.Gotowe -> Gotowe(s)
        }
        Przyciski {
            when (stan) {
                is StanWczytywania.DoPotwierdzenia -> {
                    val zastepuje = (stan as StanWczytywania.DoPotwierdzenia).teraz > 0
                    PrzyciskGlowny(stringResource(if (zastepuje) R.string.wczytywanie_zastap else R.string.wczytywanie_wczytaj), akcja = vm::zastosuj)
                    PrzyciskZwykly(stringResource(R.string.anuluj), akcja = wroc)
                }
                is StanWczytywania.Gotowe -> {
                    PrzyciskGlowny(stringResource(R.string.gotowe), akcja = wroc)
                    PrzyciskZwykly(stringResource(R.string.wczytywanie_wroc_do_poprzednich), akcja = vm::wrocDoPoprzednich)
                }
                StanWczytywania.BladOdczytu -> {
                    PrzyciskGlowny(stringResource(R.string.aktualizacja_ponow), akcja = vm::czytaj)
                    PrzyciskZwykly(stringResource(R.string.wroc), akcja = wroc)
                }
                // Podmiana dokończy się także po wyjściu, więc nie zatrzymujemy tu nikogo.
                else -> PrzyciskZwykly(stringResource(R.string.wroc), akcja = wroc)
            }
        }
    }
}

@Composable
private fun DoPotwierdzenia(s: StanWczytywania.DoPotwierdzenia) = Panel(stringResource(R.string.wczytywanie_z_dnia, dataIGodzina(s.utworzono))) {
    Tekst(stringResource(R.string.wczytywanie_w_pliku, pluralStringResource(R.plurals.rachunkow, s.wPliku, s.wPliku)))
    Tekst(stringResource(R.string.wczytywanie_teraz, pluralStringResource(R.plurals.rachunkow, s.teraz, s.teraz)))
    if (s.teraz > 0) Tekst(stringResource(R.string.wczytywanie_ostrzezenie), przygaszony = true)
}

@Composable
private fun Gotowe(s: StanWczytywania.Gotowe) {
    val zgodne = s.lata.all { it.zgodna }
    Komunikat(
        stringResource(if (zgodne) R.string.wczytywanie_gotowe else R.string.wczytywanie_niezgodne),
        pluralStringResource(R.plurals.rachunkow, s.rachunkow, s.rachunkow), ostrzezenie = !zgodne,
    )
    val dobrze = stringResource(if (s.zArkuszem) R.string.suma_jak_w_arkuszu else R.string.suma_jak_w_kopii)
    val zle = stringResource(R.string.suma_inna)
    Panel(stringResource(R.string.sumy_lat)) { SumyLat(s.lata.map { WierszSumy(it.rok, it.suma, if (it.zgodna) dobrze else zle) }) }
}

private fun tytul(p: PowodOdrzucenia) = when (p) {
    PowodOdrzucenia.NIE_TEN_PLIK -> R.string.zly_plik_obcy
    PowodOdrzucenia.ZA_DUZY -> R.string.zly_plik_duzy
    PowodOdrzucenia.USZKODZONY -> R.string.zly_plik_uszkodzony
    PowodOdrzucenia.NOWSZA_WERSJA -> R.string.zly_plik_nowszy
    PowodOdrzucenia.NIEZGODNE_SUMY -> R.string.zly_plik_sumy
}

private fun rada(p: PowodOdrzucenia) = when (p) {
    PowodOdrzucenia.NIE_TEN_PLIK, PowodOdrzucenia.ZA_DUZY -> R.string.zly_plik_obcy_rada
    PowodOdrzucenia.USZKODZONY -> R.string.zly_plik_uszkodzony_rada
    PowodOdrzucenia.NOWSZA_WERSJA -> R.string.zly_plik_nowszy_rada
    PowodOdrzucenia.NIEZGODNE_SUMY -> R.string.zly_plik_sumy_rada
}
