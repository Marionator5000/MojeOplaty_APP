package io.github.marionator5000.rachunki.kopia

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.marionator5000.rachunki.MainActivity
import io.github.marionator5000.rachunki.MojeOplatyApp
import io.github.marionator5000.rachunki.dane.PRZYKLAD
import io.github.marionator5000.rachunki.dane.rachunek
import io.github.marionator5000.rachunki.logi.PlikiLogow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
class WczytywanieEkranTest {
    @get:Rule val ekran = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<MojeOplatyApp>()
    private lateinit var scena: ActivityScenario<MainActivity>
    private val uri = Uri.parse("content://test/Faktura%20tajna.json")
    private val startowy get() = javaClass.getResource("/kopia/z-pythona.json")!!.readBytes()

    @Before fun uruchom() {
        scena = ActivityScenario.launch(MainActivity::class.java)
        czekajNa("Nie ma jeszcze danych")
        ekran.onNodeWithText("Przejdź do ustawień").performClick()
        czekajNa("Na tablecie nie ma jeszcze żadnych rachunków.")
    }

    @After fun zamknij() = scena.close()

    private fun czekajNa(tekst: String) {
        ekran.waitUntil(5_000) { ekran.onAllNodes(hasText(tekst)).fetchSemanticsNodes().isNotEmpty() }
        ekran.onNodeWithText(tekst).performScrollToJesliTrzeba().assertIsDisplayed()
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.performScrollToJesliTrzeba() = apply { runCatching { performScrollTo() } }

    private fun wskaz(przycisk: String, tresc: ByteArray? = null) {
        if (tresc != null) shadowOf(app.contentResolver).registerInputStream(uri, tresc.inputStream())
        ekran.onNodeWithText(przycisk).performScrollTo().performClick()
        ekran.waitForIdle()
        scena.onActivity { a ->
            val s = shadowOf(a)
            s.receiveResult(s.nextStartedActivityForResult.intent, Activity.RESULT_OK, Intent().setData(uri))
        }
    }

    private fun wBazie() = runBlocking { app.kontener.dane.wszystko() }

    @Test fun `plik startowy pokazuje liczby, wczytuje się i zgadza z arkuszem`() {
        wskaz("Wczytaj plik", startowy)
        czekajNa("W pliku: 3 rachunki")
        czekajNa("Na tablecie: 0 rachunków")
        assertEquals("przed potwierdzeniem nic się nie zmienia", 0, wBazie().rachunki.size)
        ekran.onNodeWithText("Wczytaj te dane").performClick()
        czekajNa("Dane są wczytane")
        assertEquals(2, ekran.onAllNodes(hasText("✓ jak w arkuszu")).fetchSemanticsNodes().size)
        czekajNa("79,75\u00A0zł")
        scena.recreate()
        czekajNa("Dane są wczytane")
        ekran.onNodeWithText("Gotowe").performClick()
        czekajNa("3 rachunki")
        ekran.onNode(hasText("Płatności") and isSelectable()).performClick()
        czekajNa("79,75\u00A0zł")
    }

    @Test fun `zły plik mówi dlaczego i niczego nie zmienia`() {
        runBlocking { app.kontener.dane.podmien(PRZYKLAD) }
        czekajNa("5 rachunków")
        wskaz("Wczytaj plik", "data;kwota".toByteArray())
        czekajNa("! To nie jest plik tej aplikacji")
        ekran.onNodeWithText("Wróć").performClick()
        czekajNa("5 rachunków")
        assertEquals(PRZYKLAD, wBazie())
    }

    @Test fun `zastąpienie danych można cofnąć`() {
        runBlocking { app.kontener.dane.podmien(PRZYKLAD) }
        czekajNa("5 rachunków")
        val b = PRZYKLAD.copy(rachunki = PRZYKLAD.rachunki + rachunek(6, 3, "2026-01", 5050))
        wskaz("Wczytaj plik", zapiszKopie(b, "0.003", ZonedDateTime.now()).toByteArray())
        czekajNa("Na tablecie: 5 rachunków")
        ekran.onNodeWithText("Zastąp dane").performClick()
        czekajNa("Dane są wczytane")
        assertEquals(b, wBazie())
        ekran.onNodeWithText("Wróć do poprzednich danych").performScrollTo().performClick()
        czekajNa("Wróciły poprzednie dane")
        assertEquals(PRZYKLAD, wBazie())
    }

    @Test fun `zapis do pliku działa dopiero z danymi i daje się wczytać`() {
        ekran.onNodeWithText("Zapisz do pliku").assertIsNotEnabled()
        runBlocking { app.kontener.dane.podmien(PRZYKLAD) }
        czekajNa("5 rachunków")
        ekran.onNodeWithText("Zapisz do pliku").assertIsEnabled()
        val plik = ByteArrayOutputStream()
        shadowOf(app.contentResolver).registerOutputStream(uri, plik)
        wskaz("Zapisz do pliku")
        czekajNa("Zapisano dane do pliku")
        assertEquals(PRZYKLAD, (odczytajKopie(plik.toByteArray().inputStream()) as WynikOdczytu.Dobra).dane)
    }

    @Test fun `nazwa wybranego pliku nie trafia do logu`() {
        wskaz("Wczytaj plik", startowy)
        czekajNa("W pliku: 3 rachunki")
        app.logi.dziennik.poczekaj()
        val log = PlikiLogow(File(app.filesDir, "logi")).wczytaj()
        assertFalse(log, "tajna" in log)
        assertEquals(1, Regex("INFO ekran wczytajplik").findAll(log).count())
    }

    @Test @Config(qualifiers = "pl-rPL-w800dp-h1280dp-port-xhdpi", fontScale = 2f)
    fun `przy największej czcionce da się potwierdzić`() {
        wskaz("Wczytaj plik", startowy)
        ekran.waitUntil(5_000) { ekran.onAllNodes(hasText("Wczytaj te dane")).fetchSemanticsNodes().isNotEmpty() }
        ekran.onNodeWithText("Wczytaj te dane").performScrollTo().performClick()
        czekajNa("Dane są wczytane")
    }
}
