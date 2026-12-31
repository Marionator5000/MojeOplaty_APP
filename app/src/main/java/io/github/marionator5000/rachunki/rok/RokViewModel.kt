package io.github.marionator5000.rachunki.rok

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.marionator5000.rachunki.obliczenia.StanHistorii
import io.github.marionator5000.rachunki.obliczenia.TabelaRoku
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

sealed interface StanRoku {
    data object Ladowanie : StanRoku
    data object Pusto : StanRoku
    data object Blad : StanRoku

    /** [zwiniete] to identyfikatory kategorii, a [miesiac] (1–12) wyróżniona kolumna. */
    data class Jest(val tabela: TabelaRoku, val lata: List<Int>, val zwiniete: Set<Long>, val miesiac: Int?) : StanRoku
}

class RokViewModel(historia: Flow<StanHistorii>, private val zapis: SavedStateHandle) : ViewModel() {
    private val rok = zapis.getStateFlow<Int?>(ROK, null)
    private val miesiac = zapis.getStateFlow<Int?>(MIESIAC, null)

    /** Kategorie przestawione ręcznie, inaczej niż wynika z reguły „jedna opłata jest zwinięta”. */
    private val przestawione = zapis.getStateFlow(PRZESTAWIONE, longArrayOf())

    val stan: StateFlow<StanRoku> = combine(historia, rok, miesiac, przestawione) { h, r, m, p ->
        when (h) {
            StanHistorii.Ladowanie -> StanRoku.Ladowanie
            StanHistorii.Pusto -> StanRoku.Pusto
            StanHistorii.Blad -> StanRoku.Blad
            is StanHistorii.Jest -> {
                val lata = h.historia.lata
                // Bez wyboru pokazujemy ostatni rok z rachunkami, a nie pusty nowy rok.
                val tabela = h.historia.tabela(r?.takeIf { it in lata } ?: lata.last())
                val zwiniete = tabela.kategorie.filter { (it.oplaty.size == 1) != (it.kategoria.id in p) }.map { it.kategoria.id }.toSet()
                StanRoku.Jest(tabela, lata, zwiniete, m)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StanRoku.Ladowanie)

    private val obecny get() = stan.value as? StanRoku.Jest

    fun zmienRok(o: Int) {
        val s = obecny ?: return
        zapis[ROK] = (s.tabela.rok + o).coerceIn(s.lata.first(), s.lata.last())
    }

    fun wyroznij(m: Int) {
        zapis[MIESIAC] = m.takeIf { it != miesiac.value }
    }

    fun przestaw(kategoria: Long) {
        val p = przestawione.value.toSet()
        zapis[PRZESTAWIONE] = (if (kategoria in p) p - kategoria else p + kategoria).toLongArray()
    }

    /** Zwija wszystkie, a gdy wszystkie są zwinięte, rozwija wszystkie. */
    fun przestawWszystkie() {
        val s = obecny ?: return
        val zwin = s.zwiniete.size < s.tabela.kategorie.size
        zapis[PRZESTAWIONE] = s.tabela.kategorie.filter { (it.oplaty.size == 1) != zwin }.map { it.kategoria.id }.toLongArray()
    }

    private companion object {
        const val ROK = "rok"
        const val MIESIAC = "miesiac"
        const val PRZESTAWIONE = "przestawione"
    }
}
