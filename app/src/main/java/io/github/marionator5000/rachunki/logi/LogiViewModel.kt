package io.github.marionator5000.rachunki.logi

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

enum class Filtr(val poziomy: Set<Poziom>) {
    WSZYSTKO(Poziom.entries.toSet()),
    OSTRZEZENIA(setOf(Poziom.WARN, Poziom.ERROR)),
    BLEDY(setOf(Poziom.ERROR)),
}

data class StanLogow(
    val ladowanie: Boolean = true,
    /** Od najnowszego. */
    val wpisy: List<Wpis> = emptyList(),
    val filtr: Filtr = Filtr.WSZYSTKO,
    val moznaCofnac: Boolean = false,
    val blad: Boolean = false,
)

/** Operacje na logach, które widzi ekran. W teście zastępuje je atrapa na katalogu tymczasowym. */
interface MagazynLogow {
    fun wpisy(): List<Wpis>
    fun doSchowka(): String
    fun doPliku(): File
    fun odlozDoKosza()
    fun przywrocZKosza()
    fun oproznijKosz()
}

class LogiViewModel(
    private val magazyn: MagazynLogow,
    private val zapisany: SavedStateHandle,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private var wszystkie: List<Wpis> = emptyList()
    private val _stan = MutableStateFlow(StanLogow(filtr = zapisany.get<String>(KLUCZ_FILTRU)?.let(Filtr::valueOf) ?: Filtr.WSZYSTKO))
    val stan: StateFlow<StanLogow> = _stan.asStateFlow()
    private var cofanie: Job? = null

    init {
        odswiez()
    }

    fun odswiez() {
        viewModelScope.launch { wczytaj() }
    }

    fun ustawFiltr(filtr: Filtr) {
        zapisany[KLUCZ_FILTRU] = filtr.name
        _stan.update { it.copy(filtr = filtr, wpisy = wybierz(filtr)) }
    }

    fun wyczysc() {
        cofanie?.cancel()
        cofanie = viewModelScope.launch {
            withContext(io) { magazyn.odlozDoKosza() }
            wczytaj()
            _stan.update { it.copy(moznaCofnac = true) }
            delay(CZAS_NA_COFNIECIE_MS)
            _stan.update { it.copy(moznaCofnac = false) }
            withContext(io) { magazyn.oproznijKosz() }
        }
    }

    fun cofnij() {
        if (!_stan.value.moznaCofnac) return
        cofanie?.cancel()
        _stan.update { it.copy(moznaCofnac = false) }
        viewModelScope.launch {
            withContext(io) { magazyn.przywrocZKosza() }
            wczytaj()
        }
    }

    suspend fun doSchowka(): String? = bezpiecznie { magazyn.doSchowka() }
    suspend fun doPliku(): File? = bezpiecznie { magazyn.doPliku() }

    private suspend fun wczytaj() {
        val nowe = bezpiecznie { magazyn.wpisy().asReversed() } ?: return
        wszystkie = nowe
        _stan.update { it.copy(ladowanie = false, blad = false, wpisy = wybierz(it.filtr)) }
    }

    private suspend fun <T> bezpiecznie(praca: () -> T): T? = try {
        withContext(io) { praca() }
    } catch (_: IOException) {
        _stan.update { it.copy(ladowanie = false, blad = true) }
        null
    }

    private fun wybierz(filtr: Filtr) = if (filtr == Filtr.WSZYSTKO) wszystkie else wszystkie.filter { it.poziom in filtr.poziomy }

    companion object {
        const val CZAS_NA_COFNIECIE_MS = 6_000L
        private const val KLUCZ_FILTRU = "filtr"
    }
}
