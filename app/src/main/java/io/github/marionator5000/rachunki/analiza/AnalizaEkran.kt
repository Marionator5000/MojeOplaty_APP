package io.github.marionator5000.rachunki.analiza

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.marionator5000.rachunki.R
import io.github.marionator5000.rachunki.obliczenia.AnalizaZuzycia
import io.github.marionator5000.rachunki.obliczenia.CenaZRachunku
import io.github.marionator5000.rachunki.obliczenia.GrupaWyboru
import io.github.marionator5000.rachunki.obliczenia.RodzajOplaty
import io.github.marionator5000.rachunki.obliczenia.Zakres
import io.github.marionator5000.rachunki.pusty.PustyEkran
import io.github.marionator5000.rachunki.rachunek.KaskadaPrzyczyn
import io.github.marionator5000.rachunki.rachunek.nazwaMiesiaca
import io.github.marionator5000.rachunki.rok.WyborRoku
import io.github.marionator5000.rachunki.rok.naOsi
import io.github.marionator5000.rachunki.rok.naZlote
import io.github.marionator5000.rachunki.wyglad.LiczbaWPanelu
import io.github.marionator5000.rachunki.wyglad.LocalKolory
import io.github.marionator5000.rachunki.wyglad.Opcja
import io.github.marionator5000.rachunki.wyglad.Panel
import io.github.marionator5000.rachunki.wyglad.PrzyciskGlowny
import io.github.marionator5000.rachunki.wyglad.Tekst
import io.github.marionator5000.rachunki.wyglad.cena
import io.github.marionator5000.rachunki.wyglad.ilosc
import io.github.marionator5000.rachunki.wyglad.kategoria
import io.github.marionator5000.rachunki.wyglad.pelneZlote
import io.github.marionator5000.rachunki.wyglad.zeZnakiem
import io.github.marionator5000.rachunki.wyglad.zlote
import io.github.marionator5000.rachunki.wykresy.Kolumna
import io.github.marionator5000.rachunki.wykresy.Legenda
import io.github.marionator5000.rachunki.wykresy.Punkt
import io.github.marionator5000.rachunki.wykresy.Punkty
import io.github.marionator5000.rachunki.wykresy.Schodki
import io.github.marionator5000.rachunki.wykresy.Slupek
import io.github.marionator5000.rachunki.wykresy.Slupki
import io.github.marionator5000.rachunki.wykresy.SlupkiZlozone
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private const val NAJWIECEJ_ZMIAN = 8
private val odstep = Arrangement.spacedBy(12.dp)

@Composable
fun AnalizaEkran(vm: AnalizaViewModel, doUstawien: () -> Unit) {
    val stan by vm.stan.collectAsStateWithLifecycle()
    when (val s = stan) {
        StanAnalizy.Ladowanie -> Tekst(stringResource(R.string.ladowanie), Modifier.padding(24.dp), przygaszony = true)
        StanAnalizy.Pusto -> PustyEkran(R.string.pusto_dane_tytul, R.string.pusto_dane) {
            PrzyciskGlowny(stringResource(R.string.pusto_dane_dalej), akcja = doUstawien)
        }
        StanAnalizy.Blad -> PustyEkran(R.string.dane_blad, R.string.dane_blad_rada)
        is StanAnalizy.Jest -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), odstep) {
            WyborOplaty(s, vm::wybierz)
            WyborRoku(s.rok, s.lata, vm::zmienRok, "${s.nazwa}: ${zlote(s.koszty[s.lata.indexOf(s.rok)])}")
            when (s.rodzaj) {
                RodzajOplaty.PRAD -> Prad(s, s.zuzycie!!)
                RodzajOplaty.WODA -> Woda(s, s.zuzycie!!)
                RodzajOplaty.Z_POZYCJAMI -> ZPozycjami(s, s.zuzycie!!)
                RodzajOplaty.ZWYKLA -> Zwykla(s)
            }
        }
    }
}

/** Dwa poziomy: kategoria, a pod nią jej opłaty. Wszystkie naraz zasłaniałyby pół ekranu. */
@Composable
private fun WyborOplaty(s: StanAnalizy.Jest, wybierz: (Zakres) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    fun jestW(g: GrupaWyboru) = when (val w = s.wybor) {
        is Zakres.Kategoria -> w.id == g.kategoria.id
        is Zakres.Oplata -> g.oplaty.any { it.id == w.id }
        Zakres.Wszystko -> false
    }
    FlowRow(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
        for (g in s.grupy) Opcja(g.kategoria.nazwa, jestW(g)) { if (!jestW(g)) wybierz(if (g.zRazem) Zakres.Kategoria(g.kategoria.id) else Zakres.Oplata(g.oplaty[0].id)) }
    }
    val grupa = s.grupy.first(::jestW)
    FlowRow(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
        if (grupa.zRazem) Zakres.Kategoria(grupa.kategoria.id).let { z -> Opcja(stringResource(R.string.zmiana_razem), z == s.wybor) { wybierz(z) } }
        for (o in grupa.oplaty) Zakres.Oplata(o.id).let { z -> Opcja(o.nazwa, z == s.wybor) { wybierz(z) } }
    }
}

/** Panele po trzy, dwa albo jeden w rzędzie, zależnie od miejsca. */
@Composable
private fun Siatka(wRzedzie: Int = 3, panele: List<@Composable (Modifier) -> Unit>) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val ile = if (maxWidth >= 1000.dp) wRzedzie else if (maxWidth >= 640.dp) minOf(wRzedzie, 2) else 1
    Column(verticalArrangement = odstep) {
        for (rzad in panele.chunked(ile)) {
            Row(horizontalArrangement = odstep) {
                for (p in rzad) p(Modifier.weight(1f))
                repeat(ile - rzad.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Słupek na każdy rok, z wybranym rokiem w pełnym kolorze. */
@Composable
private fun LataPanel(s: StanAnalizy.Jest, tytul: String, opis: String, wartosci: List<Double?>, modifier: Modifier, naOs: (Double) -> String, dokladnie: (Int) -> String) =
    Panel(tytul, modifier, opis) {
        val zDanymi = s.lata.indices.filter { wartosci[it] != null }
        if (zDanymi.isEmpty()) return@Panel Tekst(stringResource(R.string.analiza_brak_danych), przygaszony = true)
        val dane = s.lata.mapIndexed { i, rok -> Slupek("%02d".format(rok % 100), wartosci[i] ?: 0.0, "$rok: ${if (wartosci[i] == null) "—" else dokladnie(i)}") }
        Slupki("$tytul. " + zDanymi.joinToString(", ") { dane[it].opis }, dane, setOf(s.lata.indexOf(s.rok)), naOs)
    }

@Composable
private fun Koszt(s: StanAnalizy.Jest, modifier: Modifier) =
    LataPanel(s, stringResource(R.string.analiza_koszt), stringResource(R.string.analiza_zl_rocznie), s.koszty.map { it.naZlote() }, modifier, naOsi) { zlote(s.koszty[it]) }

@Composable
private fun Zuzycie(s: StanAnalizy.Jest, a: AnalizaZuzycia, modifier: Modifier) =
    LataPanel(s, stringResource(R.string.zuzycie), stringResource(R.string.analiza_rocznie, s.jednostka), a.lata.map { it.zuzycie / 1000.0 }, modifier, { naOsi(it) }) { "${ilosc(a.lata[it].zuzycie)} ${s.jednostka}" }

@Composable
private fun Przyczyny(s: StanAnalizy.Jest, modifier: Modifier) = Panel(stringResource(R.string.skad_zmiana), modifier, stringResource(R.string.analiza_rok_do_roku, s.rok - 1, s.rok)) {
    when {
        s.przyczyny != null -> KaskadaPrzyczyn(s.przyczyny, s.jednostka)
        s.rok == s.lata.first() -> Tekst(stringResource(R.string.analiza_pierwszy_rok), przygaszony = true)
        else -> Tekst(stringResource(R.string.analiza_przyczyny_brak), przygaszony = true)
    }
}

private fun ulamekRoku(miesiac: String) = miesiac.take(4).toInt() + (miesiac.drop(5).toInt() - 1) / 12.0
private val zGroszami: (Double) -> String = { zlote((it * 100).roundToLong()).dropLast(3) }

@Composable
private fun Ceny(tytul: String, opis: String, ceny: List<CenaZRachunku>, wartosc: (CenaZRachunku) -> Double?, naOs: (Double) -> String, dokladnie: (CenaZRachunku) -> String, modifier: Modifier) =
    Panel(tytul, modifier, opis) {
        val dane = ceny.mapNotNull { c -> wartosc(c)?.let { Punkt(ulamekRoku(c.miesiac), it, "${nazwaMiesiaca(c.miesiac)}: ${dokladnie(c)}") } }
        if (dane.isEmpty()) return@Panel Tekst(stringResource(R.string.analiza_brak_danych), przygaszony = true)
        Schodki("$tytul. ${dane.first().opis}, ${dane.last().opis}", dane, naOs)
    }

@Composable
private fun Prad(s: StanAnalizy.Jest, a: AnalizaZuzycia) {
    val k = LocalKolory.current
    Siatka(panele = listOf(
        { m -> Koszt(s, m) }, { m -> Zuzycie(s, a, m) }, { m -> Przyczyny(s, m) },
        { m -> Ceny(stringResource(R.string.analiza_cena, s.jednostka), stringResource(R.string.analiza_zl_brutto), a.ceny, { c -> c.jednostki?.let { it / 100_000.0 } }, zGroszami, { "${cena(it.jednostki!!)} zł" }, m) },
        { m -> Ceny(stringResource(R.string.pozycje_stale), stringResource(R.string.analiza_zl_na_miesiac), a.ceny, { it.staleNaMiesiac?.naZlote() }, naOsi, { zlote(it.staleNaMiesiac!!) }, m) },
        { m -> PunktyPanel(s, a, m) },
    ))
    Panel(stringResource(R.string.analiza_skladniki), opis = stringResource(R.string.analiza_zl_rocznie)) {
        val nazwy = stringArrayResource(R.array.skladniki_pradu)
        val kolory = nazwy.indices.map { k.kategoria(it + 1) }
        val dane = a.lata.map { r ->
            val czesci = r.skladniki.mapIndexed { i, w -> nazwy[i] to w }.filter { it.second != 0L }.reversed().joinToString("") { (n, w) -> "\n$n: ${zlote(w)}" }
            Kolumna(r.rok.toString(), r.skladniki.map { it.naZlote() }, "${r.rok}$czesci")
        }
        SlupkiZlozone(stringResource(R.string.analiza_skladniki) + ". " + dane.joinToString("; ") { it.opis.replace("\n", ", ") }, dane, kolory, naOsi)
        Legenda(kolory.zip(nazwy))
    }
}

@Composable
private fun PunktyPanel(s: StanAnalizy.Jest, a: AnalizaZuzycia, modifier: Modifier) = Panel(stringResource(R.string.analiza_kazdy_rachunek), modifier, stringResource(R.string.analiza_zuzycie_i_kwota, s.jednostka)) {
    val dane = a.punkty.map {
        Punkt(it.zuzycie / 1000.0, it.rachunek.kwota.naZlote(), "${nazwaMiesiaca(it.rachunek.miesiac)}\n${ilosc(it.zuzycie)} ${s.jednostka}, ${zlote(it.rachunek.kwota)}", it.rachunek.miesiac.startsWith("${s.rok}-"))
    }
    Punkty(stringResource(R.string.analiza_kazdy_rachunek) + ". " + dane.filter { it.wyrozniony }.joinToString("; ") { it.opis.replace("\n", ": ") }, dane, naOsi, naOsi)
}

@Composable
private fun Woda(s: StanAnalizy.Jest, a: AnalizaZuzycia) {
    val k = LocalKolory.current
    Siatka(panele = listOf(
        { m -> Koszt(s, m) },
        { m ->
            Panel(stringResource(R.string.zuzycie), m, stringResource(R.string.analiza_rocznie, s.jednostka)) {
                val nazwy = listOf(stringResource(R.string.woda_zimna), stringResource(R.string.woda_ciepla))
                val kolory = listOf(k.kategoria(1), k.kategoria(5))
                val dane = a.lata.map { r -> Kolumna("%02d".format(r.rok % 100), listOf(r.zimna / 1000.0, r.ciepla / 1000.0), "${r.rok}: ${ilosc(r.zuzycie)} m³\n${nazwy[1]}: ${ilosc(r.ciepla)}\n${nazwy[0]}: ${ilosc(r.zimna)}") }
                SlupkiZlozone(stringResource(R.string.zuzycie) + ". " + dane.joinToString("; ") { it.opis.replace("\n", ", ") }, dane, kolory, naOsi, 164.dp)
                Legenda(kolory.zip(nazwy))
            }
        },
        { m -> Przyczyny(s, m) },
        { m ->
            LataPanel(s, stringResource(R.string.analiza_poziom_cen), stringResource(R.string.analiza_poziom_cen_opis), a.lata.map { r -> r.poziomCen?.let { it / 10.0 } }, m, { "${it.roundToInt()}%" }) {
                "${(a.lata[it].poziomCen!! / 10.0).roundToInt()}%"
            }
        },
        { m -> Miesiace(s, m) },
    ), wRzedzie = 3)
}

@Composable
private fun ZPozycjami(s: StanAnalizy.Jest, a: AnalizaZuzycia) = Siatka(panele = listOf(
    { m -> Koszt(s, m) }, { m -> Zuzycie(s, a, m) }, { m -> Przyczyny(s, m) }, { m -> Miesiace(s, m) }, { m -> PunktyPanel(s, a, m) },
))

@Composable
private fun Miesiace(s: StanAnalizy.Jest, modifier: Modifier) = Panel(stringResource(R.string.analiza_miesiace), modifier, stringResource(R.string.analiza_zl_miesiecznie)) {
    val nazwy = stringArrayResource(R.array.miesiace)
    val dane = s.lata.flatMapIndexed { i, rok ->
        s.miesiace[i].mapIndexed { j, kwota -> Slupek(if (j == 0) rok.toString() else "", (kwota ?: 0).naZlote(), "${nazwy[j]} $rok: ${kwota?.let(::zlote) ?: stringResource(R.string.brak_rachunku)}") }
    }
    val od = s.lata.indexOf(s.rok) * 12
    val rok = (od until od + 12)
    Slupki(stringResource(R.string.analiza_miesiace) + ". " + rok.filter { s.miesiace[it / 12][it % 12] != null }.joinToString(", ") { dane[it].opis }, dane, rok.toSet(), naOsi, zLiczba = false)
}

@Composable
private fun Zwykla(s: StanAnalizy.Jest) {
    val i = s.lata.indexOf(s.rok)
    Siatka(4, listOf(
        { m -> LiczbaWPanelu(stringResource(R.string.analiza_w_roku, s.rok), zlote(s.koszty[i]), m) },
        { m -> LiczbaWPanelu(stringResource(R.string.analiza_wobec, s.rok - 1), s.zmiana?.let { zeZnakiem(zlote(it)) } ?: "—", m) },
        { m -> LiczbaWPanelu(stringResource(R.string.analiza_srednio), zlote(s.srednio), m) },
        { m -> LiczbaWPanelu(stringResource(R.string.analiza_od_poczatku, s.lata.first()), "${pelneZlote(s.koszty.sum())} zł", m) },
    ))
    Siatka(2, listOf({ m -> Koszt(s, m) }, { m -> Miesiace(s, m) }))
    if (s.zmiany.isNotEmpty()) {
        Panel(stringResource(R.string.analiza_zmiany), opis = stringResource(R.string.analiza_zmiany_opis)) {
            Column {
                for (z in s.zmiany.take(NAJWIECEJ_ZMIAN)) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(12.dp)) {
                        Tekst(nazwaMiesiaca(z.miesiac), Modifier.weight(1f))
                        Tekst("${zlote(z.przed)} → ${zlote(z.po)}", Modifier.weight(1.4f))
                        Tekst(zeZnakiem(zlote(z.po - z.przed)), Modifier.weight(0.8f), przygaszony = true)
                    }
                    HorizontalDivider(color = LocalKolory.current.linia)
                }
            }
        }
    }
}
