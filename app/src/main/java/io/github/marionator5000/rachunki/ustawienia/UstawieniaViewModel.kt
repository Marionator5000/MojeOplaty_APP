package io.github.marionator5000.rachunki.ustawienia

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.marionator5000.rachunki.Kontener
import io.github.marionator5000.rachunki.aktualizacje.StanAktualizacji
import io.github.marionator5000.rachunki.wyglad.Motyw
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StanUstawien(
    val motyw: Motyw? = null,
    val aktualizacja: StanAktualizacji = StanAktualizacji.Nieznany,
    val zapisUdany: Boolean? = null,
)

/** Praca w [Kontener.zakres] trwa także po wyjściu z ekranu. */
class UstawieniaViewModel(private val kontener: Kontener) : ViewModel() {
    private val zapisUdany = MutableStateFlow<Boolean?>(null)

    val stan: StateFlow<StanUstawien> = combine(kontener.ustawienia.motyw, kontener.aktualizacje.stan, zapisUdany, ::StanUstawien)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StanUstawien())

    fun ustawMotyw(motyw: Motyw) {
        viewModelScope.launch { kontener.ustawienia.ustawMotyw(motyw) }
    }

    fun sprawdzAktualizacje() {
        kontener.zakres.launch { kontener.aktualizacje.sprawdz(recznie = true) }
    }

    fun zainstaluj() {
        kontener.zakres.launch { kontener.aktualizacje.pobierzIZainstaluj() }
    }

    fun zapiszDoPliku(uri: String) {
        zapisUdany.value = null
        kontener.zakres.launch {
            zapisUdany.value = try {
                kontener.wczytywanie.zapiszDo { kontener.otworzDoZapisu(uri) }
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Treść błędu bywa ścieżką z nazwą pliku.
                kontener.dziennik.ostrzez("kopia", "nie zapisano do pliku: ${e.javaClass.simpleName}")
                false
            }
        }
    }
}
