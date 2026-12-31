package io.github.marionator5000.rachunki.kopia

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.marionator5000.rachunki.dane.DaneRepozytorium
import io.github.marionator5000.rachunki.dane.podsumuj
import io.github.marionator5000.rachunki.logi.Dziennik
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.InputStream
import java.time.OffsetDateTime

/** [zgodna]: suma w bazie równa się sumie w pliku. */
data class SumaPoWczytaniu(val rok: Int, val suma: Long, val zgodna: Boolean)

sealed interface StanWczytywania {
    data object Czytanie : StanWczytywania
    data class ZlyPlik(val powod: PowodOdrzucenia) : StanWczytywania
    data object BladOdczytu : StanWczytywania
    data class DoPotwierdzenia(val utworzono: OffsetDateTime, val wPliku: Int, val teraz: Int) : StanWczytywania
    data object Zapisywanie : StanWczytywania
    data class Gotowe(val rachunkow: Int, val lata: List<SumaPoWczytaniu>, val zArkuszem: Boolean) : StanWczytywania
    data object Nieudane : StanWczytywania
    data object Przywrocone : StanWczytywania
}

/** [zakres] żyje tak długo jak aplikacja: wyjście z ekranu nie przerywa rozpoczętej podmiany. */
class WczytywanieViewModel(
    private val wczytywanie: Wczytywanie,
    private val repo: DaneRepozytorium,
    private val zakres: CoroutineScope,
    private val dziennik: Dziennik,
    private val otworz: suspend () -> InputStream,
) : ViewModel() {
    private val _stan = MutableStateFlow<StanWczytywania>(StanWczytywania.Czytanie)
    val stan: StateFlow<StanWczytywania> = _stan.asStateFlow()
    private var kopia: WynikOdczytu.Dobra? = null

    init {
        czytaj()
    }

    fun czytaj() {
        _stan.value = StanWczytywania.Czytanie
        viewModelScope.launch {
            _stan.value = try {
                when (val wynik = wczytywanie.sprawdz(otworz)) {
                    is WynikOdczytu.Zla -> StanWczytywania.ZlyPlik(wynik.powod)
                    is WynikOdczytu.Dobra -> {
                        kopia = wynik
                        StanWczytywania.DoPotwierdzenia(wynik.utworzono, wynik.dane.rachunki.size, repo.podsumowanie.first().rachunkow)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Dostawca pliku może rzucić cokolwiek, a treść błędu bywa ścieżką z nazwą pliku.
                dziennik.ostrzez(MODUL, "nie odczytano pliku: ${e.javaClass.simpleName}")
                StanWczytywania.BladOdczytu
            }
        }
    }

    fun zastosuj() {
        val wybrana = kopia ?: return
        if (_stan.value !is StanWczytywania.DoPotwierdzenia) return
        _stan.value = StanWczytywania.Zapisywanie
        wTle {
            wczytywanie.zastosuj(wybrana)
            val wPliku = wybrana.dane.podsumuj()
            val wBazie = repo.podsumowanie.first()
            val lata = (wPliku.sumyLat.keys + wBazie.sumyLat.keys).sorted().map { rok ->
                val suma = wBazie.sumyLat[rok]
                SumaPoWczytaniu(rok, suma ?: 0, suma == wPliku.sumyLat[rok])
            }
            StanWczytywania.Gotowe(wBazie.rachunkow, lata, wybrana.zArkuszem)
        }
    }

    fun wrocDoPoprzednich() {
        if (_stan.value !is StanWczytywania.Gotowe) return
        _stan.value = StanWczytywania.Zapisywanie
        wTle { if (wczytywanie.wrocDoPoprzednich()) StanWczytywania.Przywrocone else StanWczytywania.Nieudane }
    }

    private fun wTle(praca: suspend () -> StanWczytywania) {
        zakres.launch {
            _stan.value = try {
                praca()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                dziennik.blad(MODUL, "podmiana danych nieudana, zostały poprzednie", e)
                StanWczytywania.Nieudane
            }
        }
    }

    private companion object {
        const val MODUL = "kopia"
    }
}
