package io.github.marionator5000.rachunki.analiza

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.marionator5000.rachunki.obliczenia.AnalizaZuzycia
import io.github.marionator5000.rachunki.obliczenia.GrupaWyboru
import io.github.marionator5000.rachunki.obliczenia.Historia
import io.github.marionator5000.rachunki.obliczenia.RodzajOplaty
import io.github.marionator5000.rachunki.obliczenia.SkladnikZmiany
import io.github.marionator5000.rachunki.obliczenia.StanHistorii
import io.github.marionator5000.rachunki.obliczenia.Zakres
import io.github.marionator5000.rachunki.obliczenia.ZmianaKwoty
import io.github.marionator5000.rachunki.obliczenia.analizaZuzycia
import io.github.marionator5000.rachunki.obliczenia.przyczynyRoku
import io.github.marionator5000.rachunki.obliczenia.sredniaMiesieczna
import io.github.marionator5000.rachunki.obliczenia.wyborAnalizy
import io.github.marionator5000.rachunki.obliczenia.zmianyKwoty
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

sealed interface StanAnalizy {
    data object Ladowanie : StanAnalizy
    data object Pusto : StanAnalizy
    data object Blad : StanAnalizy

    /** [koszty] i [miesiace] odpowiadają [lata]. [zuzycie] i [przyczyny] mają tylko opłaty z pozycjami. */
    data class Jest(
        val grupy: List<GrupaWyboru>, val wybor: Zakres, val nazwa: String, val jednostka: String, val rodzaj: RodzajOplaty,
        val rok: Int, val lata: List<Int>, val koszty: List<Long>, val miesiace: List<List<Long?>>, val zmiana: Long?, val srednio: Long,
        val zuzycie: AnalizaZuzycia?, val przyczyny: List<SkladnikZmiany>?, val zmiany: List<ZmianaKwoty>,
    ) : StanAnalizy
}

class AnalizaViewModel(historia: Flow<StanHistorii>, private val zapis: SavedStateHandle, tlo: CoroutineDispatcher = Dispatchers.Default) : ViewModel() {
    private val rok = zapis.getStateFlow<Int?>(ROK, null)
    private val oplata = zapis.getStateFlow<Long?>(OPLATA, null)
    private val kategoria = zapis.getStateFlow<Long?>(KATEGORIA, null)

    val stan: StateFlow<StanAnalizy> = combine(historia, rok, oplata, kategoria) { h, r, o, k ->
        when (h) {
            StanHistorii.Ladowanie -> StanAnalizy.Ladowanie
            StanHistorii.Pusto -> StanAnalizy.Pusto
            StanHistorii.Blad -> StanAnalizy.Blad
            is StanHistorii.Jest -> przelicz(h.historia, r, o, k)
        }
    }.flowOn(tlo).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StanAnalizy.Ladowanie)

    private fun przelicz(h: Historia, r: Int?, o: Long?, k: Long?): StanAnalizy.Jest {
        val grupy = h.wyborAnalizy()
        val oplaty = grupy.flatMap { it.oplaty }
        val grupa = grupy.find { it.kategoria.id == k && it.zRazem }
        // Prąd ma najwięcej do pokazania, więc od niego zaczynamy.
        val wybrana = oplaty.find { it.id == o } ?: oplaty.find { h.rodzaj(it.id) == RodzajOplaty.PRAD } ?: oplaty.first()
        val zakres = if (grupa != null) Zakres.Kategoria(grupa.kategoria.id) else Zakres.Oplata(wybrana.id)
        val rok = r?.takeIf { it in h.lata } ?: h.lata.last()
        val rodzaj = if (grupa != null) RodzajOplaty.ZWYKLA else h.rodzaj(wybrana.id)
        val zPozycjami = rodzaj != RodzajOplaty.ZWYKLA
        return StanAnalizy.Jest(
            grupy, zakres, grupa?.kategoria?.nazwa ?: wybrana.nazwa, wybrana.jednostka.orEmpty(), rodzaj, rok, h.lata,
            h.lata.map { h.kwota(zakres, it) }, h.lata.map { h.miesiace(zakres, it) }, h.zmiana(zakres, rok), h.sredniaMiesieczna(zakres, rok),
            if (zPozycjami) h.analizaZuzycia(wybrana.id) else null, if (zPozycjami) h.przyczynyRoku(wybrana.id, rok) else null,
            if (grupa == null && !zPozycjami) zmianyKwoty(h.rachunki(wybrana.id)) else emptyList(),
        )
    }

    fun wybierz(zakres: Zakres) {
        zapis[OPLATA] = (zakres as? Zakres.Oplata)?.id
        zapis[KATEGORIA] = (zakres as? Zakres.Kategoria)?.id
    }

    fun zmienRok(o: Int) {
        val s = stan.value as? StanAnalizy.Jest ?: return
        zapis[ROK] = (s.rok + o).coerceIn(s.lata.first(), s.lata.last())
    }

    private companion object {
        const val ROK = "rok"
        const val OPLATA = "oplata"
        const val KATEGORIA = "kategoria"
    }
}
