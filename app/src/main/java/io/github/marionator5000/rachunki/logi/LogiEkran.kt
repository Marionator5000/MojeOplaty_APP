package io.github.marionator5000.rachunki.logi

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.marionator5000.rachunki.R
import io.github.marionator5000.rachunki.wyglad.Komunikat
import io.github.marionator5000.rachunki.wyglad.LocalKolory
import io.github.marionator5000.rachunki.wyglad.Pismo
import io.github.marionator5000.rachunki.wyglad.PrzyciskGlowny
import io.github.marionator5000.rachunki.wyglad.PrzyciskZwykly
import io.github.marionator5000.rachunki.wyglad.Przyciski
import io.github.marionator5000.rachunki.wyglad.Tekst
import io.github.marionator5000.rachunki.wyglad.Wybor
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun LogiEkran(magazyn: MagazynLogow, wroc: () -> Unit, vm: LogiViewModel = viewModel { LogiViewModel(magazyn, createSavedStateHandle()) }) {
    val stan by vm.stan.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val zakres = rememberCoroutineScope()
    var skopiowano by remember { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "gora") {
            Column(Modifier.padding(top = 20.dp), Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.logi_tytul), Modifier.semantics { heading() }, LocalKolory.current.tekst, style = Pismo.tytul)
                Tekst(stringResource(R.string.logi_opis), przygaszony = true)
                Przyciski {
                    PrzyciskGlowny(stringResource(R.string.logi_kopiuj)) {
                        zakres.launch { vm.doSchowka()?.let { skopiuj(context, it); skopiowano = true } }
                    }
                    PrzyciskZwykly(stringResource(R.string.logi_udostepnij)) {
                        zakres.launch { vm.doPliku()?.let { udostepnij(context, it) } }
                    }
                    PrzyciskZwykly(stringResource(R.string.logi_wyczysc)) { skopiowano = false; vm.wyczysc() }
                    PrzyciskZwykly(stringResource(R.string.wroc), akcja = wroc)
                }
                Wybor(
                    listOf(
                        Filtr.WSZYSTKO to stringResource(R.string.logi_filtr_wszystko),
                        Filtr.OSTRZEZENIA to stringResource(R.string.logi_filtr_ostrzezenia),
                        Filtr.BLEDY to stringResource(R.string.logi_filtr_bledy),
                    ),
                    stan.filtr, zmien = vm::ustawFiltr,
                )
                if (skopiowano) Komunikat(stringResource(R.string.logi_skopiowano), stringResource(R.string.logi_skopiowano_opis))
                if (stan.moznaCofnac) {
                    Komunikat(stringResource(R.string.logi_wyczyszczono), null)
                    PrzyciskZwykly(stringResource(R.string.cofnij), akcja = vm::cofnij)
                }
                when {
                    stan.blad -> Komunikat(stringResource(R.string.logi_blad), stringResource(R.string.logi_blad_opis), ostrzezenie = true)
                    stan.ladowanie -> Tekst(stringResource(R.string.ladowanie), przygaszony = true)
                    stan.wpisy.isEmpty() && !stan.moznaCofnac -> Tekst(
                        stringResource(if (stan.filtr == Filtr.WSZYSTKO) R.string.logi_pusto else R.string.logi_pusto_filtr), przygaszony = true,
                    )
                }
            }
        }
        items(stan.wpisy) { WierszLogu(it) }
    }
}

@Composable
private fun WierszLogu(wpis: Wpis) {
    val k = LocalKolory.current
    Column(Modifier.fillMaxWidth().background(k.tlo)) {
        SelectionContainer {
            Text(wpis.tekst, color = if (wpis.poziom == Poziom.INFO) k.tekst else k.ostrzezenie, style = Pismo.log)
        }
        HorizontalDivider(Modifier.padding(top = 10.dp), color = k.linia)
    }
}

private fun skopiuj(context: Context, tekst: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(context.getString(R.string.logi_tytul), tekst))
}

private fun udostepnij(context: Context, plik: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.pliki", plik)
    val wyslij = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    wyslij.clipData = ClipData.newRawUri(null, uri)
    context.startActivity(Intent.createChooser(wyslij, null))
}
