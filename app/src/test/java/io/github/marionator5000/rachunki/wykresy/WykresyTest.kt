package io.github.marionator5000.rachunki.wykresy

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import io.github.marionator5000.rachunki.MainActivity
import io.github.marionator5000.rachunki.wyglad.MojeOplatyMotyw
import io.github.marionator5000.rachunki.wyglad.Motyw
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Prawdziwe rysowanie, bo błędy układu tekstu wychodzą dopiero na płótnie. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WykresyTest {
    @get:Rule val ekran = createEmptyComposeRule()

    private fun narysuj(szerokosc: Dp, ile: Int, wartosc: (Int) -> Double) {
        val w = List(ile, wartosc)
        val f: (Double) -> String = { it.toString() }
        ActivityScenario.launch(MainActivity::class.java).use { scena ->
            scena.onActivity { a ->
                a.setContent {
                    MojeOplatyMotyw(Motyw.DZIEN) {
                        Column(Modifier.width(szerokosc).verticalScroll(rememberScrollState())) {
                            Slupki("a", w.mapIndexed { i, x -> Slupek("$i", x, "") }, w.indices.lastOrNull()?.let(::setOf).orEmpty(), f, 40.dp)
                            SlupkiZlozone("b", w.map { Kolumna("x", listOf(it, -it), "") }, listOf(Color.Red, Color.Blue), f, 40.dp)
                            DwieLinie("c", w.map { "sty" }, w, w.map { null }, "2026" to "2025", w.map { "" }, f, 40.dp)
                            Schodki("d", w.mapIndexed { i, x -> Punkt(2014.0 + i, x, "") }, f, 40.dp)
                            Punkty("e", w.map { Punkt(it, it, "") }, f, f, 40.dp)
                            Kaskada("f", w.map { "Cena" to it.toLong() }, "Razem", { "$it" }, w.map { "" } + "", 40.dp)
                        }
                    }
                }
            }
            ekran.waitForIdle()
            ekran.onRoot().captureToImage()
        }
    }

    @Test fun `bardzo wąski wykres się rysuje`() { for (szer in listOf(1.dp, 20.dp, 60.dp)) narysuj(szer, 5) { it * 1234.5 } }
    @Test fun `brak danych, jeden punkt i same zera się rysują`() { narysuj(400.dp, 0) { 0.0 }; narysuj(400.dp, 1) { 7.0 }; narysuj(400.dp, 12) { 0.0 } }
    @Test fun `same ujemne i bardzo duże wartości się rysują`() { narysuj(400.dp, 12) { -100.0 * it }; narysuj(400.dp, 3) { 1e9 * it } }
    @Test @Config(fontScale = 2f) fun `duża czcionka i mało miejsca się rysują`() = narysuj(120.dp, 13) { it * 999.0 }
}
