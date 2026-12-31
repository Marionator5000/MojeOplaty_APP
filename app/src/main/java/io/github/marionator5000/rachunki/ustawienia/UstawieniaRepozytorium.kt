package io.github.marionator5000.rachunki.ustawienia

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.marionator5000.rachunki.aktualizacje.PamiecSprawdzen
import io.github.marionator5000.rachunki.wyglad.Motyw
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

class UstawieniaRepozytorium(private val magazyn: DataStore<Preferences>) : PamiecSprawdzen {
    // Nieczytelny plik ustawień nie może zatrzymać aplikacji: wracamy do domyślnych.
    private val dane = magazyn.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }

    val motyw: Flow<Motyw> = dane.map { p -> Motyw.entries.find { it.name == p[MOTYW] } ?: Motyw.SYSTEM }.distinctUntilChanged()

    suspend fun ustawMotyw(motyw: Motyw) {
        magazyn.edit { it[MOTYW] = motyw.name }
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

    private companion object {
        val MOTYW = stringPreferencesKey("motyw")
        val SPRAWDZENIE = longPreferencesKey("ostatnie_sprawdzenie")
        val WERSJA = intPreferencesKey("ostatnia_wersja")
    }
}
