package io.github.marionator5000.rachunki.nawigacja

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.marionator5000.rachunki.Kontener
import io.github.marionator5000.rachunki.R
import io.github.marionator5000.rachunki.aktualizacje.PasekAktualizacji
import io.github.marionator5000.rachunki.analiza.AnalizaEkran
import io.github.marionator5000.rachunki.analiza.AnalizaViewModel
import io.github.marionator5000.rachunki.dane.PlatnosciEkran
import io.github.marionator5000.rachunki.kopia.WczytywanieEkran
import io.github.marionator5000.rachunki.logi.LogiEkran
import io.github.marionator5000.rachunki.pusty.PustyEkran
import io.github.marionator5000.rachunki.rachunek.RachunekEkran
import io.github.marionator5000.rachunki.rachunek.RachunekViewModel
import io.github.marionator5000.rachunki.rok.RokEkran
import io.github.marionator5000.rachunki.rok.RokViewModel
import io.github.marionator5000.rachunki.ustawienia.UstawieniaEkran
import io.github.marionator5000.rachunki.wyglad.LocalKolory
import io.github.marionator5000.rachunki.wyglad.Pasek
import io.github.marionator5000.rachunki.wyglad.Pismo

@Composable
fun Aplikacja(kontener: Kontener) {
    val stos = rememberNavBackStack(ZapisEkranow, Ekran.Platnosci)
    val aktualizacja by kontener.aktualizacje.stan.collectAsStateWithLifecycle()
    val obecny = stos.last()
    LaunchedEffect(obecny) { kontener.zapiszEkran(obecny as Ekran) }
    val zalegla by kontener.kopiaZalegla.collectAsStateWithLifecycle()
    val dane by kontener.stanDanych.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(LocalKolory.current.tlo).safeDrawingPadding()) {
        PasekZakladek(Zakladka.entries.last { z -> stos.any { it == z.ekran } }) { stos.przejdzDo(it) }
        if (Ekran.Ustawienia !in stos) {
            if (zalegla) Pasek(stringResource(R.string.kopia_zalegla)) { stos.przejdzDo(Ekran.Ustawienia) }
            PasekAktualizacji(aktualizacja) { stos.przejdzDo(Ekran.Ustawienia) }
        }
        NavDisplay(
            backStack = stos,
            modifier = Modifier.weight(1f),
            onBack = { stos.wstecz() },
            entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
            entryProvider = entryProvider {
                entry<Ekran.Platnosci> { PlatnosciEkran(dane, doUstawien = { stos.przejdzDo(Ekran.Ustawienia) }) }
                entry<Ekran.Rok> { RokEkran(viewModel { RokViewModel(kontener.historia, createSavedStateHandle(), kontener.ustawienia.pominieteKategorie, kontener.ustawienia::ustawPominieteKategorie) }, doUstawien = { stos.przejdzDo(Ekran.Ustawienia) }, otworzRachunek = { o, m -> stos.otworz(Ekran.Rachunek(o, m)) }) }
                entry<Ekran.Rachunek> { e ->
                    RachunekEkran(
                        viewModel { RachunekViewModel(kontener.historia, e.oplata, e.miesiac, e.id) }, wroc = { stos.zamknij(e) },
                        otworz = { r -> stos.zamien(e, Ekran.Rachunek(r.oplata, r.miesiac, r.id)) },
                    )
                }
                entry<Ekran.Analiza> { AnalizaEkran(viewModel { AnalizaViewModel(kontener.historia, createSavedStateHandle()) }, doUstawien = { stos.przejdzDo(Ekran.Ustawienia) }) }
                entry<Ekran.Oplaty> { PustyEkran(R.string.pusto_oplaty_tytul, R.string.pusto_oplaty) }
                entry<Ekran.Ustawienia> {
                    UstawieniaEkran(
                        kontener, otworzLogi = { stos.otworz(Ekran.Logi) },
                        wczytajPlik = { stos.otworz(Ekran.WczytajPlik(it)) }, wczytajKopie = { stos.otworz(Ekran.WczytajKopie(it)) },
                    )
                }
                entry<Ekran.Logi> { LogiEkran(kontener.logi, wroc = { stos.zamknij(Ekran.Logi) }) }
                entry<Ekran.WczytajKopie> { ekran ->
                    WczytywanieEkran(viewModel { kontener.wczytywanieViewModel { kontener.kopia.pobierz(ekran.id) } }, wroc = { stos.zamknij(ekran) })
                }
                entry<Ekran.WczytajPlik> { ekran ->
                    WczytywanieEkran(viewModel { kontener.wczytywanieViewModel { kontener.otworzPlik(ekran.uri) } }, wroc = { stos.zamknij(ekran) })
                }
            },
        )
    }
}

/** Zakładka zawsze leży tuż nad Płatnościami, więc „wstecz” wraca na start, a potem wychodzi z aplikacji. */
internal fun MutableList<NavKey>.przejdzDo(ekran: Ekran) {
    while (size > 1) removeAt(lastIndex)
    if (ekran != Ekran.Platnosci) add(ekran)
}

// Podczas animacji stary ekran jeszcze przyjmuje dotknięcia, więc każda zmiana sprawdza, co jest na wierzchu.

internal fun MutableList<NavKey>.otworz(ekran: Ekran) {
    if (last() != ekran) add(ekran)
}

internal fun MutableList<NavKey>.zamknij(ekran: Ekran) {
    if (last() == ekran) wstecz()
}

/** Sąsiedni rachunek zajmuje miejsce obecnego, więc „wstecz” wraca do tabeli, a nie przez wszystkie obejrzane. */
internal fun MutableList<NavKey>.zamien(ekran: Ekran, na: Ekran) {
    if (last() == ekran) this[lastIndex] = na
}

internal fun MutableList<NavKey>.wstecz() {
    if (size > 1) removeAt(lastIndex)
}

@Composable
private fun PasekZakladek(wybrana: Zakladka, wybierz: (Ekran) -> Unit) {
    val k = LocalKolory.current
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp).selectableGroup(),
        Arrangement.spacedBy(4.dp),
    ) {
        for (z in Zakladka.entries) {
            val jest = z == wybrana
            Box(
                Modifier.selectable(jest, role = Role.Tab) { wybierz(z.ekran) }.heightIn(min = 56.dp)
                    .drawBehind {
                        if (jest) drawRect(k.akcent, Offset(0f, size.height - 3.dp.toPx()), Size(size.width, 3.dp.toPx()))
                    }.padding(horizontal = 16.dp),
                Alignment.Center,
            ) { Text(stringResource(z.nazwa), color = if (jest) k.tekst else k.przygaszony, style = Pismo.przycisk) }
        }
    }
    HorizontalDivider(color = k.linia)
}
