package io.github.marionator5000.rachunki.kopia

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.marionator5000.rachunki.R
import io.github.marionator5000.rachunki.wyglad.Komunikat
import io.github.marionator5000.rachunki.wyglad.LocalKolory
import io.github.marionator5000.rachunki.wyglad.Panel
import io.github.marionator5000.rachunki.wyglad.PrzyciskGlowny
import io.github.marionator5000.rachunki.wyglad.PrzyciskZwykly
import io.github.marionator5000.rachunki.wyglad.Przyciski
import io.github.marionator5000.rachunki.wyglad.Tekst
import io.github.marionator5000.rachunki.wyglad.dataIGodzina
import java.time.Instant
import java.time.ZoneOffset

@Composable
fun PanelKopii(vm: KopiaViewModel, saDane: Boolean, odtworz: (id: String) -> Unit) {
    val stan by vm.stan.collectAsStateWithLifecycle()
    val okno = rememberLauncherForActivityResult(StartIntentSenderForResult()) { vm.poOknie(it.data) }
    LaunchedEffect(stan.okno) {
        stan.okno?.let {
            vm.oknoPokazane()
            okno.launch(IntentSenderRequest.Builder(it.intentSender).build())
        }
    }
    PanelKopii(stan, saDane, vm::polacz, vm::zrobKopie, vm::pokazListe, odtworz)
}

@Composable
internal fun PanelKopii(
    stan: StanPaneluKopii, saDane: Boolean, polacz: () -> Unit, zrobKopie: () -> Unit, pokazListe: () -> Unit, odtworz: (String) -> Unit,
) = Panel(stringResource(R.string.kopia_tytul)) {
    val zapis = stan.zapis
    when {
        zapis == null -> Tekst(stringResource(R.string.ladowanie), przygaszony = true)
        !zapis.polaczono -> {
            Tekst(stringResource(R.string.kopia_opis))
            when (stan.polaczenie) {
                WynikPolaczenia.REZYGNACJA -> Komunikat(stringResource(R.string.kopia_rezygnacja), stringResource(R.string.kopia_rezygnacja_opis))
                WynikPolaczenia.NIEDOSTEPNE -> Komunikat(stringResource(R.string.kopia_niedostepna), stringResource(R.string.kopia_niedostepna_rada), ostrzezenie = true)
                null -> Unit
            }
            Przyciski { PrzyciskGlowny(stringResource(R.string.kopia_polacz), akcja = polacz) }
        }
        else -> Polaczono(stan, zapis, saDane, polacz, zrobKopie, pokazListe, odtworz)
    }
}

@Composable
private fun ColumnScope.Polaczono(
    stan: StanPaneluKopii, zapis: ZapisKopii, saDane: Boolean, polacz: () -> Unit, zrobKopie: () -> Unit, pokazListe: () -> Unit, odtworz: (String) -> Unit,
) {
    Tekst(stan.konto?.let { stringResource(R.string.kopia_konto, it) } ?: stringResource(R.string.kopia_polaczono))
    Tekst(
        zapis.ostatniaKopia?.let { stringResource(R.string.kopia_ostatnia, chwila(Instant.ofEpochMilli(it))) } ?: stringResource(R.string.kopia_brak_ostatniej),
        przygaszony = true,
    )
    when {
        stan.trwa -> Tekst(stringResource(R.string.kopia_trwa))
        zapis.blad != null -> Komunikat(stringResource(tytulBledu(zapis.blad)), stringResource(radaBledu(zapis.blad)), ostrzezenie = true)
        zapis.zalegla(System.currentTimeMillis()) -> Komunikat(stringResource(R.string.kopia_zalegla), stringResource(R.string.kopia_zalegla_rada), ostrzezenie = true)
        stan.wlasnieZapisana -> Komunikat(stringResource(R.string.kopia_zrobiona), null)
    }
    if (stan.polaczenie == WynikPolaczenia.NIEDOSTEPNE) {
        Komunikat(stringResource(R.string.kopia_niedostepna), stringResource(R.string.kopia_niedostepna_rada), ostrzezenie = true)
    }
    val ponownie = potrzebaZgody(zapis.blad) || (stan.lista as? ListaKopii.Blad)?.let { potrzebaZgody(it.powod) } == true
    Przyciski {
        if (ponownie) PrzyciskGlowny(stringResource(R.string.kopia_polacz_ponownie), akcja = polacz)
        PrzyciskZwykly(stringResource(R.string.kopia_zrob), wlaczony = saDane && !stan.trwa, akcja = zrobKopie)
        PrzyciskZwykly(stringResource(R.string.kopia_pokaz), akcja = pokazListe)
    }
    when (val lista = stan.lista) {
        ListaKopii.Schowana -> Unit
        ListaKopii.Ladowanie -> Tekst(stringResource(R.string.kopia_lista_ladowanie), przygaszony = true)
        is ListaKopii.Blad -> Komunikat(stringResource(tytulBledu(lista.powod)), stringResource(R.string.kopia_lista_blad_rada), ostrzezenie = true)
        is ListaKopii.Sa ->
            if (lista.kopie.isEmpty()) {
                Komunikat(stringResource(R.string.kopia_lista_pusta), stringResource(R.string.kopia_lista_pusta_rada))
            } else {
                Column { lista.kopie.forEach { WierszKopii(it, odtworz) } }
            }
    }
}

@Composable
private fun WierszKopii(kopia: KopiaNaDysku, odtworz: (String) -> Unit) {
    val kiedy = chwila(kopia.utworzono)
    val opisPrzycisku = stringResource(R.string.kopia_odtworz_opis, kiedy)
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Tekst(kiedy)
            if (kopia.rachunkow != null) Tekst(pluralStringResource(R.plurals.rachunkow, kopia.rachunkow, kopia.rachunkow), przygaszony = true)
        }
        PrzyciskZwykly(stringResource(R.string.kopia_odtworz), Modifier.semantics { contentDescription = opisPrzycisku }) { odtworz(kopia.id) }
    }
    HorizontalDivider(color = LocalKolory.current.linia)
}

private fun chwila(kiedy: Instant) = dataIGodzina(kiedy.atOffset(ZoneOffset.UTC))

private fun potrzebaZgody(blad: String?) = blad == BLAD_BRAK_ZGODY || blad == PowodBleduDysku.BRAK_DOSTEPU.name

private fun tytulBledu(blad: String) = when {
    potrzebaZgody(blad) -> R.string.kopia_blad_zgody
    blad == PowodBleduDysku.BRAK_SIECI.name -> R.string.blad_sieci
    blad == PowodBleduDysku.BRAK_MIEJSCA.name -> R.string.kopia_blad_miejsca
    else -> R.string.kopia_blad
}

private fun radaBledu(blad: String) = when {
    potrzebaZgody(blad) -> R.string.kopia_blad_zgody_rada
    blad == PowodBleduDysku.BRAK_SIECI.name -> R.string.kopia_blad_sieci_rada
    blad == PowodBleduDysku.BRAK_MIEJSCA.name -> R.string.kopia_blad_miejsca_rada
    else -> R.string.kopia_blad_rada
}
