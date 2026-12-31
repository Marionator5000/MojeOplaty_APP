package io.github.marionator5000.rachunki.nawigacja

import android.content.ClipboardManager
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.marionator5000.rachunki.BuildConfig
import io.github.marionator5000.rachunki.MainActivity
import io.github.marionator5000.rachunki.MojeOplatyApp
import io.github.marionator5000.rachunki.aktualizacje.PasekAktualizacji
import io.github.marionator5000.rachunki.aktualizacje.StanAktualizacji
import io.github.marionator5000.rachunki.aktualizacje.Wydanie
import io.github.marionator5000.rachunki.aktualizacje.nazwaWersji
import io.github.marionator5000.rachunki.logi.PlikiLogow
import io.github.marionator5000.rachunki.wyglad.MojeOplatyMotyw
import io.github.marionator5000.rachunki.wyglad.Motyw
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
class AplikacjaTest {
    @get:Rule val ekran = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<MojeOplatyApp>()
    private lateinit var scena: ActivityScenario<MainActivity>

    private fun uruchom() {
        scena = ActivityScenario.launch(MainActivity::class.java)
    }

    @After fun zamknij() = scena.close()

    private fun czekajNa(tekst: String) {
        ekran.waitUntil(5_000) { ekran.onAllNodes(hasText(tekst)).fetchSemanticsNodes().isNotEmpty() }
        ekran.onNodeWithText(tekst).assertIsDisplayed()
    }

    private fun zakladka(nazwa: String) = ekran.onNode(hasText(nazwa) and isSelectable())

    @Test fun `każda zakładka otwiera swój ekran`() {
        uruchom()
        czekajNa("Nie ma jeszcze danych")
        for ((nazwa, tresc) in listOf(
            "Rok" to "Nie ma jeszcze danych za rok",
            "Analiza" to "Nie ma jeszcze czego analizować",
            "Opłaty" to "Nie ma jeszcze opłat",
            "Ustawienia" to "Wygląd",
            "Płatności" to "Nie ma jeszcze danych",
        )) {
            zakladka(nazwa).performClick()
            czekajNa(tresc)
            zakladka(nazwa).assertIsSelected()
        }
    }

    @Test fun `zakładka zostaje po obrocie`() {
        uruchom()
        czekajNa("Nie ma jeszcze danych")
        zakladka("Analiza").performClick()
        czekajNa("Nie ma jeszcze czego analizować")
        scena.recreate()
        czekajNa("Nie ma jeszcze czego analizować")
    }

    @Test @Config(qualifiers = "pl-rPL-w800dp-h1280dp-port-xhdpi", fontScale = 2f)
    fun `przy największej czcionce da się dojść do logów`() {
        uruchom()
        czekajNa("Nie ma jeszcze danych")
        zakladka("Ustawienia").performScrollTo().performClick()
        ekran.onNodeWithText("Pokaż logi").performScrollTo().performClick()
        czekajNa("Kopiuj")
    }

    @Test fun `wybrany motyw zostaje po ponownym otwarciu`() {
        uruchom()
        czekajNa("Nie ma jeszcze danych")
        zakladka("Ustawienia").performClick()
        ekran.onNodeWithText("Noc").performClick()
        czekajNa("✓ Noc")
        scena.recreate()
        czekajNa("✓ Noc")
    }

    @Test fun `kopia logów ma nagłówek i ślad pracy`() {
        uruchom()
        czekajNa("Nie ma jeszcze danych")
        zakladka("Ustawienia").performClick()
        ekran.onNodeWithText("Pokaż logi").performScrollTo().performClick()
        czekajNa("Kopiuj")
        ekran.onNodeWithText("Kopiuj").performClick()
        czekajNa("Skopiowano logi")
        val tekst = app.getSystemService(ClipboardManager::class.java).primaryClip!!.getItemAt(0).text.toString()
        val kod = BuildConfig.VERSION_CODE
        assertTrue(tekst, tekst.startsWith("Moje Opłaty TEST ${nazwaWersji(kod)} (versionCode $kod), wariant github"))
        assertTrue(tekst, tekst.contains("INFO start aplikacja uruchomiona"))
        assertTrue(tekst, tekst.contains("INFO ekran ustawienia"))
    }

    @Test fun `obrót nie udaje przejścia na inny ekran`() {
        uruchom()
        czekajNa("Nie ma jeszcze danych")
        zakladka("Ustawienia").performClick()
        czekajNa("Wygląd")
        repeat(2) { scena.recreate(); czekajNa("Wygląd") }
        zakladka("Rok").performClick()
        czekajNa("Nie ma jeszcze danych za rok")
        app.logi.dziennik.poczekaj()
        val ekrany = Regex("INFO ekran (\\w+)").findAll(PlikiLogow(File(app.filesDir, "logi")).wczytaj()).map { it.groupValues[1] }.toList()
        assertEquals(listOf("platnosci", "ustawienia", "rok"), ekrany)
    }

    @Test fun `build testowy mówi, dlaczego się nie aktualizuje`() {
        uruchom()
        czekajNa("Nie ma jeszcze danych")
        zakladka("Ustawienia").performClick()
        ekran.waitUntil(5_000) { ekran.onAllNodes(hasText("To wersja testowa", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(ekran.onAllNodes(hasText("Sprawdź aktualizacje") and hasClickAction()).fetchSemanticsNodes().isEmpty())
    }

    @Test fun `o nowej wersji mówi pasek, który prowadzi do ustawień`() {
        var otwarto = 0
        scena = ActivityScenario.launch(MainActivity::class.java)
        scena.onActivity {
            it.setContent { MojeOplatyMotyw(Motyw.DZIEN) { PasekAktualizacji(StanAktualizacji.Dostepna(Wydanie(2, "0.002", "", "", ""))) { otwarto++ } } }
        }
        czekajNa("Jest wersja 0.002")
        ekran.onNodeWithText("Pokaż").performClick()
        ekran.runOnIdle { assertEquals(1, otwarto) }
    }

    @Test fun `po awarii najpierw jest ekran awarii i nic więcej nie rusza`() {
        app.logi.awarie.zapisz("main", IllegalStateException("celowa"))
        uruchom()
        czekajNa("Aplikacja zamknęła się przez błąd")
        assertFalse("reszta ruszyła za wcześnie", app.kontenerDziala)
        ekran.onNodeWithText("Pokaż logi").performClick()
        ekran.waitUntil(5_000) { ekran.onAllNodes(hasText("celowa", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        assertFalse(app.kontenerDziala)
        ekran.onNodeWithText("Wróć").performClick()
        ekran.onNodeWithText("Przejdź do aplikacji").performClick()
        czekajNa("Nie ma jeszcze danych")
        assertFalse("znacznik awarii został", app.logi.awarie.jest())
    }
}
