package io.github.marionator5000.rachunki.rok

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.marionator5000.rachunki.MainActivity
import io.github.marionator5000.rachunki.MojeOplatyApp
import io.github.marionator5000.rachunki.dane.PRZYKLAD
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class RokEkranTest {
    @get:Rule val ekran = createEmptyComposeRule()
    private lateinit var scena: ActivityScenario<MainActivity>

    @Before fun uruchom() {
        runBlocking { ApplicationProvider.getApplicationContext<MojeOplatyApp>().kontener.dane.podmien(PRZYKLAD) }
        scena = ActivityScenario.launch(MainActivity::class.java)
        ekran.waitUntil(5_000) { ekran.onAllNodes(hasText("Rok") and isSelectable()).fetchSemanticsNodes().isNotEmpty() }
        ekran.onNode(hasText("Rok") and isSelectable()).performClick()
        ekran.waitUntil(5_000) { ekran.onAllNodes(hasText("Tabela roku")).fetchSemanticsNodes().isNotEmpty() }
    }

    @After fun zamknij() = scena.close()

    private fun ile(tekst: String) = ekran.onAllNodes(hasText(tekst)).fetchSemanticsNodes().size
    /** Nazwa kategorii jest też w legendzie, ale tylko w tabeli da się jej dotknąć. */
    private fun kategoria(nazwa: String) = ekran.onNode(hasText(nazwa) and hasClickAction())
    private fun poprzedniRok() { ekran.onNodeWithContentDescription("Poprzedni rok").performClick(); ekran.waitForIdle() }

    @Test fun `każda kwota ma pełny opis dla TalkBack`() {
        poprzedniRok()
        ekran.onNodeWithContentDescription("Prąd, luty 2024, 209,10\u00A0zł").performScrollTo().assertIsDisplayed()
        ekran.onNodeWithContentDescription("Zwrot za ogrzewanie, kwiecień 2024, −20,25\u00A0zł").assertExists()
        ekran.onNodeWithContentDescription("Prąd, marzec 2024, brak rachunku").assertExists()
        ekran.onNodeWithText("Razem 239,35\u00A0zł").assertIsDisplayed()
    }

    @Test fun `pierwszy rok nie udaje porównania, a rok w trakcie mówi, za które miesiące`() {
        ekran.onNodeWithText("wobec 2024, sty–sty").assertExists()
        poprzedniRok()
        assertEquals(0, ekran.onAllNodes(hasText("wobec", substring = true)).fetchSemanticsNodes().size)
        ekran.onNodeWithContentDescription("Poprzedni rok").assertIsNotEnabled()
    }

    @Test fun `zwinięta kategoria chowa opłaty i zostaje tak po obrocie`() {
        poprzedniRok()
        assertEquals("Media mają jedną opłatę", 0, ile("Internet"))
        kategoria("Media").performScrollTo().performClick()
        ekran.onNodeWithText("Internet").assertExists()
        kategoria("Mieszkanie").performScrollTo().performClick()
        assertEquals(0, ile("Prąd"))
        scena.recreate()
        ekran.waitUntil(5_000) { ile("Internet") == 1 }
        assertEquals(0, ile("Prąd"))
        ekran.onNodeWithText("2024").assertExists()
    }

    @Test fun `wykresy mają opis dla TalkBack, a dotknięcie pokazuje dokładną kwotę`() {
        poprzedniRok()
        val wydatki = ekran.onNode(hasContentDescription("Wydatki miesiąc po miesiącu. styczeń: 0 zł, luty: 209 zł", substring = true))
        wydatki.assertExists()
        wydatki.performTouchInput { click(Offset(right - 20f, centerY)) }
        ekran.onNodeWithText("grudzień 2024: 50,50\u00A0zł\nMedia: 50,50\u00A0zł").assertIsDisplayed()
        wydatki.performTouchInput { click(Offset(right - 20f, centerY)) }
        assertEquals("drugie dotknięcie chowa dymek", 0, ile("grudzień 2024: 50,50\u00A0zł\nMedia: 50,50\u00A0zł"))
        ekran.onNodeWithContentDescription("Poprzedni rok").assertIsNotEnabled()
    }

    @Test fun `kategorię da się wyłączyć z porównania i zostaje wyłączona`() {
        ekran.onNodeWithText("Wszystkie kategorie").assertExists()
        ekran.onNodeWithText("Zmień").performScrollTo().performClick()
        ekran.onNodeWithText("✓ Media").performScrollTo().performClick()
        ekran.waitUntil(5_000) { ile("Bez: Media") == 1 }
        scena.recreate()
        ekran.waitUntil(5_000) { ile("Bez: Media") == 1 }
    }

    @Test @Config(qualifiers = "pl-rPL-w800dp-h1280dp-port-xhdpi", fontScale = 2f)
    fun `przy największej czcionce da się dojść do grudnia, a nazwa zostaje`() {
        poprzedniRok()
        kategoria("Media").performScrollTo().performClick()
        // Najpierw w dół do wiersza, potem w bok do miesiąca.
        ekran.onNodeWithText("Internet").performScrollTo()
        ekran.onNodeWithContentDescription("Internet, grudzień 2024, 50,50\u00A0zł").performScrollTo().assertIsDisplayed()
        ekran.onNodeWithText("Internet").assertIsDisplayed()
        ekran.onNode(hasContentDescription("styczeń") and isSelectable()).assertExists()
    }
}
