package io.github.marionator5000.rachunki.analiza

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.marionator5000.rachunki.MainActivity
import io.github.marionator5000.rachunki.MojeOplatyApp
import io.github.marionator5000.rachunki.dane.Dane
import io.github.marionator5000.rachunki.dane.OdczytWody
import io.github.marionator5000.rachunki.dane.PRZYKLAD
import io.github.marionator5000.rachunki.dane.Pozycja
import io.github.marionator5000.rachunki.dane.RodzajPozycji
import io.github.marionator5000.rachunki.dane.SposobLiczenia
import io.github.marionator5000.rachunki.dane.Zrodlo
import io.github.marionator5000.rachunki.dane.Zuzycie
import io.github.marionator5000.rachunki.dane.oplata
import io.github.marionator5000.rachunki.dane.rachunek
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class AnalizaEkranTest {
    @get:Rule val ekran = createEmptyComposeRule()
    private lateinit var scena: ActivityScenario<MainActivity>

    private fun poz(id: Long, r: Long, rodzaj: RodzajPozycji, ile: Long, cena: Long) =
        Pozycja(id, r, 1, "$rodzaj", rodzaj, SposobLiczenia.ZA_JEDNOSTKE, null, null, ile, cena, ile * cena / 1_000_000, null, Zrodlo.Z_FAKTURY)

    /** Przykład rozszerzony o gaz z pozycjami, drugi rok wody i dwie zmiany internetu. */
    private val dane = PRZYKLAD.copy(
        oplaty = PRZYKLAD.oplaty + oplata(5, "Gaz").copy(jednostka = "m³"),
        rachunki = PRZYKLAD.rachunki + listOf(
            rachunek(20, 5, "2024-03", 1_000), rachunek(21, 5, "2025-01", 2_000), rachunek(22, 4, "2024-01", 2_000),
            rachunek(23, 3, "2024-10", 4_000), rachunek(24, 3, "2024-11", 5_050),
        ),
        zuzycia = PRZYKLAD.zuzycia + listOf(Zuzycie(20, null, null, 10_000), Zuzycie(21, null, null, 10_000)),
        odczytyWody = PRZYKLAD.odczytyWody + OdczytWody(22, 1_000, 2_500),
        pozycje = PRZYKLAD.pozycje + listOf(poz(50, 20, RodzajPozycji.INNA, 10_000, 100_000), poz(51, 21, RodzajPozycji.INNA, 10_000, 200_000), poz(52, 5, RodzajPozycji.WODA_I_SCIEKI, 3_500, 857_143)),
    )

    private fun uruchom(d: Dane = dane) {
        runBlocking { ApplicationProvider.getApplicationContext<MojeOplatyApp>().kontener.dane.podmien(d) }
        scena = ActivityScenario.launch(MainActivity::class.java)
        czekaj("Analiza"); opcja("Analiza").performScrollTo().performClick(); czekaj("Koszt")
    }

    @After fun zamknij() = scena.close()

    private fun ile(tekst: String) = ekran.onAllNodes(hasText(tekst)).fetchSemanticsNodes().size
    private fun czekaj(tekst: String) = ekran.waitUntil(5_000) { ile(tekst) > 0 }
    private fun opcja(nazwa: String): SemanticsNodeInteraction = ekran.onAllNodes((hasText(nazwa) or hasText("✓ $nazwa")) and isSelectable()).onFirst()
    private fun wybierz(nazwa: String) { opcja(nazwa).performScrollTo().performClick(); ekran.waitForIdle(); ekran.waitUntil(5_000) { ile("✓ $nazwa") > 0 } }
    private fun opis(poczatek: String) = ekran.onNode(hasContentDescription(poczatek, substring = true))

    @Test fun `zaczyna od prądu i pokazuje jego wykresy`() {
        uruchom()
        opcja("Prąd").assertIsSelected()
        for (t in listOf("Cena 1 kWh", "Opłaty stałe", "Każdy rachunek", "Z czego składa się koszt", "Skąd zmiana")) assertEquals(t, 1, ile(t))
        opis("Koszt. 2024: 209,10\u00A0zł, 2025: 0,00\u00A0zł").assertExists()
        opis("Z czego składa się koszt. 2024, Stałe opłaty sieciowe: 24,60\u00A0zł, Energia czynna: 184,50\u00A0zł").assertExists()
    }

    @Test fun `woda ma podział na ciepłą i zimną, poziom cen i przyczyny`() {
        uruchom()
        wybierz("Woda")
        czekaj("Poziom cen")
        opis("Zużycie. 2024: 3,5 m³, ciepła: 1, zimna: 2,5").assertExists()
        opis("Poziom cen. 2024: 67%, 2025: 100%").assertExists()
        opis("Skąd zmiana. Cena m³: +10,00\u00A0zł, Zużycie: 0,00\u00A0zł, Razem: +10,00\u00A0zł").assertExists()
        assertEquals("wykres właściwy prądowi", 0, ile("Z czego składa się koszt"))
    }

    @Test fun `inna opłata z pozycjami nie dostaje wykresów prądu`() {
        uruchom()
        wybierz("Gaz")
        opis("Zużycie. 2024: 10 m³, 2025: 10 m³").assertExists()
        assertEquals(0, ile("Opłaty stałe"))
        // Styczeń 2025 porównujemy tylko ze styczniem 2024, a wtedy gazu nie było.
        assertEquals(1, ekran.onAllNodes(hasText("nie ma pozycji albo zużycia", substring = true)).fetchSemanticsNodes().size)
    }

    @Test fun `zwykła opłata ma średnią i zmiany kwoty`() {
        uruchom()
        wybierz("Media")
        czekaj("Zmiany kwoty")
        assertEquals("kategoria z jedną opłatą nie ma „Razem”", 0, ile("Razem"))
        ekran.onNodeWithContentDescription("Poprzedni rok").performScrollTo().performClick()
        czekaj("W 2024")
        assertEquals(1, ile("141,00\u00A0zł"))
        assertEquals(1, ile("40,00\u00A0zł → 50,50\u00A0zł"))
    }

    @Test fun `kategoria razem sumuje opłaty, a wybór przetrwa obrót`() {
        uruchom()
        wybierz("Razem")
        opis("Koszt. 2024: 218,85\u00A0zł, 2025: 50,00\u00A0zł").assertExists()
        scena.recreate()
        ekran.waitUntil(5_000) { ile("✓ Razem") > 0 }
    }

    @Test fun `opłata bez rachunków w wybranym roku pokazuje zero, a nie pusty ekran`() {
        uruchom()
        wybierz("Zwrot za ogrzewanie")
        czekaj("W 2025")
        assertEquals(1, ile("0,00\u00A0zł".let { "Zwrot za ogrzewanie: $it" }))
    }

    @Test @Config(qualifiers = "pl-rPL-w800dp-h1280dp-port-xhdpi", fontScale = 2f)
    fun `przy największej czcionce wszystkie wykresy da się obejrzeć`() {
        uruchom()
        for (t in listOf("Koszt", "Zużycie", "Skąd zmiana", "Cena 1 kWh", "Każdy rachunek", "Z czego składa się koszt")) ekran.onAllNodes(hasText(t)).onFirst().performScrollTo()
    }
}
