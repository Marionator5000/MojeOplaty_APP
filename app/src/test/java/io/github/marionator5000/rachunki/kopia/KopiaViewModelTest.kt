package io.github.marionator5000.rachunki.kopia

import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import io.github.marionator5000.rachunki.dane.BazaOplat
import io.github.marionator5000.rachunki.dane.DaneRepozytorium
import io.github.marionator5000.rachunki.dane.PRZYKLAD
import io.github.marionator5000.rachunki.logi.DziennikDoTestow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class KopiaViewModelTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val baza = Room.inMemoryDatabaseBuilder<BazaOplat>(context).setDriver(AndroidSQLiteDriver()).build()
    private val repo = DaneRepozytorium(baza) {}
    private val serwer = SztucznyDysk()
    private val zgoda = SztucznaZgoda(serwer)
    private val dziennik = DziennikDoTestow()
    private val pamiec = object : PamiecKopii {
        override val zapis = MutableStateFlow(ZapisKopii())
        override suspend fun zmien(jak: (ZapisKopii) -> ZapisKopii) = zapis.update(jak)
    }
    private val plan = object : PlanKopii { override fun zaPiecMinut() = Unit; override fun jesliNieMa() = Unit }
    private val okno = PendingIntent.getActivity(context, 0, Intent("zgoda"), PendingIntent.FLAG_IMMUTABLE)
    private val kopia = KopiaRepozytorium(repo, Dysk(zgoda, KlientDysku(serwer.adres, tylkoHttps = false), "f", "moje-oplaty"), pamiec, plan, "0.003", dziennik)

    @Before fun start() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun stop() { Dispatchers.resetMain(); serwer.close(); baza.close() }

    private fun vm() = KopiaViewModel(kopia, zgoda, pamiec.zapis, CoroutineScope(Dispatchers.Default), dziennik)
    private fun KopiaViewModel.czekaj(warunek: (StanPaneluKopii) -> Boolean) = runBlocking { withTimeout(5_000) { stan.first(warunek) } }

    @Test fun `pierwsze połączenie prowadzi przez okno zgody`() {
        zgoda.wynik = WynikZgody.PotrzebnaZgoda(okno)
        val vm = vm()
        vm.polacz()
        assertEquals(okno, vm.czekaj { it.okno != null }.okno)
        vm.oknoPokazane()
        assertFalse(vm.czekaj { it.okno == null }.zapis!!.polaczono)
        zgoda.wynik = null
        zgoda.poOknie = WynikZgody.Token(serwer.token)
        vm.poOknie(Intent())
        val stan = vm.czekaj { it.lista is ListaKopii.Sa }
        assertTrue(stan.zapis!!.polaczono)
        assertEquals("osoba@example.com", stan.konto)
        assertEquals(emptyList<KopiaNaDysku>(), (stan.lista as ListaKopii.Sa).kopie)
    }

    @Test fun `rezygnacja zostawia niepołączone i nie jest błędem`() {
        val vm = vm()
        vm.poOknie(null)
        val stan = vm.czekaj { it.polaczenie != null }
        assertEquals(WynikPolaczenia.REZYGNACJA, stan.polaczenie)
        assertFalse(stan.zapis!!.polaczono)
        assertTrue("kod trafia do logu", dziennik.wpisy.any { "ApiException 16" in it })
    }

    @Test fun `brak usług Google jest nazwany`() {
        zgoda.wynik = WynikZgody.Niedostepna("ApiException 10")
        val vm = vm()
        vm.polacz()
        assertEquals(WynikPolaczenia.NIEDOSTEPNE, vm.czekaj { it.polaczenie != null }.polaczenie)
    }

    @Test fun `po ręcznej kopii otwarta lista się odświeża`() {
        runBlocking { repo.podmien(PRZYKLAD); pamiec.zmien { it.copy(polaczono = true) } }
        val vm = vm()
        vm.pokazListe()
        vm.czekaj { it.lista is ListaKopii.Sa }
        vm.zrobKopie()
        val stan = vm.czekaj { (it.lista as? ListaKopii.Sa)?.kopie?.size == 1 }
        assertTrue(stan.wlasnieZapisana)
        assertEquals(5, (stan.lista as ListaKopii.Sa).kopie.single().rachunkow)
    }

    @Test fun `wygasła zgoda przy ręcznej kopii od razu otwiera okno`() {
        runBlocking { repo.podmien(PRZYKLAD); pamiec.zmien { it.copy(polaczono = true) } }
        zgoda.wynik = WynikZgody.PotrzebnaZgoda(okno)
        val vm = vm()
        vm.zrobKopie()
        val stan = vm.czekaj { it.okno != null && it.zapis?.blad != null }
        assertEquals(BLAD_BRAK_ZGODY, stan.zapis!!.blad)
        zgoda.wynik = null
        zgoda.poOknie = WynikZgody.Token(serwer.token)
        vm.poOknie(Intent())
        assertNull(vm.czekaj { it.lista is ListaKopii.Sa }.zapis!!.blad)
    }

    @Test fun `pierwsze połączenie od razu zapisuje dane, które nie mają kopii`() {
        runBlocking { repo.podmien(PRZYKLAD); kopia.poZmianie() }
        zgoda.poOknie = WynikZgody.Token(serwer.token)
        val vm = vm()
        vm.poOknie(Intent())
        assertNull(vm.czekaj { it.wlasnieZapisana }.zapis!!.bezKopiiOd)
        assertEquals(1, serwer.kopie().size)
    }

    @Test fun `połączenie po ponownej instalacji niczego nie wysyła`() {
        serwer.dodaj("moje-oplaty-2026-12-30-1200.json")
        zgoda.poOknie = WynikZgody.Token(serwer.token)
        val vm = vm()
        vm.poOknie(Intent())
        assertEquals(1, (vm.czekaj { it.lista is ListaKopii.Sa }.lista as ListaKopii.Sa).kopie.size)
        assertFalse(serwer.zapytania.any { it.startsWith("POST") || it.startsWith("DELETE") })
    }

    @Test fun `adres konta nie trafia do logu`() {
        zgoda.poOknie = WynikZgody.Token(serwer.token)
        val vm = vm()
        vm.poOknie(Intent())
        vm.czekaj { it.konto != null }
        assertFalse(dziennik.wpisy.toString(), "example.com" in dziennik.wpisy.toString())
    }
}
