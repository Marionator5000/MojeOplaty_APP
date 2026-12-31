package io.github.marionator5000.rachunki.rok

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.marionator5000.rachunki.R
import io.github.marionator5000.rachunki.obliczenia.TabelaRoku
import io.github.marionator5000.rachunki.obliczenia.Wiersz
import io.github.marionator5000.rachunki.obliczenia.krycie
import io.github.marionator5000.rachunki.wyglad.LocalKolory
import io.github.marionator5000.rachunki.wyglad.Pismo
import io.github.marionator5000.rachunki.wyglad.kategoria
import io.github.marionator5000.rachunki.wyglad.pelneZlote
import io.github.marionator5000.rachunki.wyglad.tloKomorki
import io.github.marionator5000.rachunki.wyglad.zeZnakiem
import io.github.marionator5000.rachunki.wyglad.zlote
import kotlin.math.absoluteValue

/** Szerokości kolumn. Rosną z czcionką, a gdy zostaje miejsce, miesiące się rozciągają. */
private class Kolumny(val nazwa: Dp, val miesiac: Dp, val suma: Dp, val lata: Dp)

private val WYSOKOSC = 48.dp

@Composable
fun TabelaRokuWidok(
    stan: StanRoku.Jest, wyroznij: (Int) -> Unit, przestaw: (Long) -> Unit, przestawWszystkie: () -> Unit, otworz: ((Long, String) -> Unit)?,
) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val skala = LocalDensity.current.fontScale
    val nazwa = 184.dp * minOf(skala, 1.4f)
    val suma = 86.dp * skala
    val lata = 72.dp
    val k = Kolumny(nazwa, maxOf(58.dp * skala, (maxWidth - nazwa - suma * 2 - lata) / 12), suma, lata)
    // Wszystkie wiersze dzielą jedno przewinięcie, a nazwa stoi poza nim, więc nigdy nie znika z oczu.
    val przewiniecie = rememberScrollState()
    val t = stan.tabela
    Column {
        Naglowek(stan, k, przewiniecie, wyroznij, przestawWszystkie)
        for (kat in t.kategorie) {
            val zwinieta = kat.kategoria.id in stan.zwiniete
            HorizontalDivider(color = LocalKolory.current.przygaszony)
            WierszTabeli(kat.kategoria.nazwa, kat.wiersz, stan, k, przewiniecie, gruby = true) {
                NazwaKategorii(kat.kategoria.nazwa, LocalKolory.current.kategoria(kat.kategoria.kolor), zwinieta) { przestaw(kat.kategoria.id) }
            }
            if (!zwinieta) {
                for (o in kat.oplaty) {
                    HorizontalDivider(color = LocalKolory.current.linia)
                    WierszTabeli(o.oplata.nazwa, o.wiersz, stan, k, przewiniecie, gruby = false, otworz = otworz?.let { { m -> it(o.oplata.id, m) } }) {
                        Text(o.oplata.nazwa, Modifier.padding(start = 28.dp, end = 6.dp), LocalKolory.current.tekst, style = Pismo.maly)
                    }
                }
            }
        }
        HorizontalDivider(color = LocalKolory.current.przygaszony)
        WierszTabeli(stringResource(R.string.rok_wiersz_razem), t.razem, stan, k, przewiniecie, gruby = true) {
            Text(stringResource(R.string.rok_wiersz_razem), color = LocalKolory.current.tekst, style = Pismo.przycisk)
        }
    }
}

@Composable
private fun Naglowek(stan: StanRoku.Jest, k: Kolumny, przewiniecie: ScrollState, wyroznij: (Int) -> Unit, przestawWszystkie: () -> Unit) {
    val kol = LocalKolory.current
    val skroty = stringArrayResource(R.array.miesiace_skrot)
    val pelne = stringArrayResource(R.array.miesiace)
    val wszystkie = stan.zwiniete.size == stan.tabela.kategorie.size
    Row(Modifier.height(IntrinsicSize.Min)) {
        Box(Modifier.width(k.nazwa).heightIn(min = WYSOKOSC).fillMaxHeight().clickable(role = Role.Button, onClick = przestawWszystkie), Alignment.CenterStart) {
            Text(stringResource(if (wszystkie) R.string.rozwin_wszystkie else R.string.zwin_wszystkie), color = kol.przygaszony, style = Pismo.maly)
        }
        Row(Modifier.horizontalScroll(przewiniecie)) {
            for (m in 1..12) {
                val jest = stan.miesiac == m
                Box(
                    Modifier.width(k.miesiac).fillMaxHeight().heightIn(min = WYSOKOSC).selectable(jest, role = Role.Tab) { wyroznij(m) }
                        .semantics { contentDescription = pelne[m - 1] }.padding(end = 6.dp),
                    Alignment.CenterEnd,
                ) {
                    Text(
                        skroty[m - 1], color = if (jest) kol.tekst else kol.przygaszony, style = Pismo.maly,
                        fontWeight = if (jest) FontWeight.SemiBold else null, textDecoration = if (jest) TextDecoration.Underline else null,
                    )
                }
            }
            NaglowekKolumny(stringResource(R.string.rok_suma), k.suma)
            NaglowekKolumny(opisPorownania(stan.tabela, skroty), k.suma)
            NaglowekKolumny(stringResource(R.string.rok_wszystkie_lata, stan.lata.first()), k.lata)
        }
    }
}

@Composable
private fun opisPorownania(t: TabelaRoku, skroty: Array<String>) = when {
    t.razem.zmiana == null -> ""
    t.porownywaneMiesiace < 12 -> stringResource(R.string.rok_wobec_czesc, t.rok - 1, skroty[0], skroty[t.porownywaneMiesiace - 1])
    else -> stringResource(R.string.rok_wobec, t.rok - 1)
}

@Composable
private fun NaglowekKolumny(tekst: String, szerokosc: Dp) = Box(Modifier.width(szerokosc).fillMaxHeight().padding(end = 6.dp), Alignment.CenterEnd) {
    Text(tekst, color = LocalKolory.current.przygaszony, style = Pismo.maly, textAlign = TextAlign.End)
}

@Composable
private fun NazwaKategorii(nazwa: String, kolor: Color, zwinieta: Boolean, przestaw: () -> Unit) {
    val akcja = stringResource(if (zwinieta) R.string.rozwin else R.string.zwin)
    Row(
        Modifier.fillMaxWidth().fillMaxHeight().clickable(onClickLabel = akcja, role = Role.Button, onClick = przestaw).semantics { stateDescription = if (zwinieta) "▸" else "▾" },
        Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
    ) {
        Text(if (zwinieta) "▸" else "▾", Modifier.width(18.dp), LocalKolory.current.przygaszony, style = Pismo.tytul)
        Box(Modifier.size(10.dp).background(kolor))
        Text(nazwa, Modifier.padding(end = 4.dp), LocalKolory.current.tekst, style = Pismo.przycisk)
    }
}

@Composable
private fun WierszTabeli(
    nazwa: String, w: Wiersz, stan: StanRoku.Jest, k: Kolumny, przewiniecie: ScrollState, gruby: Boolean,
    otworz: ((String) -> Unit)? = null, komorkaNazwy: @Composable () -> Unit,
) {
    val kol = LocalKolory.current
    val miesiace = stringArrayResource(R.array.miesiace)
    val rok = stan.tabela.rok
    val tla = if (gruby) List(12) { null } else krycie(w.miesiace)
    val waga = if (gruby) FontWeight.SemiBold else FontWeight.Normal
    Row(Modifier.height(IntrinsicSize.Min)) {
        Box(Modifier.width(k.nazwa).heightIn(min = WYSOKOSC).fillMaxHeight(), Alignment.CenterStart) { komorkaNazwy() }
        Row(Modifier.horizontalScroll(przewiniecie)) {
            w.miesiace.forEachIndexed { i, kwota ->
                val opis = stringResource(R.string.komorka_opis, nazwa, miesiace[i], rok, kwota?.let(::zlote) ?: stringResource(R.string.brak_rachunku))
                val dotyk = if (kwota != null && otworz != null) Modifier.clickable { otworz("%04d-%02d".format(rok, i + 1)) } else Modifier
                Box(
                    Modifier.width(k.miesiac).fillMaxHeight().background(tla[i]?.let(kol::tloKomorki) ?: Color.Transparent)
                        .then(dotyk).semantics(mergeDescendants = true) { contentDescription = opis }.padding(end = 6.dp),
                    Alignment.CenterEnd,
                ) {
                    val wyrozniony = stan.miesiac == i + 1
                    Text(
                        kwota?.let(::pelneZlote) ?: "·", color = if (kwota == null) kol.przygaszony else kol.tekst, style = Pismo.komorka,
                        fontWeight = if (wyrozniony) FontWeight.SemiBold else waga, textDecoration = if (wyrozniony) TextDecoration.Underline else null, softWrap = false,
                    )
                }
            }
            Liczba(pelneZlote(w.suma), k.suma, FontWeight.SemiBold, kol.tekst)
            Liczba(w.zmiana?.let { zeZnakiem(pelneZlote(it)) }.orEmpty(), k.suma, waga, kol.przygaszony)
            Iskra(w.lata, stan.lata.indexOf(rok), Modifier.width(k.lata).fillMaxHeight())
        }
    }
}

@Composable
private fun Liczba(tekst: String, szerokosc: Dp, waga: FontWeight, kolor: Color) = Box(Modifier.width(szerokosc).fillMaxHeight().padding(end = 6.dp), Alignment.CenterEnd) {
    Text(tekst, color = kolor, style = Pismo.komorka, fontWeight = waga, softWrap = false)
}

/** Kształt wielu lat bez liczb. Dokładne sumy są w analizie, więc TalkBack go pomija. */
@Composable
private fun Iskra(lata: List<Long>, wybrany: Int, modifier: Modifier) {
    val kol = LocalKolory.current
    Canvas(modifier.padding(horizontal = 6.dp, vertical = 14.dp)) {
        val najwieksza = lata.maxOf { it.absoluteValue }.coerceAtLeast(1)
        fun punkt(i: Int) = Offset(if (lata.size == 1) size.width else i * size.width / (lata.size - 1), size.height * (1 - lata[i].absoluteValue.toFloat() / najwieksza))
        val linia = Path().apply { lata.indices.forEach { i -> punkt(i).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
        drawPath(linia, kol.przygaszony, style = Stroke(1.5.dp.toPx()))
        if (wybrany >= 0) drawCircle(kol.akcent, 3.dp.toPx(), punkt(wybrany))
    }
}
