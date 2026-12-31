package io.github.marionator5000.rachunki.wyglad

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

/** Paleta z punktu 12 projektu. Ekrany biorą kolory tylko stąd. */
data class Kolory(
    val ciemne: Boolean,
    val tlo: Color,
    val panel: Color,
    val tekst: Color,
    val przygaszony: Color,
    val akcent: Color,
    val ostrzezenie: Color,
    /** Kolor kategorii nr 1–8. Dziewiąta i kolejne mają [przygaszony]. */
    val kategorie: List<Color>,
) {
    val naAkcencie: Color get() = panel
    val linia: Color = tekst.copy(alpha = 0.15f).compositeOver(panel)
}

val Bialy = Kolory(
    ciemne = false,
    tlo = Color(0xFFF4F6F9),
    panel = Color(0xFFFFFFFF),
    tekst = Color(0xFF14181F),
    przygaszony = Color(0xFF5A6473),
    akcent = Color(0xFF1765C1),
    ostrzezenie = Color(0xFFB3261E),
    kategorie = listOf(0xFF257DE0, 0xFFF47230, 0xFF00B894, 0xFFF2A600, 0xFFEE7FAC, 0xFF6A4BD8, 0xFF6FA31A, 0xFFB0479E).map(::Color),
)

val Popiol = Kolory(
    ciemne = true,
    tlo = Color(0xFF232322),
    panel = Color(0xFF2F2F2D),
    tekst = Color(0xFFF2F1EE),
    przygaszony = Color(0xFFB5B3AD),
    akcent = Color(0xFFE8E3D6),
    ostrzezenie = Color(0xFFFF8F87),
    kategorie = listOf(0xFF338CED, 0xFFE76624, 0xFF00A888, 0xFFD28E05, 0xFFE24D8B, 0xFF8F74F0, 0xFF7A9E22, 0xFFC062B4).map(::Color),
)

/** Kategoria zachowuje kolor po zmianie nazwy i kolejności, bo zależy on tylko od jej numeru. */
fun Kolory.kategoria(numer: Int): Color = kategorie.getOrNull(numer - 1) ?: przygaszony

/** Tło komórki tabeli. Nocą akcent jest jasny jak tekst, więc kładziemy go cieniej, żeby kwota została czytelna. */
fun Kolory.tloKomorki(krycie: Float): Color = akcent.copy(alpha = if (ciemne) krycie * 0.75f else krycie)

val LocalKolory = staticCompositionLocalOf { Bialy }
