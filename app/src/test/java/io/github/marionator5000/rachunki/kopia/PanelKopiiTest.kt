package io.github.marionator5000.rachunki.kopia

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import io.github.marionator5000.rachunki.MainActivity
import io.github.marionator5000.rachunki.wyglad.MojeOplatyMotyw
import io.github.marionator5000.rachunki.wyglad.Motyw
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class PanelKopiiTest {
    @get:Rule val ekran = createEmptyComposeRule()
    private lateinit var scena: ActivityScenario<MainActivity>
    private val klikniete = mutableListOf<String>()
    private val polaczono = ZapisKopii(polaczono = true)

    private fun pokaz(stan: StanPaneluKopii, saDane: Boolean = true) {
        scena = ActivityScenario.launch(MainActivity::class.java)
        scena.onActivity { a ->
            a.setContent {
                MojeOplatyMotyw(Motyw.DZIEN) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        PanelKopii(stan, saDane, { klikniete += "połącz" }, { klikniete += "kopia" }, { klikniete += "lista" }, { klikniete += "odtwórz $it" })
                    }
                }
            }
        }
    }

    @After fun zamknij() = scena.close()

    private fun widac(vararg teksty: String) = teksty.forEach { ekran.onNodeWithText(it).performScrollTo() }
    private fun nieMa(tekst: String) = assertEquals(tekst, 0, ekran.onAllNodes(hasText(tekst)).fetchSemanticsNodes().size)

    @Test fun `ładowanie`() { pokaz(StanPaneluKopii()); widac("Wczytywanie…") }

    @Test fun `niepołączono`() {
        pokaz(StanPaneluKopii(ZapisKopii()))
        ekran.onNodeWithText("Połącz z Dyskiem").performClick()
        assertEquals(listOf("połącz"), klikniete)
        nieMa("Zrób kopię teraz")
    }

    @Test fun `rezygnacja nie wygląda jak błąd`() {
        pokaz(StanPaneluKopii(ZapisKopii(), polaczenie = WynikPolaczenia.REZYGNACJA))
        widac("Nie połączono", "Połącz z Dyskiem")
    }

    @Test fun `brak usług Google wygląda jak błąd`() {
        pokaz(StanPaneluKopii(ZapisKopii(), polaczenie = WynikPolaczenia.NIEDOSTEPNE))
        widac("! Nie udało się połączyć z Google")
    }

    @Test fun `połączono bez kopii i bez danych`() {
        pokaz(StanPaneluKopii(polaczono, konto = "osoba@example.com"), saDane = false)
        widac("Połączono: osoba@example.com", "Z tego tabletu nie ma jeszcze żadnej kopii.")
        ekran.onNodeWithText("Zrób kopię teraz").assertIsNotEnabled()
        ekran.onNodeWithText("Pokaż kopie").assertIsEnabled()
    }

    @Test fun `trwa kopia`() {
        pokaz(StanPaneluKopii(polaczono, trwa = true))
        widac("Zapisywanie kopii…")
        ekran.onNodeWithText("Zrób kopię teraz").assertIsNotEnabled()
    }

    @Test fun `po ręcznej kopii`() {
        pokaz(StanPaneluKopii(polaczono.copy(ostatniaKopia = Instant.parse("2026-12-31T11:05:00Z").toEpochMilli()), wlasnieZapisana = true))
        widac("Kopia jest na Dysku")
        assertEquals(1, ekran.onAllNodes(hasText("Ostatnia kopia: 31.12.2026", substring = true)).fetchSemanticsNodes().size)
    }

    @Test fun `każdy błąd mówi, co się stało`() {
        pokaz(StanPaneluKopii(polaczono.copy(blad = "BRAK_MIEJSCA")))
        widac("! Na Dysku Google brakuje miejsca")
        nieMa("Połącz ponownie")
    }

    @Test fun `wygasła zgoda proponuje ponowne połączenie`() {
        pokaz(StanPaneluKopii(polaczono.copy(blad = BLAD_BRAK_ZGODY)))
        widac("! Google prosi o ponowną zgodę")
        ekran.onNodeWithText("Połącz ponownie").performClick()
        assertEquals(listOf("połącz"), klikniete)
    }

    @Test fun `zaległa kopia ostrzega`() {
        pokaz(StanPaneluKopii(polaczono.copy(bezKopiiOd = 1)))
        widac("! Zmiany nie mają kopii od ponad 7 dni")
    }

    @Test fun `pusta lista tłumaczy, skąd może się brać`() {
        pokaz(StanPaneluKopii(polaczono, lista = ListaKopii.Sa(emptyList())))
        widac("Na tym koncie nie ma kopii")
    }

    @Test fun `błąd listy nie udaje pustej listy`() {
        pokaz(StanPaneluKopii(polaczono, lista = ListaKopii.Blad("BRAK_SIECI")))
        widac("! Brak połączenia z internetem")
        nieMa("Na tym koncie nie ma kopii")
    }

    @Test @Config(qualifiers = "pl-rPL-w800dp-h1280dp-port-xhdpi", fontScale = 2f)
    fun `z listy da się odtworzyć wybraną kopię`() {
        val kopie = listOf(KopiaNaDysku("a", "n", Instant.parse("2026-12-31T11:00:00Z"), 977), KopiaNaDysku("b", "n", Instant.parse("2026-11-30T11:00:00Z"), null))
        pokaz(StanPaneluKopii(polaczono, lista = ListaKopii.Sa(kopie)))
        widac("977 rachunków")
        ekran.onNode(hasContentDescription("Odtwórz kopię z 30.11.2026", substring = true)).performScrollTo().performClick()
        assertEquals(listOf("odtwórz b"), klikniete)
    }
}
