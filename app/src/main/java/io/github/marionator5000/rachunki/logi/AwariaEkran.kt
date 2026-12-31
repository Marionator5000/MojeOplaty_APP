package io.github.marionator5000.rachunki.logi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.marionator5000.rachunki.R
import io.github.marionator5000.rachunki.wyglad.LocalKolory
import io.github.marionator5000.rachunki.wyglad.Pismo
import io.github.marionator5000.rachunki.wyglad.PrzyciskGlowny
import io.github.marionator5000.rachunki.wyglad.PrzyciskZwykly
import io.github.marionator5000.rachunki.wyglad.Przyciski
import io.github.marionator5000.rachunki.wyglad.Tekst

/** Pierwszy ekran po awarii. Nie uruchamia niczego poza logami, żeby dało się do nich dojść nawet przy awarii na starcie. */
@Composable
fun AwariaEkran(magazyn: MagazynLogow, dalej: () -> Unit) {
    var logi by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(LocalKolory.current.tlo).safeDrawingPadding()) {
        if (logi) {
            LogiEkran(magazyn, wroc = { logi = false })
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.awaria_tytul), Modifier.semantics { heading() }, LocalKolory.current.tekst, style = Pismo.tytul)
                Tekst(stringResource(R.string.awaria_opis), Modifier.widthIn(max = 640.dp))
                Przyciski {
                    PrzyciskGlowny(stringResource(R.string.awaria_pokaz_logi)) { logi = true }
                    PrzyciskZwykly(stringResource(R.string.awaria_dalej), akcja = dalej)
                }
            }
        }
    }
}
