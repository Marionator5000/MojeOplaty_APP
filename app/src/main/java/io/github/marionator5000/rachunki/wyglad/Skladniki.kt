package io.github.marionator5000.rachunki.wyglad

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.marionator5000.rachunki.R

private val Rog = RoundedCornerShape(4.dp)
private val WysokoscDotyku = 48.dp

@Composable
fun Panel(tytul: String, modifier: Modifier = Modifier, opis: String? = null, tresc: @Composable ColumnScope.() -> Unit) {
    val k = LocalKolory.current
    Column(
        modifier.fillMaxWidth().clip(Rog).background(k.panel).border(1.dp, k.linia, Rog).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column {
            Text(tytul, Modifier.semantics { heading() }, k.tekst, style = Pismo.naglowek)
            if (opis != null) Text(opis, color = k.przygaszony, style = Pismo.maly)
        }
        tresc()
    }
}

@Composable
fun Tekst(tekst: String, modifier: Modifier = Modifier, przygaszony: Boolean = false) =
    Text(tekst, modifier, if (przygaszony) LocalKolory.current.przygaszony else LocalKolory.current.tekst, style = Pismo.tekst)

@Composable
fun PrzyciskGlowny(tekst: String, modifier: Modifier = Modifier, wlaczony: Boolean = true, akcja: () -> Unit) {
    val k = LocalKolory.current
    Button(
        akcja, modifier.heightIn(min = WysokoscDotyku), wlaczony, Rog,
        ButtonDefaults.buttonColors(k.akcent, k.naAkcencie), contentPadding = Odstep,
    ) { Text(tekst, style = Pismo.przycisk) }
}

@Composable
fun PrzyciskZwykly(tekst: String, modifier: Modifier = Modifier, wlaczony: Boolean = true, akcja: () -> Unit) {
    val k = LocalKolory.current
    OutlinedButton(
        akcja, modifier.heightIn(min = WysokoscDotyku), wlaczony, Rog,
        ButtonDefaults.outlinedButtonColors(contentColor = k.tekst), border = BorderStroke(1.dp, k.przygaszony), contentPadding = Odstep,
    ) { Text(tekst, style = Pismo.przycisk) }
}

private val Odstep = PaddingValues(horizontal = 18.dp, vertical = 10.dp)

/** Rząd przycisków, który przy dużej czcionce łamie się na kolejne wiersze. */
@Composable
fun Przyciski(modifier: Modifier = Modifier, tresc: @Composable () -> Unit) =
    FlowRow(modifier, Arrangement.spacedBy(10.dp), Arrangement.spacedBy(10.dp)) { tresc() }

/** Jeden wybór z kilku. Wybrany ma „✓” i grubszą ramkę, więc nie polega na samym kolorze. */
@Composable
fun <T> Wybor(opcje: List<Pair<T, String>>, wybrana: T, modifier: Modifier = Modifier, zmien: (T) -> Unit) {
    FlowRow(modifier.selectableGroup(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
        for ((wartosc, nazwa) in opcje) Opcja(nazwa, wartosc == wybrana) { zmien(wartosc) }
    }
}

@Composable
fun Opcja(nazwa: String, jest: Boolean, wybierz: () -> Unit) {
    val k = LocalKolory.current
    Row(
        Modifier.clip(Rog)
            .border(if (jest) 2.dp else 1.dp, if (jest) k.akcent else k.linia, Rog)
            .selectable(jest, role = Role.RadioButton, onClick = wybierz)
            .heightIn(min = WysokoscDotyku).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (jest) "✓ $nazwa" else nazwa, color = if (jest) k.tekst else k.przygaszony, style = Pismo.przycisk)
    }
}

/** Wynik działania. TalkBack czyta go od razu po pojawieniu się. */
@Composable
fun Komunikat(tytul: String, tekst: String?, modifier: Modifier = Modifier, ostrzezenie: Boolean = false) {
    val k = LocalKolory.current
    val kolor = if (ostrzezenie) k.ostrzezenie else k.tekst
    Column(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .border(1.dp, if (ostrzezenie) k.ostrzezenie else k.linia, Rog).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(if (ostrzezenie) "! $tytul" else tytul, color = kolor, style = Pismo.naglowek)
        if (tekst != null) Text(tekst, color = k.tekst, style = Pismo.tekst)
    }
}

/** Krótka wiadomość nad ekranem, widoczna na każdej zakładce. */
@Composable
fun Pasek(tekst: String, pokaz: () -> Unit) {
    val k = LocalKolory.current
    Row(
        Modifier.fillMaxWidth().background(k.panel).padding(horizontal = 20.dp, vertical = 8.dp),
        Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
    ) {
        Tekst(tekst, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
        PrzyciskZwykly(stringResource(R.string.pokaz), akcja = pokaz)
    }
    HorizontalDivider(color = k.linia)
}

/** Jedna ważna liczba z podpisem. TalkBack czyta ją jako całość. */
@Composable
fun LiczbaWPanelu(tytul: String, wartosc: String, modifier: Modifier = Modifier, opis: String? = null) {
    val k = LocalKolory.current
    Column(modifier.clip(Rog).background(k.panel).border(1.dp, k.linia, Rog).padding(16.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(2.dp)) {
        Text(tytul, color = k.przygaszony, style = Pismo.maly)
        Text(wartosc, color = k.tekst, style = Pismo.duzaLiczba)
        if (opis != null) Text(opis, color = k.przygaszony, style = Pismo.maly)
    }
}
