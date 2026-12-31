package io.github.marionator5000.rachunki.wyglad

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KontrastTest {
    private fun kontrast(a: Color, b: Color): Float {
        val (jasny, ciemny) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (jasny + 0.05f) / (ciemny + 0.05f)
    }

    @Test fun `tekst jest czytelny w dzień i w nocy`() {
        for (k in listOf(Bialy, Popiol)) for (pod in listOf(k.tlo, k.panel)) {
            for ((nazwa, kolor) in listOf("tekst" to k.tekst, "przygaszony" to k.przygaszony, "akcent" to k.akcent, "ostrzeżenie" to k.ostrzezenie)) {
                assertTrue("$nazwa, ciemne=${k.ciemne}: ${kontrast(kolor, pod)}", kontrast(kolor, pod) >= 4.5f)
            }
        }
        for (k in listOf(Bialy, Popiol)) assertTrue(kontrast(k.naAkcencie, k.akcent) >= 4.5f)
    }

    @Test fun `każda paleta ma osiem różnych kolorów kategorii`() {
        for (k in listOf(Bialy, Popiol)) assertEquals(8, k.kategorie.toSet().size)
    }
}
