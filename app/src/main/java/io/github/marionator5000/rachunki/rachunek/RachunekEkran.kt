package io.github.marionator5000.rachunki.rachunek

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.marionator5000.rachunki.R
import io.github.marionator5000.rachunki.dane.Oplata
import io.github.marionator5000.rachunki.dane.Pozycja
import io.github.marionator5000.rachunki.dane.Rachunek
import io.github.marionator5000.rachunki.dane.SposobLiczenia
import io.github.marionator5000.rachunki.dane.Zrodlo
import io.github.marionator5000.rachunki.obliczenia.RodzajOplaty
import io.github.marionator5000.rachunki.obliczenia.Szczegoly
import io.github.marionator5000.rachunki.obliczenia.brutto
import io.github.marionator5000.rachunki.pusty.PustyEkran
import io.github.marionator5000.rachunki.wyglad.LiczbaWPanelu
import io.github.marionator5000.rachunki.wyglad.LocalKolory
import io.github.marionator5000.rachunki.wyglad.Panel
import io.github.marionator5000.rachunki.wyglad.Pismo
import io.github.marionator5000.rachunki.wyglad.PrzyciskZwykly
import io.github.marionator5000.rachunki.wyglad.Przyciski
import io.github.marionator5000.rachunki.wyglad.Tekst
import io.github.marionator5000.rachunki.wyglad.cena
import io.github.marionator5000.rachunki.wyglad.dzien
import io.github.marionator5000.rachunki.wyglad.ilosc
import io.github.marionator5000.rachunki.wyglad.zeZnakiem
import io.github.marionator5000.rachunki.wyglad.zlote
import kotlin.math.absoluteValue

/** Do tylu groszy różnica między pozycjami a kwotą to zwykłe zaokrąglenie (punkt 7.3 projektu). */
private const val ZAOKRAGLENIE = 10

@Composable
fun nazwaMiesiaca(miesiac: String): String = "${stringArrayResource(R.array.miesiace)[miesiac.drop(5).toInt() - 1]} ${miesiac.take(4)}"

@Composable
fun RachunekEkran(vm: RachunekViewModel, wroc: () -> Unit, otworz: (Rachunek) -> Unit) {
    val stan by vm.stan.collectAsStateWithLifecycle()
    when (val s = stan) {
        StanRachunku.Ladowanie -> Tekst(stringResource(R.string.ladowanie), Modifier.padding(24.dp), przygaszony = true)
        StanRachunku.NieMa -> PustyEkran(R.string.rachunek_nie_ma, R.string.rachunek_nie_ma_opis) { PrzyciskZwykly(stringResource(R.string.wroc), akcja = wroc) }
        is StanRachunku.Wybor -> Wybor(s.oplata, s.rachunki, wroc, otworz)
        is StanRachunku.Jest -> Jest(s.szczegoly, wroc, otworz)
    }
}

@Composable
private fun Wybor(oplata: Oplata, rachunki: List<Rachunek>, wroc: () -> Unit, otworz: (Rachunek) -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), Arrangement.spacedBy(12.dp),
) {
    Tytul("${oplata.nazwa}, ${nazwaMiesiaca(rachunki[0].miesiac)}")
    Tekst(stringResource(R.string.rachunek_wybierz), przygaszony = true)
    for (r in rachunki) PrzyciskZwykly(listOfNotNull(zlote(r.kwota), r.termin?.let { stringResource(R.string.rachunek_termin, dzien(it)) }).joinToString(", ")) { otworz(r) }
    PrzyciskZwykly(stringResource(R.string.wroc), akcja = wroc)
}

@Composable
private fun Tytul(tekst: String) = Text(tekst, Modifier.semantics { heading() }, LocalKolory.current.tekst, style = Pismo.tytul)

@Composable
private fun Jest(s: Szczegoly, wroc: () -> Unit, otworz: (Rachunek) -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp),
) {
    Tytul("${s.oplata.nazwa}, ${nazwaMiesiaca(s.rachunek.miesiac)}")
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val szeroko = maxWidth >= 900.dp
        val odstep = Arrangement.spacedBy(12.dp)
        Column(verticalArrangement = odstep) {
            val liczby = liczby(s)
            for (rzad in if (szeroko) listOf(liczby) else liczby.chunked(2)) {
                Row(horizontalArrangement = odstep) { for ((tytul, wartosc, opis) in rzad) LiczbaWPanelu(tytul, wartosc, Modifier.weight(1f), opis) }
            }
            // Czynsz albo abonament nigdy nie ma pozycji, więc nie ma czego tłumaczyć.
            val zPozycjami = s.rodzaj != RodzajOplaty.ZWYKLA
            if (szeroko && zPozycjami) {
                Row(horizontalArrangement = odstep) {
                    Pozycje(s, Modifier.weight(1f))
                    Column(Modifier.weight(1f), odstep) { Obok(s, wroc, otworz) }
                }
            } else {
                if (zPozycjami) Pozycje(s, Modifier)
                Obok(s, wroc, otworz)
            }
        }
    }
}

@Composable
private fun liczby(s: Szczegoly): List<Triple<String, String, String?>> = buildList {
    val r = s.rachunek
    add(Triple(
        stringResource(R.string.rachunek_kwota), zlote(r.kwota),
        if (r.zaplacony) r.dataZaplaty?.let { stringResource(R.string.rachunek_zaplacony_dnia, dzien(it)) } ?: stringResource(R.string.rachunek_zaplacony)
        else r.termin?.let { stringResource(R.string.rachunek_termin, dzien(it)) } ?: stringResource(R.string.rachunek_niezaplacony),
    ))
    if (s.zuzycie != null) {
        val jednostka = s.oplata.jednostka.orEmpty()
        val okres = s.okres?.takeIf { it.okresOd != null && it.okresDo != null }?.let { "${dzien(it.okresOd!!)} – ${dzien(it.okresDo!!)}" }
        val podzial = s.odczyt?.let { stringResource(R.string.rachunek_woda_podzial, ilosc(it.ciepla), ilosc(it.zimna)) }
        add(Triple(stringResource(R.string.zuzycie), "${ilosc(s.zuzycie)} $jednostka".trim(), podzial ?: okres ?: stringResource(R.string.rachunek_bez_okresu)))
    }
    add(Triple(
        stringResource(R.string.rachunek_wobec), s.sprzedRoku?.let { zeZnakiem(zlote(r.kwota - it.kwota)) } ?: "—",
        s.sprzedRoku?.let { stringResource(R.string.rachunek_wtedy, zlote(it.kwota)) } ?: stringResource(R.string.rachunek_brak_sprzed_roku),
    ))
}

@Composable
private fun Pozycje(s: Szczegoly, modifier: Modifier) = Panel(stringResource(R.string.rachunek_pozycje), modifier) {
    if (s.pozycje.isEmpty()) {
        Tekst(stringResource(R.string.rachunek_bez_pozycji), przygaszony = true)
        return@Panel
    }
    val zVat = s.vat.isNotEmpty()
    Column {
        Wiersz(
            stringResource(R.string.pozycja), stringResource(R.string.pozycja_ilosc), stringResource(if (zVat) R.string.pozycja_cena_netto else R.string.pozycja_cena),
            stringResource(if (zVat) R.string.pozycja_wartosc_netto else R.string.pozycja_wartosc), naglowek = true,
        )
        for ((sposob, tytul) in listOf(
            SposobLiczenia.ZA_JEDNOSTKE to R.string.pozycje_za_zuzycie, SposobLiczenia.ZA_MIESIAC to R.string.pozycje_stale, SposobLiczenia.JEDNORAZOWO to R.string.pozycje_jednorazowe,
        )) {
            val grupa = s.pozycje.filter { it.sposob == sposob }
            if (grupa.isNotEmpty()) Grupa(stringResource(tytul), grupa, s)
        }
        HorizontalDivider(color = LocalKolory.current.przygaszony)
        if (zVat) {
            Suma(stringResource(R.string.pozycje_netto), zlote(s.netto))
            for ((stawka, kwota) in s.vat) Suma(stringResource(R.string.pozycje_vat, stawka), zlote(kwota))
        }
        val korekty = s.rozliczenie?.korekty ?: 0
        if (korekty.absoluteValue > ZAOKRAGLENIE) Suma(stringResource(R.string.korekty), zeZnakiem(zlote(korekty)))
        Suma(stringResource(R.string.rachunek_kwota), zlote(s.rachunek.kwota), gruby = true)
    }
    Tekst(stringResource(if (s.pozycje.all { it.zrodlo == Zrodlo.Z_FAKTURY }) R.string.zrodlo_faktura else R.string.zrodlo_stawki), przygaszony = true)
}

@Composable
private fun Grupa(tytul: String, pozycje: List<Pozycja>, s: Szczegoly) {
    val k = LocalKolory.current
    val koniec = s.pozycje.mapNotNull { it.doDnia }.maxOrNull()
    Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp), Arrangement.spacedBy(8.dp)) {
        Text(tytul, Modifier.weight(1f), k.tekst, style = Pismo.przycisk)
        val suma = zlote(brutto(pozycje))
        Text(if (pozycje.any { it.vat != null }) stringResource(R.string.pozycje_brutto, suma) else suma, color = k.przygaszony, style = Pismo.maly)
    }
    for (p in pozycje) {
        HorizontalDivider(color = k.linia)
        // Część okresu dopisujemy tylko tam, gdzie cena obowiązywała krócej niż do końca rachunku.
        val doKiedy = p.doDnia?.takeIf { it != koniec }?.let { "\n" + stringResource(R.string.pozycja_do, dzien(it)) }.orEmpty()
        val jednostka = when (p.sposob) {
            SposobLiczenia.ZA_JEDNOSTKE -> s.oplata.jednostka.orEmpty()
            SposobLiczenia.ZA_MIESIAC -> stringResource(R.string.miesiecy_skrot)
            SposobLiczenia.JEDNORAZOWO -> ""
        }
        Wiersz(p.nazwa + doKiedy, p.ilosc?.let { "${ilosc(it)} $jednostka".trim() }.orEmpty(), p.cena?.let { cena(it) }.orEmpty(), zlote(p.wartosc))
    }
}

@Composable
private fun Wiersz(nazwa: String, ile: String, cena: String, wartosc: String, naglowek: Boolean = false) {
    val k = LocalKolory.current
    val kolor = if (naglowek) k.przygaszony else k.tekst
    val styl = if (naglowek) Pismo.maly else Pismo.komorka
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(8.dp)) {
        Text(nazwa, Modifier.weight(1.5f), kolor, style = Pismo.maly)
        for (t in listOf(ile, cena, wartosc)) Text(t, Modifier.weight(1f), kolor, style = styl, textAlign = TextAlign.End)
    }
}

@Composable
private fun Suma(nazwa: String, wartosc: String, gruby: Boolean = false) = Row(
    Modifier.fillMaxWidth().padding(vertical = 6.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(8.dp),
) {
    val k = LocalKolory.current
    Text(nazwa, Modifier.weight(1f), k.tekst, style = if (gruby) Pismo.przycisk else Pismo.maly)
    Text(wartosc, color = k.tekst, style = Pismo.komorka, fontWeight = if (gruby) FontWeight.SemiBold else null)
}

@Composable
private fun Obok(s: Szczegoly, wroc: () -> Unit, otworz: (Rachunek) -> Unit) {
    if (s.rodzaj != RodzajOplaty.ZWYKLA) Panel(stringResource(R.string.skad_zmiana), opis = stringResource(R.string.skad_zmiana_rachunek)) {
        when {
            s.przyczyny != null -> KaskadaPrzyczyn(s.przyczyny, s.oplata.jednostka)
            s.sprzedRoku == null -> Tekst(stringResource(R.string.rachunek_brak_sprzed_roku), przygaszony = true)
            else -> Tekst(stringResource(R.string.skad_zmiana_nie_wiadomo), przygaszony = true)
        }
    }
    s.rachunek.uwaga?.let { Panel(stringResource(R.string.uwaga)) { Tekst(it) } }
    Przyciski {
        s.poprzedni?.let { p -> PrzyciskZwykly("‹ ${nazwaMiesiaca(p.miesiac)}") { otworz(p) } }
        s.nastepny?.let { n -> PrzyciskZwykly("${nazwaMiesiaca(n.miesiac)} ›") { otworz(n) } }
        PrzyciskZwykly(stringResource(R.string.wroc), akcja = wroc)
    }
}
