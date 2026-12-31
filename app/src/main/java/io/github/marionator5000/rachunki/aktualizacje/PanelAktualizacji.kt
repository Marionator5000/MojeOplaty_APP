package io.github.marionator5000.rachunki.aktualizacje

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.marionator5000.rachunki.BuildConfig
import io.github.marionator5000.rachunki.R
import io.github.marionator5000.rachunki.wyglad.Komunikat
import io.github.marionator5000.rachunki.wyglad.LocalKolory
import io.github.marionator5000.rachunki.wyglad.Panel
import io.github.marionator5000.rachunki.wyglad.PrzyciskGlowny
import io.github.marionator5000.rachunki.wyglad.PrzyciskZwykly
import io.github.marionator5000.rachunki.wyglad.Przyciski
import io.github.marionator5000.rachunki.wyglad.Tekst

@Composable
fun PanelAktualizacji(stan: StanAktualizacji, sprawdz: () -> Unit, zainstaluj: () -> Unit) {
    val context = LocalContext.current
    Panel(stringResource(R.string.aktualizacja_tytul), opis = stringResource(R.string.o_aplikacji_wersja, BuildConfig.VERSION_NAME)) {
        when (stan) {
            StanAktualizacji.Wylaczona -> Tekst(stringResource(R.string.aktualizacja_wylaczona), przygaszony = true)
            StanAktualizacji.Nieznany -> PrzyciskSprawdz(sprawdz)
            StanAktualizacji.Sprawdzanie -> {
                Tekst(stringResource(R.string.aktualizacja_sprawdzanie))
                PrzyciskSprawdz(sprawdz, wlaczony = false)
            }
            StanAktualizacji.Aktualna -> {
                Komunikat(stringResource(R.string.aktualizacja_aktualna), null)
                PrzyciskSprawdz(sprawdz)
            }
            is StanAktualizacji.Dostepna -> {
                Komunikat(stringResource(R.string.aktualizacja_dostepna, stan.wydanie.versionName), stan.wydanie.zmiany)
                Przyciski { PrzyciskGlowny(stringResource(R.string.aktualizacja_pobierz), akcja = zainstaluj) }
            }
            is StanAktualizacji.BrakZgody -> {
                Komunikat(stringResource(R.string.aktualizacja_brak_zgody), stringResource(R.string.aktualizacja_brak_zgody_opis))
                Przyciski {
                    PrzyciskGlowny(stringResource(R.string.aktualizacja_otworz_ustawienie)) { otworzUstawienie(context) }
                    PrzyciskZwykly(stringResource(R.string.aktualizacja_pobierz), akcja = zainstaluj)
                }
            }
            is StanAktualizacji.Pobieranie -> {
                Tekst(stringResource(R.string.aktualizacja_pobieranie, stan.wydanie.versionName, stan.procent))
                LinearProgressIndicator({ stan.procent / 100f }, Modifier.fillMaxWidth(), LocalKolory.current.akcent, LocalKolory.current.linia)
            }
            is StanAktualizacji.Instalowanie -> {
                Komunikat(stringResource(R.string.aktualizacja_instalowanie), stringResource(R.string.aktualizacja_instalowanie_opis))
                Przyciski { PrzyciskZwykly(stringResource(R.string.aktualizacja_ponow), akcja = zainstaluj) }
            }
            is StanAktualizacji.Blad -> {
                Komunikat(stringResource(tytul(stan.powod)), stringResource(rada(stan.powod)), ostrzezenie = true)
                Przyciski {
                    if (stan.wydanie != null) PrzyciskGlowny(stringResource(R.string.aktualizacja_ponow), akcja = zainstaluj)
                    PrzyciskZwykly(stringResource(R.string.aktualizacja_sprawdz), akcja = sprawdz)
                }
            }
        }
    }
}

/** Informacja o nowej wersji na każdym ekranie, bo do Ustawień rzadko się zagląda. */
@Composable
fun PasekAktualizacji(stan: StanAktualizacji, pokaz: () -> Unit) {
    if (stan !is StanAktualizacji.Dostepna) return
    val k = LocalKolory.current
    Row(
        Modifier.fillMaxWidth().background(k.panel).padding(horizontal = 20.dp, vertical = 8.dp),
        Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
    ) {
        Tekst(
            stringResource(R.string.aktualizacja_dostepna, stan.wydanie.versionName),
            Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
        )
        PrzyciskZwykly(stringResource(R.string.pokaz), akcja = pokaz)
    }
    HorizontalDivider(color = k.linia)
}

@Composable
private fun PrzyciskSprawdz(sprawdz: () -> Unit, wlaczony: Boolean = true) =
    Przyciski { PrzyciskZwykly(stringResource(R.string.aktualizacja_sprawdz), wlaczony = wlaczony, akcja = sprawdz) }

private fun tytul(p: PowodBledu) = when (p) {
    PowodBledu.BRAK_SIECI -> R.string.blad_sieci
    PowodBledu.ZLA_ODPOWIEDZ -> R.string.blad_odpowiedzi
    PowodBledu.POBIERANIE -> R.string.blad_pobierania
    PowodBledu.WERYFIKACJA -> R.string.blad_weryfikacji
    PowodBledu.INSTALACJA -> R.string.blad_instalacji
}

private fun rada(p: PowodBledu) = when (p) {
    PowodBledu.BRAK_SIECI -> R.string.blad_sieci_rada
    PowodBledu.ZLA_ODPOWIEDZ -> R.string.blad_odpowiedzi_rada
    PowodBledu.POBIERANIE -> R.string.blad_pobierania_rada
    PowodBledu.WERYFIKACJA -> R.string.blad_weryfikacji_rada
    PowodBledu.INSTALACJA -> R.string.blad_instalacji_rada
}

private fun otworzUstawienie(context: Context) {
    context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri()))
}
