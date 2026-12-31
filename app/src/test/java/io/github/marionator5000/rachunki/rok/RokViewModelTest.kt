package io.github.marionator5000.rachunki.rok

import androidx.lifecycle.SavedStateHandle
import io.github.marionator5000.rachunki.dane.Dane
import io.github.marionator5000.rachunki.dane.Kategoria
import io.github.marionator5000.rachunki.dane.PRZYKLAD
import io.github.marionator5000.rachunki.dane.oplata
import io.github.marionator5000.rachunki.dane.rachunek
import io.github.marionator5000.rachunki.obliczenia.Historia
import io.github.marionator5000.rachunki.obliczenia.StanHistorii
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RokViewModelTest {
    @Before fun start() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun stop() = Dispatchers.resetMain()

    private val historia = MutableStateFlow<StanHistorii>(StanHistorii.Jest(Historia(PRZYKLAD)))
    private val pominiete = MutableStateFlow<Set<Long>?>(null)
    private fun zVm(zapis: SavedStateHandle = SavedStateHandle(), praca: suspend (RokViewModel, () -> StanRoku.Jest) -> Unit) = runTest {
        val vm = RokViewModel(historia, zapis, pominiete) { pominiete.value = it }
        val zbieranie = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.stan.collect {} }
        vm.stan.first { it != StanRoku.Ladowanie }
        praca(vm) { vm.stan.value as StanRoku.Jest }
        zbieranie.cancel()
    }

    @Test fun `na start jest ostatni rok z rachunkami, a strzałki nie wychodzą poza dane`() = zVm { vm, stan ->
        assertEquals(2025, stan().tabela.rok)
        vm.zmienRok(1)
        assertEquals(2025, stan().tabela.rok)
        repeat(5) { vm.zmienRok(-1) }
        assertEquals(2024, stan().tabela.rok)
    }

    @Test fun `wybór przetrwa zamknięcie przez system`() {
        val zapis = SavedStateHandle()
        zVm(zapis) { vm, _ -> vm.zmienRok(-1); vm.wyroznij(4); vm.przestaw(2) }
        zVm(SavedStateHandle(zapis.keys().associateWith { zapis[it] })) { _, stan ->
            assertEquals(2024, stan().tabela.rok)
            assertEquals(4, stan().miesiac)
            assertEquals("Media mają jedną opłatę, więc przestawione są rozwinięte", emptySet<Long>(), stan().zwiniete)
        }
    }

    @Test fun `rok, którego już nie ma, wraca do ostatniego`() = zVm(SavedStateHandle(mapOf("rok" to 1999))) { _, stan ->
        assertEquals(2025, stan().tabela.rok)
    }

    @Test fun `kategoria z jedną opłatą zaczyna zwinięta, a przycisk zwija i rozwija wszystkie`() {
        historia.value = StanHistorii.Jest(Historia(Dane(
            listOf(Kategoria(1, "A", 1, 1), Kategoria(2, "B", 2, 2)), listOf(oplata(1, "a", 1), oplata(2, "b", 1), oplata(3, "c", 2)),
            rachunki = listOf(rachunek(1, 1, "2026-01", 1), rachunek(2, 2, "2026-01", 1), rachunek(3, 3, "2026-01", 1)),
        )))
        zVm { vm, stan ->
            assertEquals(setOf(2L), stan().zwiniete)
            vm.przestawWszystkie(); assertEquals(setOf(1L, 2L), stan().zwiniete)
            vm.przestawWszystkie(); assertEquals(emptySet<Long>(), stan().zwiniete)
            vm.przestaw(1); assertEquals(setOf(1L), stan().zwiniete)
        }
    }

    @Test fun `drugie dotknięcie miesiąca zdejmuje wyróżnienie`() = zVm { vm, stan ->
        vm.wyroznij(3); assertEquals(3, stan().miesiac)
        vm.wyroznij(3); assertEquals(null, stan().miesiac)
    }

    @Test fun `kredyt jest na początku wyłączony, a potem decyduje właściciel`() {
        historia.value = StanHistorii.Jest(Historia(Dane(
            listOf(Kategoria(1, "Mieszkanie", 1, 1), Kategoria(2, "Kredyty i raty", 2, 2)), listOf(oplata(1, "a", 1), oplata(2, "b", 2)),
            rachunki = listOf(rachunek(1, 1, "2026-01", 100), rachunek(2, 2, "2026-01", 9_000)),
        )))
        zVm { vm, stan ->
            assertEquals(setOf(2L), stan().pominiete); assertEquals(100L, stan().porownanie.ten[0])
            vm.wliczKategorie(2, true); assertEquals(emptySet<Long>(), stan().pominiete); assertEquals(9_100L, stan().porownanie.ten[0])
            vm.wliczKategorie(1, false); assertEquals(9_000L, stan().porownanie.ten[0])
        }
    }

    @Test fun `pusto i błąd to osobne stany`() = runTest {
        for ((h, oczekiwany) in listOf(StanHistorii.Pusto to StanRoku.Pusto, StanHistorii.Blad to StanRoku.Blad)) {
            historia.value = h
            assertEquals(oczekiwany, RokViewModel(historia, SavedStateHandle(), pominiete) {}.stan.first { it != StanRoku.Ladowanie })
        }
    }
}
