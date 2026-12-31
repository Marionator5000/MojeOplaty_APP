package io.github.marionator5000.rachunki.kopia

import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.marionator5000.rachunki.logi.Dziennik
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

sealed interface ListaKopii {
    data object Schowana : ListaKopii
    data object Ladowanie : ListaKopii
    data class Sa(val kopie: List<KopiaNaDysku>) : ListaKopii
    data class Blad(val powod: String) : ListaKopii
}

/** [okno] czeka na pokazanie. [polaczenie] mówi, jak skończyła się ostatnia próba: null, gdy nie było żadnej. */
data class StanPaneluKopii(
    val zapis: ZapisKopii? = null,
    val trwa: Boolean = false,
    val konto: String? = null,
    val lista: ListaKopii = ListaKopii.Schowana,
    val okno: PendingIntent? = null,
    val polaczenie: WynikPolaczenia? = null,
    val wlasnieZapisana: Boolean = false,
)

enum class WynikPolaczenia { REZYGNACJA, NIEDOSTEPNE }

private data class Chwilowe(
    val konto: String? = null, val lista: ListaKopii = ListaKopii.Schowana, val okno: PendingIntent? = null,
    val polaczenie: WynikPolaczenia? = null, val wlasnieZapisana: Boolean = false,
)

/** [zakres] żyje tak długo jak aplikacja: wyjście z ekranu nie przerywa kopii. */
class KopiaViewModel(
    private val kopia: KopiaRepozytorium,
    private val zgoda: ZgodaGoogle,
    private val zapis: Flow<ZapisKopii>,
    private val zakres: CoroutineScope,
    private val dziennik: Dziennik,
) : ViewModel() {
    private val chwilowe = MutableStateFlow(Chwilowe())

    val stan: StateFlow<StanPaneluKopii> = combine(zapis, kopia.trwa, chwilowe) { z, trwa, c ->
        StanPaneluKopii(z, trwa, c.konto, c.lista, c.okno, c.polaczenie, c.wlasnieZapisana)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StanPaneluKopii())

    init {
        viewModelScope.launch { if (zapis.first().polaczono) wczytajKonto() }
    }

    fun polacz() {
        chwilowe.update { it.copy(polaczenie = null) }
        viewModelScope.launch { przyjmij(zgoda.token(), zOkna = false) }
    }

    fun oknoPokazane() = chwilowe.update { it.copy(okno = null) }

    fun poOknie(dane: Intent?) {
        viewModelScope.launch { przyjmij(zgoda.poOknie(dane), zOkna = true) }
    }

    fun zrobKopie() {
        chwilowe.update { it.copy(wlasnieZapisana = false) }
        zakres.launch {
            when (val wynik = kopia.zrobTeraz()) {
                WynikKopii.Zrobiona -> {
                    chwilowe.update { it.copy(wlasnieZapisana = true) }
                    if (chwilowe.value.lista !is ListaKopii.Schowana) wczytajListe()
                }
                is WynikKopii.BrakZgody -> chwilowe.update { it.copy(okno = wynik.okno) }
                // Powód widać w zapisie kopii, a przy pustej bazie przycisk jest wyłączony.
                is WynikKopii.Nieudana, WynikKopii.PustaBaza, WynikKopii.JuzTrwa -> Unit
            }
        }
    }

    fun pokazListe() {
        viewModelScope.launch { wczytajListe() }
    }

    private suspend fun przyjmij(wynik: WynikZgody, zOkna: Boolean) {
        when (wynik) {
            is WynikZgody.Token -> {
                kopia.polaczono()
                dziennik.info(MODUL, "połączono z Dyskiem")
                wczytajKonto()
                wczytajListe()
                // Dane wczytane przed połączeniem nie mają jeszcze kopii, a czekanie na następną zmianę byłoby ryzykiem.
                if (zapis.first().bezKopiiOd != null) zrobKopie()
            }
            is WynikZgody.PotrzebnaZgoda -> chwilowe.update { it.copy(okno = wynik.okno) }
            is WynikZgody.Niedostepna -> {
                dziennik.ostrzez(MODUL, "nie połączono z Dyskiem: ${wynik.powod}")
                chwilowe.update { it.copy(polaczenie = if (zOkna) WynikPolaczenia.REZYGNACJA else WynikPolaczenia.NIEDOSTEPNE) }
            }
        }
    }

    /** Adres jest tylko informacją na ekranie: nie zapisujemy go, a jego brak niczego nie psuje. */
    private suspend fun wczytajKonto() {
        val konto = try { kopia.konto() } catch (_: IOException) { null }
        chwilowe.update { it.copy(konto = konto) }
    }

    private suspend fun wczytajListe() {
        chwilowe.update { it.copy(lista = ListaKopii.Ladowanie) }
        val lista = try {
            ListaKopii.Sa(kopia.lista())
        } catch (e: BrakZgodyGoogle) {
            ListaKopii.Blad(BLAD_BRAK_ZGODY)
        } catch (e: BladDysku) {
            dziennik.ostrzez(MODUL, "lista kopii nieudana: ${e.powod} ${e.message}")
            ListaKopii.Blad(e.powod.name)
        }
        chwilowe.update { it.copy(lista = lista) }
    }

    private companion object {
        const val MODUL = "kopia"
    }
}
