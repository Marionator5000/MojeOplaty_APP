package io.github.marionator5000.rachunki.rachunek

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.marionator5000.rachunki.MainActivity
import io.github.marionator5000.rachunki.MojeOplatyApp
import io.github.marionator5000.rachunki.dane.Dane
import io.github.marionator5000.rachunki.dane.PRZYKLAD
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
class RachunekEkranTest {
    @get:Rule val ekran = createEmptyComposeRule()
    private lateinit var scena: ActivityScenario<MainActivity>
    private val dane get() = ApplicationProvider.getApplicationContext<MojeOplatyApp>().kontener.dane

    private fun uruchom(d: Dane = PRZYKLAD) {
        runBlocking { dane.podmien(d) }
        scena = ActivityScenario.launch(MainActivity::class.java)
        czekaj("Rok"); ekran.onNode(hasText("Rok") and isSelectable()).performScrollTo().performClick(); czekaj("Tabela roku")
    }

    @After fun zamknij() = scena.close()

    private fun czekaj(tekst: String) = ekran.waitUntil(5_000) { ekran.onAllNodes(hasText(tekst, substring = true)).fetchSemanticsNodes().isNotEmpty() }
    private fun widac(vararg teksty: String) = teksty.forEach { ekran.onAllNodes(hasText(it, substring = true)).onFirst().performScrollTo() }
    /** W 2025 roku przykładu każda kategoria ma jedną opłatę, więc zaczyna zwinięta. */
    private fun rozwin(kategoria: String) = ekran.onNode(hasText(kategoria) and hasClickAction()).performScrollTo().performClick()
    private fun dotknij(opis: String) { ekran.onNodeWithContentDescription(opis).performScrollTo().performClick() }

    @Test fun `rachunek z tabeli pokazuje pozycje, VAT i sumę`() {
        uruchom()
        ekran.onNodeWithContentDescription("Poprzedni rok").performClick()
        dotknij("Prąd, luty 2024, 209,10\u00A0zł")
        czekaj("Prąd, luty 2024")
        widac("300 kWh", "01.12.2023 – 31.01.2024", "Energia czynna", "184,50\u00A0zł z VAT", "24,60\u00A0zł z VAT", "Razem netto", "39,10\u00A0zł", "Pozycje wyliczone ze stawek", "Nie ma rachunku z tego miesiąca rok wcześniej.", "drugi wiersz")
    }

    @Test fun `sąsiednie rachunki i powrót do tabeli`() {
        uruchom()
        rozwin("Media")
        dotknij("Internet, styczeń 2025, 50,50\u00A0zł")
        czekaj("Internet, styczeń 2025")
        widac("termin 10.01.2025")
        for (t in listOf("Z czego się składa", "Skąd zmiana")) assertEquals("stała opłata nigdy nie ma pozycji", 0, ekran.onAllNodes(hasText(t)).fetchSemanticsNodes().size)
        ekran.onNodeWithText("‹ grudzień 2024").performScrollTo().performClick()
        czekaj("Internet, grudzień 2024")
        ekran.onNodeWithText("Wróć").performScrollTo().performClick()
        czekaj("Tabela roku")
    }

    @Test fun `kilka rachunków w miesiącu daje wybór`() {
        uruchom(PRZYKLAD.copy(rachunki = PRZYKLAD.rachunki + rachunek(9, 4, "2025-01", 700).copy(termin = "2025-01-20")))
        rozwin("Mieszkanie")
        dotknij("Woda, styczeń 2025, 37,00\u00A0zł")
        czekaj("Wybierz jeden")
        ekran.onNodeWithText("7,00\u00A0zł, termin 20.01.2025").performClick()
        czekaj("Ten rachunek ma tylko kwotę")
    }

    @Test fun `rachunek usunięty w międzyczasie nie zostawia pustego ekranu`() {
        uruchom()
        rozwin("Mieszkanie")
        dotknij("Woda, styczeń 2025, 30,00\u00A0zł")
        czekaj("ciepła 1, zimna 2,5")
        runBlocking { dane.podmien(PRZYKLAD.copy(rachunki = PRZYKLAD.rachunki.filter { it.id != 5L }, odczytyWody = emptyList())) }
        czekaj("Nie ma tego rachunku")
        ekran.onNodeWithText("Wróć").performClick()
        czekaj("Tabela roku")
    }

    @Test fun `przyczyny mają opis dla TalkBack`() {
        val rokWczesniej = rachunek(20, 1, "2023-02", 10_000)
        uruchom(PRZYKLAD.copy(
            rachunki = PRZYKLAD.rachunki + rokWczesniej, zuzycia = PRZYKLAD.zuzycia + PRZYKLAD.zuzycia[0].copy(rachunek = 20, ilosc = 150_000),
            pozycje = PRZYKLAD.pozycje + PRZYKLAD.pozycje.map { it.copy(id = it.id + 100, rachunek = 20, wartosc = it.wartosc / 2) },
        ))
        ekran.onNodeWithContentDescription("Poprzedni rok").performClick()
        dotknij("Prąd, luty 2024, 209,10\u00A0zł")
        czekaj("Skąd zmiana")
        ekran.onNode(hasContentDescription("Skąd zmiana. Cena kWh: 0,00\u00A0zł, Zużycie: +92,25\u00A0zł, Opł. stałe: +12,30\u00A0zł", substring = true)).performScrollTo()
    }

    @Test @Config(qualifiers = "pl-rPL-w800dp-h1280dp-port-xhdpi", fontScale = 2f)
    fun `przy największej czcionce wszystko da się przewinąć`() {
        uruchom()
        ekran.onNodeWithContentDescription("Poprzedni rok").performClick()
        ekran.onNodeWithText("Prąd").performScrollTo()
        dotknij("Prąd, luty 2024, 209,10\u00A0zł")
        czekaj("Prąd, luty 2024")
        widac("Abonamentowa", "Wróć")
    }
}
