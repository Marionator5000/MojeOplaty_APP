package io.github.marionator5000.rachunki.logi

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class LogiViewModelTest {
    @get:Rule val folder = TemporaryFolder()
    private val watek = StandardTestDispatcher()
    private val pliki by lazy { PlikiLogow(folder.root) }

    private inner class Atrapa : MagazynLogow {
        var psuje = false
        override fun wpisy() = if (psuje) throw IOException("dysk") else podzielNaWpisy(pliki.wczytaj())
        override fun doSchowka() = if (psuje) throw IOException("dysk") else pliki.najnowsze(100)
        override fun doPliku(): File = folder.newFile()
        override fun odlozDoKosza() = pliki.odlozDoKosza()
        override fun przywrocZKosza() = pliki.przywrocZKosza()
        override fun oproznijKosz() = pliki.oproznijKosz()
    }

    private val magazyn = Atrapa()

    @Before fun start() = Dispatchers.setMain(watek)
    @After fun stop() = Dispatchers.resetMain()

    private fun test(praca: suspend TestScope.() -> Unit) = runTest(watek) { praca() }
    private fun vm(zapisany: SavedStateHandle = SavedStateHandle()) = LogiViewModel(magazyn, zapisany, watek)

    private fun przykladowe() {
        pliki.dopisz("2026-12-31 10:00:00.000 INFO start pierwszy\n")
        pliki.dopisz("2026-12-31 10:00:01.000 WARN sieć drugi\n")
        pliki.dopisz("2026-12-31 10:00:02.000 ERROR baza trzeci\njava.lang.Error\n\tat a.b(C.kt:1)\n")
    }

    @Test fun `najnowszy wpis jest pierwszy`() = test {
        przykladowe()
        val vm = vm()
        advanceUntilIdle()
        assertEquals(listOf(Poziom.ERROR, Poziom.WARN, Poziom.INFO), vm.stan.value.wpisy.map { it.poziom })
        assertFalse(vm.stan.value.ladowanie)
    }

    @Test fun `filtr błędów zostawia błąd ze śladem i przeżywa zabicie procesu`() = test {
        przykladowe()
        val zapisany = SavedStateHandle()
        val vm = vm(zapisany)
        advanceUntilIdle()
        vm.ustawFiltr(Filtr.BLEDY)
        assertEquals(1, vm.stan.value.wpisy.size)
        assertTrue(vm.stan.value.wpisy[0].tekst.contains("C.kt:1"))
        val poPowrocie = vm(zapisany)
        advanceUntilIdle()
        assertEquals(Filtr.BLEDY, poPowrocie.stan.value.filtr)
        assertEquals(1, poPowrocie.stan.value.wpisy.size)
    }

    @Test fun `wyczyszczenie można cofnąć`() = test {
        przykladowe()
        val vm = vm()
        advanceUntilIdle()
        vm.wyczysc()
        runCurrent()
        assertTrue(vm.stan.value.moznaCofnac)
        assertTrue(vm.stan.value.wpisy.isEmpty())
        vm.cofnij()
        advanceUntilIdle()
        assertEquals(3, vm.stan.value.wpisy.size)
        assertFalse(vm.stan.value.moznaCofnac)
    }

    @Test fun `po sześciu sekundach nie ma już czego cofać`() = test {
        przykladowe()
        val vm = vm()
        advanceUntilIdle()
        vm.wyczysc()
        advanceTimeBy(LogiViewModel.CZAS_NA_COFNIECIE_MS + 1)
        runCurrent()
        assertFalse(vm.stan.value.moznaCofnac)
        vm.cofnij()
        advanceUntilIdle()
        assertTrue(vm.stan.value.wpisy.isEmpty())
        assertEquals("", pliki.wczytaj())
    }

    @Test fun `błąd dysku jest widoczny, a nie zamyka aplikacji`() = test {
        magazyn.psuje = true
        val vm = vm()
        advanceUntilIdle()
        assertTrue(vm.stan.value.blad)
        assertNull(vm.doSchowka())
        magazyn.psuje = false
        vm.odswiez()
        advanceUntilIdle()
        assertFalse(vm.stan.value.blad)
    }

    @Test fun `pusty dziennik to pusta lista`() = test {
        val vm = vm()
        advanceUntilIdle()
        assertEquals(StanLogow(ladowanie = false), vm.stan.value)
    }
}
