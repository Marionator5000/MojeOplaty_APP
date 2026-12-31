package io.github.marionator5000.rachunki.dane

import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.RoomDatabase
import kotlinx.coroutines.flow.Flow

data class SumaRoku(val rok: Int, val suma: Long, val rachunkow: Int)

@Dao
interface DaneDao {
    @Query("SELECT * FROM kategoria ORDER BY id") suspend fun kategorie(): List<Kategoria>
    @Query("SELECT * FROM oplata ORDER BY id") suspend fun oplaty(): List<Oplata>
    @Query("SELECT * FROM kwota_oplaty ORDER BY id") suspend fun kwotyOplat(): List<KwotaOplaty>
    @Query("SELECT * FROM rachunek ORDER BY id") suspend fun rachunki(): List<Rachunek>
    @Query("SELECT * FROM zuzycie ORDER BY rachunek") suspend fun zuzycia(): List<Zuzycie>
    @Query("SELECT * FROM odczyt_wody ORDER BY rachunek") suspend fun odczytyWody(): List<OdczytWody>
    @Query("SELECT * FROM pozycja ORDER BY id") suspend fun pozycje(): List<Pozycja>

    @Insert suspend fun dodajKategorie(wiersze: List<Kategoria>)
    @Insert suspend fun dodajOplaty(wiersze: List<Oplata>)
    @Insert suspend fun dodajKwotyOplat(wiersze: List<KwotaOplaty>)
    @Insert suspend fun dodajRachunki(wiersze: List<Rachunek>)
    @Insert suspend fun dodajZuzycia(wiersze: List<Zuzycie>)
    @Insert suspend fun dodajOdczytyWody(wiersze: List<OdczytWody>)
    @Insert suspend fun dodajPozycje(wiersze: List<Pozycja>)

    // Usunięcie rachunku usuwa jego zużycie, odczyty i pozycje, a usunięcie opłaty jej stałe kwoty.
    @Query("DELETE FROM rachunek") suspend fun usunRachunki()
    @Query("DELETE FROM oplata") suspend fun usunOplaty()
    @Query("DELETE FROM kategoria") suspend fun usunKategorie()

    @Query("SELECT CAST(substr(miesiac, 1, 4) AS INTEGER) AS rok, SUM(kwota) AS suma, COUNT(*) AS rachunkow FROM rachunek GROUP BY rok ORDER BY rok")
    fun sumyLat(): Flow<List<SumaRoku>>
}

@Database(
    entities = [Kategoria::class, Oplata::class, KwotaOplaty::class, Rachunek::class, Zuzycie::class, OdczytWody::class, Pozycja::class],
    version = 1,
)
abstract class BazaOplat : RoomDatabase() {
    abstract fun dane(): DaneDao
}
