package io.github.marionator5000.rachunki.rok

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.marionator5000.rachunki.R
import io.github.marionator5000.rachunki.dane.Kategoria
import io.github.marionator5000.rachunki.wyglad.LocalKolory
import io.github.marionator5000.rachunki.wyglad.Panel
import io.github.marionator5000.rachunki.wyglad.Pismo
import io.github.marionator5000.rachunki.wyglad.PrzyciskZwykly
import io.github.marionator5000.rachunki.wyglad.Tekst
import io.github.marionator5000.rachunki.wyglad.kategoria
import io.github.marionator5000.rachunki.wyglad.pelneZlote
import io.github.marionator5000.rachunki.wyglad.zlote
import io.github.marionator5000.rachunki.wykresy.DwieLinie
import io.github.marionator5000.rachunki.wykresy.Kolumna
import io.github.marionator5000.rachunki.wykresy.Legenda
import io.github.marionator5000.rachunki.wykresy.SlupkiZlozone

/** Na wykresach kwoty są w złotych. */
fun Long.naZlote(): Double = this / 100.0
val naOsi: (Double) -> String = { pelneZlote(Math.round(it * 100)) }

@Composable
fun WykresyRoku(s: StanRoku.Jest, wlicz: (Long, Boolean) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val odstep = Arrangement.spacedBy(12.dp)
    if (maxWidth >= 900.dp) {
        Row(horizontalArrangement = odstep) {
            Wydatki(s, Modifier.weight(2f))
            Porownanie(s, Modifier.weight(1f), wlicz)
        }
    } else {
        Column(verticalArrangement = odstep) {
            Wydatki(s, Modifier)
            Porownanie(s, Modifier, wlicz)
        }
    }
}

@Composable
private fun Wydatki(s: StanRoku.Jest, modifier: Modifier) = Panel(stringResource(R.string.rok_wydatki), modifier, stringResource(R.string.rok_jednostka_zl)) {
    val kol = LocalKolory.current
    val skroty = stringArrayResource(R.array.miesiace_skrot)
    val miesiace = stringArrayResource(R.array.miesiace)
    val kolory = s.wydatki.kategorie.map { kol.kategoria(it.kolor) }
    val dane = s.wydatki.miesiace.mapIndexed { i, kwoty ->
        val czesci = s.wydatki.kategorie.zip(kwoty).filter { it.second != 0L }.reversed().joinToString("\n") { (k, w) -> "${k.nazwa}: ${zlote(w)}" }
        Kolumna(skroty[i], kwoty.map { it.naZlote() }, listOf("${miesiace[i]} ${s.tabela.rok}: ${zlote(kwoty.sum())}", czesci).filter { it.isNotEmpty() }.joinToString("\n"))
    }
    val opis = stringResource(R.string.rok_wydatki) + ". " + s.wydatki.miesiace.mapIndexed { i, k -> "${miesiace[i]}: ${pelneZlote(k.sum())} zł" }.joinToString(", ")
    SlupkiZlozone(opis, dane, kolory, naOsi)
    Legenda(kolory.zip(s.wydatki.kategorie.map { it.nazwa }))
}

@Composable
private fun Porownanie(s: StanRoku.Jest, modifier: Modifier, wlicz: (Long, Boolean) -> Unit) = Panel(stringResource(R.string.rok_porownanie), modifier, stringResource(R.string.rok_jednostka_zl)) {
    val skroty = stringArrayResource(R.array.miesiace_skrot).toList()
    val miesiace = stringArrayResource(R.array.miesiace)
    val rok = s.tabela.rok
    val poprzedni = s.porownanie.poprzedni ?: List(12) { null }
    val opisy = (0..11).map { i ->
        miesiace[i] + listOf(rok to s.porownanie.ten[i], rok - 1 to poprzedni[i]).filter { it.second != null }.joinToString("") { (r, k) -> "\n$r: ${zlote(k!!)}" }
    }
    val opis = stringResource(R.string.rok_porownanie) + ". " + opisy.joinToString("; ") { it.replace("\n", ", ") }
    DwieLinie(opis, skroty, s.porownanie.ten.map { it?.naZlote() }, poprzedni.map { it?.naZlote() }, "$rok" to if (s.porownanie.poprzedni == null) "" else "${rok - 1}", opisy, naOsi)

    var wybor by rememberSaveable { mutableStateOf(false) }
    val bez = s.kategorie.filter { it.id in s.pominiete }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Tekst(
            if (bez.isEmpty()) stringResource(R.string.rok_wszystkie_kategorie) else stringResource(R.string.rok_bez, bez.joinToString { it.nazwa }),
            Modifier.weight(1f), przygaszony = true,
        )
        PrzyciskZwykly(stringResource(if (wybor) R.string.schowaj else R.string.zmien)) { wybor = !wybor }
    }
    if (wybor) WyborKategorii(s.kategorie, s.pominiete, wlicz)
}

@Composable
private fun WyborKategorii(kategorie: List<Kategoria>, pominiete: Set<Long>, wlicz: (Long, Boolean) -> Unit) = FlowRow(Modifier, Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
    val k = LocalKolory.current
    for (kat in kategorie) {
        val jest = kat.id !in pominiete
        Row(
            Modifier.border(if (jest) 2.dp else 1.dp, if (jest) k.akcent else k.linia, RoundedCornerShape(4.dp))
                .toggleable(jest, role = Role.Checkbox) { wlicz(kat.id, it) }.heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { Text(if (jest) "✓ ${kat.nazwa}" else kat.nazwa, color = if (jest) k.tekst else k.przygaszony, style = Pismo.przycisk) }
    }
}
