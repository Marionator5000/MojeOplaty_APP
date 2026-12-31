package io.github.marionator5000.rachunki.wykresy

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import io.github.marionator5000.rachunki.wyglad.Kolory
import io.github.marionator5000.rachunki.wyglad.LocalKolory
import io.github.marionator5000.rachunki.wyglad.Pismo
import io.github.marionator5000.rachunki.wyglad.kategoria

/** Miejsce na wykresie i tekst, który pojawia się po dotknięciu. */
class Znak(val miejsce: Offset, val opis: String)

private class Obraz(val znaki: List<Znak>, val rysuj: DrawScope.(dotkniety: Int?) -> Unit)

/** Podpisy i oś, wspólne dla wszystkich wykresów. */
private class Pisak(val miernik: TextMeasurer, val styl: TextStyle, val k: Kolory, private val gestosc: Density) {
    fun szerokosc(t: String) = miernik.measure(t, styl).size.width.toFloat()
    val wiersz = miernik.measure("0", styl).size.height.toFloat()
    fun dp(d: Dp) = with(gestosc) { d.toPx() }

    fun pole(rozmiar: Size, wartosci: List<Double>, format: (Double) -> String): Pole {
        val szkic = Pole(0f, 0f, 1f, 1f, wartosci)
        val lewa = szkic.podzialka.maxOf { szerokosc(format(it)) } + dp(8.dp)
        return Pole(lewa, wiersz + dp(6.dp), rozmiar.width - dp(2.dp), rozmiar.height - wiersz - dp(8.dp), wartosci)
    }

    fun DrawScope.os(p: Pole, format: (Double) -> String) {
        for (w in p.podzialka) {
            drawLine(if (w == 0.0) k.przygaszony else k.linia, Offset(p.lewa, p.y(w)), Offset(p.prawa, p.y(w)), 1.dp.toPx())
            val t = format(w)
            drawText(miernik, t, Offset(p.lewa - dp(8.dp) - szerokosc(t), p.y(w) - wiersz / 2), styl)
        }
    }

    /** Tekst wyśrodkowany na [x], ale nigdy poza wykresem. */
    fun DrawScope.napis(t: String, x: Float, y: Float, gruby: Boolean = false, kolor: Color = k.przygaszony) {
        val w = szerokosc(t)
        val s = styl.copy(color = if (gruby) k.tekst else kolor, fontWeight = if (gruby) FontWeight.SemiBold else FontWeight.Normal)
        drawText(miernik, t, Offset((x - w / 2).coerceIn(0f, maxOf(0f, size.width - w)), y.coerceAtLeast(0f)), s)
    }

    fun DrawScope.podpisy(p: Pole, teksty: List<String>, srodki: List<Float>, gruby: Int? = null) {
        val widoczne = teksty.indices.filter { teksty[it].isNotEmpty() }
        val odstep = if (widoczne.size > 1) (srodki[widoczne.last()] - srodki[widoczne.first()]) / (widoczne.size - 1) else size.width
        val najszerszy = widoczne.maxOfOrNull { szerokosc(teksty[it]) } ?: return
        for (n in ktorePodpisy(widoczne.size, najszerszy + dp(6.dp), odstep)) {
            val i = widoczne[n]
            napis(teksty[i], srodki[i], p.dol + dp(6.dp), gruby = i == gruby)
        }
    }

    /** Nazwy przy końcach linii. Gdy końce są blisko siebie, niższa schodzi, żeby się nie zasłaniały. */
    fun DrawScope.nazwyLinii(p: Pole, x: List<Float>, linie: List<Pair<String, List<Double?>>>) {
        val konce = linie.mapNotNull { (nazwa, w) -> w.indexOfLast { it != null }.takeIf { it >= 0 }?.let { i -> Triple(nazwa, x[i], p.y(w[i]!!)) } }.sortedBy { it.third }
        var wolne = 0f
        for ((nazwa, kx, ky) in konce) {
            val y = maxOf(ky - wiersz / 2, wolne)
            val pierwsza = nazwa == linie[0].first
            drawText(miernik, nazwa, Offset(kx + dp(8.dp), y), styl.copy(color = if (pierwsza) k.tekst else k.przygaszony, fontWeight = if (pierwsza) FontWeight.SemiBold else null))
            wolne = y + wiersz
        }
    }
}

@Composable
private fun rememberPisak(): Pisak {
    val k = LocalKolory.current
    val miernik = rememberTextMeasurer(64)
    val gestosc = LocalDensity.current
    return remember(k, miernik, gestosc) { Pisak(miernik, Pismo.os.copy(color = k.przygaszony), k, gestosc) }
}

/** Płótno, dotyk i dymek. TalkBack czyta [opis] zamiast rysunku. [klucz] zmienia się razem z danymi i chowa dymek. */
@Composable
private fun Ramka(opis: String, wysokosc: Dp, klucz: Any?, tylkoX: Boolean = true, buduj: (Size) -> Obraz) {
    val k = LocalKolory.current
    var dotkniety by remember(klucz) { mutableStateOf<Int?>(null) }
    var rozmiar by remember { mutableStateOf(Size.Zero) }
    val obecne by rememberUpdatedState(buduj)
    Box(Modifier.fillMaxWidth().height(wysokosc * LocalDensity.current.fontScale.coerceIn(1f, 1.5f))) {
        Canvas(
            Modifier.fillMaxSize().semantics { contentDescription = opis }.pointerInput(klucz) {
                detectTapGestures { m ->
                    val nowy = najblizszy(obecne(size.toSize()).znaki.map { it.miejsce.x to it.miejsce.y }, m.x, m.y, tylkoX)
                    rozmiar = size.toSize()
                    dotkniety = nowy.takeIf { it != dotkniety }
                }
            },
        ) { buduj(size).rysuj(this, dotkniety) }
        val znak = dotkniety?.let { i -> buduj(rozmiar).znaki.getOrNull(i) }
        if (znak != null) {
            Text(
                znak.opis,
                Modifier.layout { m, c ->
                    val p = m.measure(c.copy(minWidth = 0, minHeight = 0))
                    layout(c.maxWidth, c.maxHeight) {
                        val x = (znak.miejsce.x - p.width / 2).toInt().coerceIn(0, maxOf(0, c.maxWidth - p.width))
                        val nad = (znak.miejsce.y - p.height - 10.dp.toPx()).toInt()
                        p.place(x, if (nad >= 0) nad else (znak.miejsce.y + 10.dp.toPx()).toInt().coerceAtMost(maxOf(0, c.maxHeight - p.height)))
                    }
                }.background(k.panel).border(1.dp, k.przygaszony).padding(horizontal = 10.dp, vertical = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
                k.tekst, style = Pismo.maly,
            )
        }
    }
}

/** Pusty [podpis] oznacza słupek bez podpisu na osi. */
data class Slupek(val podpis: String, val wartosc: Double, val opis: String)

/** [wyroznione] mają pełny kolor, a ostatni z nich także liczbę nad słupkiem. */
@Composable
fun Slupki(opis: String, dane: List<Slupek>, wyroznione: Set<Int>, format: (Double) -> String, wysokosc: Dp = 190.dp, zLiczba: Boolean = true) {
    val pisak = rememberPisak()
    Ramka(opis, wysokosc, dane) { rozmiar ->
        val p = pisak.pole(rozmiar, dane.map { it.wartosc }, format)
        val kol = p.kolumny(dane.size)
        val srodki = kol.map { (it.start + it.endInclusive) / 2 }
        Obraz(dane.indices.map { Znak(Offset(srodki[it], p.y(maxOf(dane[it].wartosc, 0.0))), dane[it].opis) }) { dotkniety ->
            with(pisak) {
                os(p, format)
                dane.forEachIndexed { i, s ->
                    val mocny = i in wyroznione || i == dotkniety
                    slupek(kol[i], p.y(s.wartosc), p.y(0.0), if (mocny) k.akcent else k.akcent.copy(alpha = 0.32f).compositeOver(k.panel))
                }
                val glowny = wyroznione.maxOrNull()
                if (zLiczba && glowny != null) {
                    val t = format(dane[glowny].wartosc)
                    // Liczba bywa szersza od słupka, więc staje nad najwyższym z tych, na które zachodzi.
                    val szczyt = zakryte(srodki, srodki[glowny], szerokosc(t) + dp(4.dp), size.width).maxOf { maxOf(dane[it].wartosc, 0.0) }
                    napis(t, srodki[glowny], p.y(szczyt) - wiersz - dp(2.dp), gruby = true)
                }
                podpisy(p, dane.map { it.podpis }, srodki, glowny)
            }
        }
    }
}

private fun DrawScope.slupek(x: ClosedFloatingPointRange<Float>, y: Float, zero: Float, kolor: Color) {
    if (y == zero) return
    drawRect(kolor, Offset(x.start, minOf(y, zero)), Size(maxOf(x.endInclusive - x.start, 1.dp.toPx()), maxOf(kotlin.math.abs(zero - y), 1.dp.toPx())))
}

/** [czesci] w kolejności kolorów, od dołu. Ujemne układają się pod zerem. */
data class Kolumna(val podpis: String, val czesci: List<Double>, val opis: String)

@Composable
fun SlupkiZlozone(opis: String, dane: List<Kolumna>, kolory: List<Color>, format: (Double) -> String, wysokosc: Dp = 210.dp) {
    val pisak = rememberPisak()
    Ramka(opis, wysokosc, dane) { rozmiar ->
        val p = pisak.pole(rozmiar, dane.flatMap { d -> listOf(d.czesci.filter { it > 0 }.sum(), d.czesci.filter { it < 0 }.sum()) }, format)
        val kol = p.kolumny(dane.size)
        val srodki = kol.map { (it.start + it.endInclusive) / 2 }
        Obraz(dane.indices.map { i -> Znak(Offset(srodki[i], p.y(dane[i].czesci.filter { it > 0 }.sum())), dane[i].opis) }) {
            with(pisak) {
                os(p, format)
                val przerwa = 1.dp.toPx()
                dane.forEachIndexed { i, d ->
                    var gora = 0.0
                    var dol = 0.0
                    d.czesci.forEachIndexed { j, w ->
                        val od = if (w >= 0) gora else dol
                        if (w >= 0) gora += w else dol += w
                        val a = p.y(od)
                        val b = p.y(od + w)
                        // Cienka przerwa rozdziela sąsiednie kolory także tam, gdzie są do siebie podobne.
                        if (w != 0.0) drawRect(kolory[j], Offset(kol[i].start, minOf(a, b)), Size(kol[i].endInclusive - kol[i].start, maxOf(kotlin.math.abs(a - b) - przerwa, przerwa)))
                    }
                }
                podpisy(p, dane.map { it.podpis }, srodki)
            }
        }
    }
}

/** Dwie serie na jednej skali. Druga jest cieńsza i przygaszona. Null przerywa linię. */
@Composable
fun DwieLinie(
    opis: String, podpisy: List<String>, pierwsza: List<Double?>, druga: List<Double?>, nazwy: Pair<String, String>, opisy: List<String>,
    format: (Double) -> String, wysokosc: Dp = 210.dp,
) {
    val pisak = rememberPisak()
    Ramka(opis, wysokosc, listOf(pierwsza, druga)) { rozmiar ->
        val calosc = pisak.pole(rozmiar, (pierwsza + druga).filterNotNull(), format)
        val miejsceNaNazwy = maxOf(pisak.szerokosc(nazwy.first), pisak.szerokosc(nazwy.second)) + pisak.dp(10.dp)
        val x = podpisy.indices.map { i -> calosc.lewa + pisak.dp(6.dp) + i * (calosc.prawa - miejsceNaNazwy - calosc.lewa - pisak.dp(6.dp)) / (podpisy.size - 1).coerceAtLeast(1) }
        Obraz(x.indices.map { i -> Znak(Offset(x[i], calosc.y(maxOf(pierwsza[i] ?: 0.0, druga[i] ?: 0.0))), opisy[i]) }) { dotkniety ->
            with(pisak) {
                os(calosc, format)
                linia(druga, x, calosc, k.przygaszony, 1.5.dp)
                linia(pierwsza, x, calosc, k.akcent, 2.5.dp)
                pierwsza.forEachIndexed { i, w -> if (w != null) drawCircle(k.akcent, (if (i == dotkniety) 5.dp else 3.dp).toPx(), Offset(x[i], calosc.y(w))) }
                podpisy(calosc, podpisy, x)
                nazwyLinii(calosc, x, listOf(nazwy.first to pierwsza, nazwy.second to druga))
            }
        }
    }
}

private fun DrawScope.linia(wartosci: List<Double?>, x: List<Float>, p: Pole, kolor: Color, grubosc: Dp) {
    val sciezka = Path()
    wartosci.forEachIndexed { i, w ->
        if (w != null) if (i > 0 && wartosci[i - 1] != null) sciezka.lineTo(x[i], p.y(w)) else sciezka.moveTo(x[i], p.y(w))
    }
    drawPath(sciezka, kolor, style = Stroke(grubosc.toPx()))
}

/** [x] to rok z ułamkiem. [wyrozniony] to rachunek z wybranego roku. */
data class Punkt(val x: Double, val y: Double, val opis: String, val wyrozniony: Boolean = false)

/** Cena obowiązuje do następnej zmiany, więc linia idzie schodkami. */
@Composable
fun Schodki(opis: String, dane: List<Punkt>, format: (Double) -> String, wysokosc: Dp = 190.dp) {
    val pisak = rememberPisak()
    Ramka(opis, wysokosc, dane) { rozmiar ->
        val p = pisak.pole(rozmiar, dane.map { it.y }, format)
        val od = dane.minOfOrNull { it.x } ?: 0.0
        val zakres = ((dane.maxOfOrNull { it.x } ?: 1.0) - od).takeIf { it > 0 } ?: 1.0
        val x = dane.map { p.x((it.x - od) / zakres) }
        Obraz(dane.indices.map { Znak(Offset(x[it], p.y(dane[it].y)), dane[it].opis) }) { dotkniety ->
            with(pisak) {
                os(p, format)
                if (dane.isNotEmpty()) {
                    val linia = Path().apply { moveTo(x[0], p.y(dane[0].y)); for (i in 1..dane.lastIndex) { lineTo(x[i], p.y(dane[i - 1].y)); lineTo(x[i], p.y(dane[i].y)) } }
                    val tlo = Path().apply { addPath(linia); lineTo(x.last(), p.y(0.0)); lineTo(x[0], p.y(0.0)); close() }
                    drawPath(tlo, k.akcent.copy(alpha = 0.14f))
                    drawPath(linia, k.akcent, style = Stroke(2.dp.toPx()))
                    dotkniety?.let { drawCircle(k.akcent, 5.dp.toPx(), Offset(x[it], p.y(dane[it].y))) }
                    napis(format(dane.last().y), x.last(), p.y(dane.last().y) - wiersz - dp(2.dp), gruby = true)
                    val lata = (kotlin.math.ceil(od).toInt()..(od + zakres).toInt()).toList()
                    podpisy(p, lata.map { it.toString() }, lata.map { p.x((it - od) / zakres) })
                }
            }
        }
    }
}

/** Każdy rachunek jako punkt: zużycie w poziomie, kwota w pionie. */
@Composable
fun Punkty(opis: String, dane: List<Punkt>, formatX: (Double) -> String, formatY: (Double) -> String, wysokosc: Dp = 190.dp) {
    val pisak = rememberPisak()
    Ramka(opis, wysokosc, dane, tylkoX = false) { rozmiar ->
        val p = pisak.pole(rozmiar, dane.map { it.y }, formatY)
        val maksX = (dane.maxOfOrNull { it.x } ?: 0.0).takeIf { it > 0 } ?: 1.0
        fun miejsce(d: Punkt) = Offset(p.x(d.x / maksX * 0.97), p.y(d.y))
        Obraz(dane.map { Znak(miejsce(it), it.opis) }) { dotkniety ->
            with(pisak) {
                os(p, formatY)
                val osX = podzialka(0.0, maksX)
                podpisy(p, osX.map(formatX), osX.map { p.x(it / maksX * 0.97) })
                for (d in dane.sortedBy { it.wyrozniony }) drawCircle(if (d.wyrozniony) k.akcent else k.przygaszony.copy(alpha = 0.45f), 4.5.dp.toPx(), miejsce(d))
                dotkniety?.let { drawCircle(k.tekst, 7.dp.toPx(), miejsce(dane[it]), style = Stroke(2.dp.toPx())) }
            }
        }
    }
}

/** Przyczyny zmiany w pełnych złotych i ich suma. Znak przy liczbie mówi, czy to wzrost, więc kolor tylko pomaga. */
@Composable
fun Kaskada(opis: String, skladniki: List<Pair<String, Long>>, nazwaSumy: String, format: (Long) -> String, opisy: List<String>, wysokosc: Dp = 200.dp) {
    val pisak = rememberPisak()
    val stopnie = kaskada(skladniki.map { it.second })
    val nazwy = skladniki.map { it.first } + nazwaSumy
    Ramka(opis, wysokosc, skladniki) { rozmiar ->
        val p = Pole(0f, pisak.wiersz + pisak.dp(6.dp), rozmiar.width, rozmiar.height - pisak.wiersz * 2 - pisak.dp(14.dp), stopnie.flatMap { listOf(it.first.toDouble(), it.second.toDouble()) })
        val kol = p.kolumny(stopnie.size)
        val srodki = kol.map { (it.start + it.endInclusive) / 2 }
        fun gora(i: Int) = p.y(maxOf(stopnie[i].first, stopnie[i].second).toDouble())
        Obraz(stopnie.indices.map { Znak(Offset(srodki[it], gora(it)), opisy[it]) }) {
            with(pisak) {
                drawLine(k.przygaszony, Offset(0f, p.y(0.0)), Offset(size.width, p.y(0.0)), 1.dp.toPx())
                stopnie.forEachIndexed { i, (od, doPoziomu) ->
                    val suma = i == stopnie.lastIndex
                    val kolor = if (suma) k.akcent else if (doPoziomu >= od) k.kategoria(2) else k.kategoria(3)
                    slupek(kol[i], p.y(doPoziomu.toDouble()), p.y(od.toDouble()), kolor)
                    if (!suma) drawLine(k.przygaszony, Offset(kol[i].endInclusive, p.y(doPoziomu.toDouble())), Offset(kol[i + 1].start, p.y(doPoziomu.toDouble())), 1.dp.toPx())
                    napis(format(doPoziomu - od), srodki[i], gora(i) - wiersz - dp(2.dp), gruby = true)
                    napis(nazwy[i], srodki[i], size.height - wiersz - dp(2.dp), gruby = suma)
                }
            }
        }
    }
}

@Composable
fun Legenda(pozycje: List<Pair<Color, String>>) = FlowRow(Modifier, Arrangement.spacedBy(16.dp), Arrangement.spacedBy(6.dp)) {
    for ((kolor, nazwa) in pozycje) {
        Row(Modifier, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).background(kolor))
            Text(nazwa, color = LocalKolory.current.przygaszony, style = Pismo.maly)
        }
    }
}
