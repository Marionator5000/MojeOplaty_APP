package io.github.marionator5000.rachunki.ustawienia

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.marionator5000.rachunki.aktualizacje.AktualizacjeRepozytorium
import io.github.marionator5000.rachunki.aktualizacje.StanAktualizacji
import io.github.marionator5000.rachunki.wyglad.Motyw
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StanUstawien(val motyw: Motyw? = null, val aktualizacja: StanAktualizacji = StanAktualizacji.Nieznany)

/** [zakres] żyje tak długo jak aplikacja: wyjście z ekranu nie przerywa pobierania. */
class UstawieniaViewModel(
    private val ustawienia: UstawieniaRepozytorium,
    private val aktualizacje: AktualizacjeRepozytorium,
    private val zakres: CoroutineScope,
) : ViewModel() {
    val stan: StateFlow<StanUstawien> = combine(ustawienia.motyw, aktualizacje.stan, ::StanUstawien)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StanUstawien())

    fun ustawMotyw(motyw: Motyw) {
        viewModelScope.launch { ustawienia.ustawMotyw(motyw) }
    }

    fun sprawdzAktualizacje() {
        zakres.launch { aktualizacje.sprawdz(recznie = true) }
    }

    fun zainstaluj() {
        zakres.launch { aktualizacje.pobierzIZainstaluj() }
    }
}
