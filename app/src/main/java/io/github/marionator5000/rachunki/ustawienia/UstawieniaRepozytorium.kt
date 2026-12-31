package io.github.marionator5000.rachunki.ustawienia

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import io.github.marionator5000.rachunki.aktualizacje.PamiecSprawdzen
import io.github.marionator5000.rachunki.kopia.PamiecKopii
import io.github.marionator5000.rachunki.kopia.ZapisKopii
import io.github.marionator5000.rachunki.wyglad.Motyw
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

class UstawieniaRepozytorium(private val magazyn: DataStore<Preferences>) : PamiecSprawdzen, PamiecKopii {
    // Nieczytelny plik ustawień nie może zatrzymać aplikacji: wracamy do domyślnych.
    private val dane = magazyn.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }

    val motyw: Flow<Motyw> = dane.map { p -> Motyw.entries.find { it.name == p[MOTYW] } ?: Motyw.SYSTEM }.distinctUntilChanged()

    suspend fun ustawMotyw(motyw: Motyw) {
        magazyn.edit { it[MOTYW] = motyw.name }
    }

    /** Kategorie wyłączone z porównania lat. Null, dopóki właściciel niczego nie wybrał. */
    val pominieteKategorie: Flow<Set<Long>?> = dane.map { p -> p[POMINIETE]?.mapNotNullTo(mutableSetOf()) { it.toLongOrNull() } }.distinctUntilChanged()

    suspend fun ustawPominieteKategorie(kategorie: Set<Long>) {
        magazyn.edit { p -> p[POMINIETE] = kategorie.mapTo(mutableSetOf()) { it.toString() } }
    }

    override suspend fun ostatnieSprawdzenie(): Long? = dane.first()[SPRAWDZENIE]

    override suspend fun zapiszSprawdzenie(ms: Long) {
        magazyn.edit { it[SPRAWDZENIE] = ms }
    }

    /** Zapamiętuje uruchomioną wersję i zwraca poprzednią albo null przy pierwszym starcie. */
    suspend fun zapamietajWersje(kod: Int): Int? {
        val poprzednia = dane.first()[WERSJA]
        if (poprzednia != kod) magazyn.edit { it[WERSJA] = kod }
        return poprzednia
    }

    override val zapis: Flow<ZapisKopii> = dane.map(::zapisKopii).distinctUntilChanged()

    override suspend fun zmien(jak: (ZapisKopii) -> ZapisKopii) {
        magazyn.edit { p ->
            val nowy = jak(zapisKopii(p))
            p[POLACZONO] = nowy.polaczono
            p.ustaw(OSTATNIA_ZMIANA, nowy.ostatniaZmiana)
            p.ustaw(BEZ_KOPII_OD, nowy.bezKopiiOd)
            p.ustaw(OSTATNIA_KOPIA, nowy.ostatniaKopia)
            p.ustaw(BLAD_KOPII, nowy.blad)
        }
    }

    private fun zapisKopii(p: Preferences) =
        ZapisKopii(p[POLACZONO] ?: false, p[OSTATNIA_ZMIANA], p[BEZ_KOPII_OD], p[OSTATNIA_KOPIA], p[BLAD_KOPII])

    private fun <T : Any> MutablePreferences.ustaw(klucz: Preferences.Key<T>, wartosc: T?) {
        if (wartosc == null) remove(klucz) else this[klucz] = wartosc
    }

    private companion object {
        val MOTYW = stringPreferencesKey("motyw")
        val SPRAWDZENIE = longPreferencesKey("ostatnie_sprawdzenie")
        val WERSJA = intPreferencesKey("ostatnia_wersja")
        val POLACZONO = booleanPreferencesKey("kopia_polaczono")
        val OSTATNIA_ZMIANA = longPreferencesKey("ostatnia_zmiana_danych")
        val BEZ_KOPII_OD = longPreferencesKey("bez_kopii_od")
        val OSTATNIA_KOPIA = longPreferencesKey("ostatnia_kopia")
        val POMINIETE = stringSetPreferencesKey("pominiete_kategorie")
        val BLAD_KOPII = stringPreferencesKey("blad_kopii")
    }
}
