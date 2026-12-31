package io.github.marionator5000.rachunki.dane

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.marionator5000.rachunki.R
import io.github.marionator5000.rachunki.pusty.PustyEkran
import io.github.marionator5000.rachunki.wyglad.Komunikat
import io.github.marionator5000.rachunki.wyglad.LocalKolory
import io.github.marionator5000.rachunki.wyglad.Panel
import io.github.marionator5000.rachunki.wyglad.Pismo
import io.github.marionator5000.rachunki.wyglad.PrzyciskGlowny
import io.github.marionator5000.rachunki.wyglad.PrzyciskZwykly
import io.github.marionator5000.rachunki.wyglad.Przyciski
import io.github.marionator5000.rachunki.wyglad.Tekst
import io.github.marionator5000.rachunki.wyglad.zlote
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** [zapisUdany] null oznacza, że nic jeszcze nie zapisywano. */
@Composable
fun PanelDanych(stan: StanDanych, zapisUdany: Boolean?, wczytaj: (uri: String) -> Unit, zapisz: (uri: String) -> Unit) {
    // Dysk Google i menedżery plików podają różne typy, więc nie zawężamy wyboru. Treść i tak sprawdzamy.
    val wybor = rememberLauncherForActivityResult(OpenDocument()) { uri -> uri?.let { wczytaj(it.toString()) } }
    val nowyPlik = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri -> uri?.let { zapisz(it.toString()) } }
    Panel(stringResource(R.string.dane_tytul)) {
        when (stan) {
            StanDanych.Ladowanie -> Tekst(stringResource(R.string.ladowanie), przygaszony = true)
            StanDanych.Pusto -> Tekst(stringResource(R.string.dane_pusto))
            StanDanych.Blad -> Komunikat(stringResource(R.string.dane_blad), stringResource(R.string.dane_blad_rada), ostrzezenie = true)
            is StanDanych.Sa -> {
                val ile = stan.podsumowanie.rachunkow
                Tekst(pluralStringResource(R.plurals.rachunkow, ile, ile))
            }
        }
        when (zapisUdany) {
            true -> Komunikat(stringResource(R.string.dane_zapisano), stringResource(R.string.dane_zapisano_opis))
            false -> Komunikat(stringResource(R.string.dane_zapis_blad), stringResource(R.string.dane_zapis_blad_rada), ostrzezenie = true)
            null -> Unit
        }
        Przyciski {
            val sa = stan is StanDanych.Sa
            val otworz = { wybor.launch(arrayOf("*/*")) }
            if (sa) PrzyciskZwykly(stringResource(R.string.dane_wczytaj), akcja = otworz) else PrzyciskGlowny(stringResource(R.string.dane_wczytaj), akcja = otworz)
            PrzyciskZwykly(stringResource(R.string.dane_zapisz), wlaczony = sa) { nowyPlik.launch(nazwaPliku(LocalDateTime.now())) }
        }
    }
}

fun nazwaPliku(teraz: LocalDateTime): String = "moje-oplaty-${DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm").format(teraz)}.json"

/** [sprawdzenie] mówi słowami, czy suma się zgadza. Null, gdy nie ma jej z czym porównać. */
data class WierszSumy(val rok: Int, val suma: Long, val sprawdzenie: String? = null)

@Composable
fun SumyLat(wiersze: List<WierszSumy>) {
    val k = LocalKolory.current
    Column {
        for (w in wiersze) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(16.dp)) {
                Text(w.rok.toString(), color = k.tekst, style = Pismo.liczba)
                Text(zlote(w.suma), Modifier.weight(1f), k.tekst, textAlign = TextAlign.End, style = Pismo.liczba)
                if (w.sprawdzenie != null) Text(w.sprawdzenie, Modifier.weight(1f), k.przygaszony, style = Pismo.tekst)
            }
            HorizontalDivider(color = k.linia)
        }
    }
}

/** Ekran startowy do czasu powstania listy płatności. */
@Composable
fun PlatnosciEkran(stan: StanDanych, doUstawien: () -> Unit) {
    when (stan) {
        StanDanych.Ladowanie -> Tekst(stringResource(R.string.ladowanie), Modifier.padding(24.dp), przygaszony = true)
        StanDanych.Pusto -> PustyEkran(R.string.pusto_dane_tytul, R.string.pusto_dane) {
            PrzyciskGlowny(stringResource(R.string.pusto_dane_dalej), akcja = doUstawien)
        }
        StanDanych.Blad -> PustyEkran(R.string.dane_blad, R.string.dane_blad_rada)
        is StanDanych.Sa -> Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp).widthIn(max = 560.dp), Arrangement.spacedBy(12.dp),
        ) {
            Tekst(stringResource(R.string.historia_opis), przygaszony = true)
            Panel(stringResource(R.string.sumy_lat)) { SumyLat(stan.podsumowanie.sumyLat.map { (rok, suma) -> WierszSumy(rok, suma) }) }
        }
    }
}
