package io.github.marionator5000.rachunki.wyglad

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp

enum class Motyw { SYSTEM, DZIEN, NOC }

@Composable
fun MojeOplatyMotyw(motyw: Motyw, tresc: @Composable () -> Unit) {
    val ciemny = when (motyw) {
        Motyw.SYSTEM -> isSystemInDarkTheme()
        Motyw.DZIEN -> false
        Motyw.NOC -> true
    }
    val k = if (ciemny) Popiol else Bialy
    // Ikony na paskach systemu muszą pasować do motywu aplikacji, który może być inny niż w tablecie.
    val aktywnosc = LocalActivity.current as? ComponentActivity
    SideEffect {
        val styl = if (ciemny) {
            SystemBarStyle.dark(k.tlo.copy(alpha = 0f).toArgb())
        } else {
            SystemBarStyle.light(k.tlo.copy(alpha = 0f).toArgb(), k.tekst.toArgb())
        }
        aktywnosc?.enableEdgeToEdge(styl, styl)
    }
    CompositionLocalProvider(LocalKolory provides k) {
        MaterialTheme(
            colorScheme = schemat(k),
            typography = Typography(bodyLarge = Pismo.tekst, bodyMedium = Pismo.tekst, bodySmall = Pismo.maly, labelLarge = Pismo.przycisk),
            shapes = Shapes(RoundedCornerShape(4.dp), RoundedCornerShape(4.dp), RoundedCornerShape(4.dp), RoundedCornerShape(4.dp), RoundedCornerShape(4.dp)),
            content = tresc,
        )
    }
}

private fun schemat(k: Kolory) = (if (k.ciemne) darkColorScheme() else lightColorScheme()).copy(
    primary = k.akcent,
    onPrimary = k.naAkcencie,
    background = k.tlo,
    onBackground = k.tekst,
    surface = k.panel,
    onSurface = k.tekst,
    onSurfaceVariant = k.przygaszony,
    outline = k.przygaszony,
    outlineVariant = k.linia,
    error = k.ostrzezenie,
    onError = k.panel,
)
