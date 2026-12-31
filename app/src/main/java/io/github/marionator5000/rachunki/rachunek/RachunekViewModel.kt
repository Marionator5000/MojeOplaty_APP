package io.github.marionator5000.rachunki.rachunek

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.marionator5000.rachunki.dane.Oplata
import io.github.marionator5000.rachunki.dane.Rachunek
import io.github.marionator5000.rachunki.obliczenia.StanHistorii
import io.github.marionator5000.rachunki.obliczenia.Szczegoly
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface StanRachunku {
    data object Ladowanie : StanRachunku

    /** Rachunek zniknął, na przykład po wczytaniu innej kopii. */
    data object NieMa : StanRachunku
    data class Wybor(val oplata: Oplata, val rachunki: List<Rachunek>) : StanRachunku
    data class Jest(val szczegoly: Szczegoly) : StanRachunku
}

/** [id] jest puste, gdy wskazano tylko miesiąc w tabeli. Jeśli jest w nim kilka rachunków, trzeba wybrać. */
class RachunekViewModel(historia: Flow<StanHistorii>, oplata: Long, miesiac: String, id: Long?) : ViewModel() {
    val stan: StateFlow<StanRachunku> = historia.map { h ->
        when (h) {
            StanHistorii.Ladowanie -> StanRachunku.Ladowanie
            StanHistorii.Pusto, StanHistorii.Blad -> StanRachunku.NieMa
            is StanHistorii.Jest -> {
                val wMiesiacu = h.historia.rachunki(oplata).filter { it.miesiac == miesiac }
                val wybrany = id ?: wMiesiacu.singleOrNull()?.id
                when {
                    wybrany != null -> h.historia.szczegoly(wybrany)?.let(StanRachunku::Jest) ?: StanRachunku.NieMa
                    wMiesiacu.isEmpty() -> StanRachunku.NieMa
                    else -> StanRachunku.Wybor(h.historia.dane.oplaty.first { it.id == oplata }, wMiesiacu)
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StanRachunku.Ladowanie)
}
