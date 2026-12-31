package io.github.marionator5000.rachunki.rok

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
        ekran.onNodeWithText("Media").performScrollTo().performClick()
        ekran.onNodeWithText("Internet").assertExists()
        ekran.onNodeWithText("Mieszkanie").performScrollTo().performClick()
        assertEquals(0, ile("Prąd"))
        scena.recreate()
        ekran.waitUntil(5_000) { ile("Internet") == 1 }
        assertEquals(0, ile("Prąd"))
        ekran.onNodeWithText("2024").assertExists()
    }

    @Test @Config(qualifiers = "pl-rPL-w800dp-h1280dp-port-xhdpi", fontScale = 2f)
    fun `przy największej czcionce da się dojść do grudnia, a nazwa zostaje`() {
        poprzedniRok()
        ekran.onNodeWithText("Media").performScrollTo().performClick()
        ekran.onNodeWithContentDescription("Internet, grudzień 2024, 50,50\u00A0zł").performScrollTo().assertIsDisplayed()
        ekran.onNodeWithText("Internet").assertIsDisplayed()
        ekran.onNode(hasContentDescription("styczeń") and isSelectable()).assertExists()
    }
}
