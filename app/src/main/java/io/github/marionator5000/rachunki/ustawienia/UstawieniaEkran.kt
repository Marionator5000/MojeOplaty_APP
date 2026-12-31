package io.github.marionator5000.rachunki.ustawienia

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.marionator5000.rachunki.BuildConfig
import io.github.marionator5000.rachunki.Kontener
import io.github.marionator5000.rachunki.R
import io.github.marionator5000.rachunki.aktualizacje.PanelAktualizacji
import io.github.marionator5000.rachunki.dane.PanelDanych
import io.github.marionator5000.rachunki.dane.StanDanych
import io.github.marionator5000.rachunki.kopia.KopiaViewModel
import io.github.marionator5000.rachunki.kopia.PanelKopii
import io.github.marionator5000.rachunki.narzedzia.NarzedziaTestowe
import io.github.marionator5000.rachunki.wyglad.Motyw
import io.github.marionator5000.rachunki.wyglad.Panel
import io.github.marionator5000.rachunki.wyglad.PrzyciskZwykly
import io.github.marionator5000.rachunki.wyglad.Przyciski
import io.github.marionator5000.rachunki.wyglad.Tekst
import io.github.marionator5000.rachunki.wyglad.Wybor

@Composable
fun UstawieniaEkran(
    kontener: Kontener,
    otworzLogi: () -> Unit,
    wczytajPlik: (uri: String) -> Unit,
    wczytajKopie: (id: String) -> Unit,
    vm: UstawieniaViewModel = viewModel { UstawieniaViewModel(kontener) },
    kopiaVm: KopiaViewModel = viewModel { kontener.kopiaViewModel() },
) {
    val stan by vm.stan.collectAsStateWithLifecycle()
    val dane by kontener.stanDanych.collectAsStateWithLifecycle()
    BoxWithConstraints(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        val lewa: @Composable () -> Unit = {
            PanelKopii(kopiaVm, saDane = dane is StanDanych.Sa, wczytajKopie)
            PanelDanych(dane, stan.zapisUdany, wczytajPlik, vm::zapiszDoPliku)
            Panel(stringResource(R.string.wyglad_tytul)) {
                Wybor(
                    listOf(
                        Motyw.SYSTEM to stringResource(R.string.wyglad_system),
                        Motyw.DZIEN to stringResource(R.string.wyglad_dzien),
                        Motyw.NOC to stringResource(R.string.wyglad_noc),
                    ),
                    stan.motyw, zmien = { it?.let(vm::ustawMotyw) },
                )
            }
            Panel(stringResource(R.string.logi_tytul), opis = stringResource(R.string.logi_opis)) {
                Przyciski { PrzyciskZwykly(stringResource(R.string.logi_pokaz), akcja = otworzLogi) }
                NarzedziaTestowe()
            }
        }
        val prawa: @Composable () -> Unit = {
            PanelAktualizacji(stan.aktualizacja, vm::sprawdzAktualizacje, vm::zainstaluj)
            Panel(stringResource(R.string.o_aplikacji_tytul)) {
                Tekst(stringResource(R.string.o_aplikacji_wersja, BuildConfig.VERSION_NAME))
                Tekst(stringResource(R.string.o_aplikacji_dane), przygaszony = true)
                Tekst(stringResource(R.string.o_aplikacji_czcionka), przygaszony = true)
            }
        }
        val odstep = Arrangement.spacedBy(12.dp)
        if (maxWidth >= 900.dp) {
            Row(horizontalArrangement = odstep) {
                Column(Modifier.weight(1f), odstep) { lewa() }
                Column(Modifier.weight(1f), odstep) { prawa() }
            }
        } else {
            Column(verticalArrangement = odstep) { lewa(); prawa() }
        }
    }
}
