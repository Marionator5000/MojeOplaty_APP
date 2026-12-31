package io.github.marionator5000.rachunki.dane

import androidx.room3.withReadTransaction
import androidx.room3.withWriteTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** [sumyLat] w groszach, rosnąco według roku. */
data class Podsumowanie(val rachunkow: Int, val sumyLat: Map<Int, Long>)

fun Dane.podsumuj() = Podsumowanie(
    rachunki.size, rachunki.groupBy { it.miesiac.take(4).toInt() }.toSortedMap().mapValues { (_, r) -> r.sumOf { it.kwota } },
)

sealed interface StanDanych {
    data object Ladowanie : StanDanych
    data object Pusto : StanDanych
    data class Sa(val podsumowanie: Podsumowanie) : StanDanych
    data object Blad : StanDanych
}

/** [poZmianie] rusza po każdej udanej zmianie danych. */
class DaneRepozytorium(private val baza: BazaOplat, private val poZmianie: () -> Unit) {
    private val dao = baza.dane()

    val podsumowanie: Flow<Podsumowanie> = dao.sumyLat().map { lata ->
        Podsumowanie(lata.sumOf { it.rachunkow }, lata.associate { it.rok to it.suma })
    }

    /** Całość po każdej zmianie w dowolnej tabeli. */
    val dane: Flow<Dane> = baza.invalidationTracker
        .createFlow("kategoria", "oplata", "kwota_oplaty", "rachunek", "zuzycie", "odczyt_wody", "pozycja").map { wszystko() }

    /** Jedna transakcja, żeby kopia nie złapała zmiany w połowie. */
    suspend fun wszystko(): Dane = baza.withReadTransaction {
        Dane(dao.kategorie(), dao.oplaty(), dao.kwotyOplat(), dao.rachunki(), dao.zuzycia(), dao.odczytyWody(), dao.pozycje())
    }

    /** Zastępuje wszystkie dane albo, przy jakimkolwiek błędzie, nie zmienia nic. */
    suspend fun podmien(dane: Dane) {
        baza.withWriteTransaction {
            dao.usunRachunki()
            dao.usunOplaty()
            dao.usunKategorie()
            dao.dodajKategorie(dane.kategorie)
            dao.dodajOplaty(dane.oplaty)
            dao.dodajKwotyOplat(dane.kwotyOplat)
            dao.dodajRachunki(dane.rachunki)
            dao.dodajZuzycia(dane.zuzycia)
            dao.dodajOdczytyWody(dane.odczytyWody)
            dao.dodajPozycje(dane.pozycje)
        }
        poZmianie()
    }
}
