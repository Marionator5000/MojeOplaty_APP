package io.github.marionator5000.rachunki

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.marionator5000.rachunki.logi.AwariaEkran
import io.github.marionator5000.rachunki.nawigacja.Aplikacja
import io.github.marionator5000.rachunki.wyglad.MojeOplatyMotyw
import io.github.marionator5000.rachunki.wyglad.Motyw

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val app = application as MojeOplatyApp
        setContent {
            var poAwarii by remember { mutableStateOf(app.logi.awarie.jest()) }
            if (poAwarii) {
                MojeOplatyMotyw(Motyw.SYSTEM) {
                    AwariaEkran(app.logi) {
                        app.logi.awarie.obejrzana()
                        poAwarii = false
                    }
                }
            } else {
                val kontener = app.kontener
                // Do czasu odczytania ustawień widać samo tło okna, dzięki czemu motyw nie mignie.
                val motyw by kontener.ustawienia.motyw.collectAsStateWithLifecycle(null)
                motyw?.let { MojeOplatyMotyw(it) { Aplikacja(kontener) } }
            }
        }
    }
}
