package io.github.marionator5000.rachunki.ustawienia

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.marionator5000.rachunki.wyglad.Motyw
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class UstawieniaRepozytoriumTest {
    @get:Rule val folder = TemporaryFolder()
    private val plik by lazy { File(folder.root, "u.preferences_pb") }

    /** Otwiera plik, wykonuje [praca] i zamyka, tak jak osobne uruchomienie aplikacji. */
    private fun uruchom(praca: suspend (UstawieniaRepozytorium, DataStore<Preferences>) -> Unit) = runBlocking {
        val zadanie = Job()
        val magazyn = PreferenceDataStoreFactory.create(
            ReplaceFileCorruptionHandler { emptyPreferences() }, scope = CoroutineScope(Dispatchers.IO + zadanie),
        ) { plik }
        praca(UstawieniaRepozytorium(magazyn), magazyn)
        zadanie.cancelAndJoin()
    }

    @Test fun `pusty wybór kategorii to co innego niż brak wyboru`() {
        uruchom { u, _ -> assertNull(u.pominieteKategorie.first()); u.ustawPominieteKategorie(setOf(3, 7)) }
        uruchom { u, _ -> assertEquals(setOf(3L, 7L), u.pominieteKategorie.first()); u.ustawPominieteKategorie(emptySet()) }
        uruchom { u, _ -> assertEquals(emptySet<Long>(), u.pominieteKategorie.first()) }
    }

    @Test fun `na początku motyw jest jak w tablecie, a sprawdzenia nie było`() = uruchom { u, _ ->
        assertEquals(Motyw.SYSTEM, u.motyw.first())
        assertNull(u.ostatnieSprawdzenie())
    }

    @Test fun `ustawienia przeżywają ponowne uruchomienie`() {
        uruchom { u, _ -> u.ustawMotyw(Motyw.NOC); u.zapiszSprawdzenie(123L) }
        uruchom { u, _ ->
            assertEquals(Motyw.NOC, u.motyw.first())
            assertEquals(123L, u.ostatnieSprawdzenie())
        }
    }

    @Test fun `nieznany motyw daje domyślny`() = uruchom { u, magazyn ->
        magazyn.edit { it[stringPreferencesKey("motyw")] = "TECZOWY" }
        assertEquals(Motyw.SYSTEM, u.motyw.first())
    }

    @Test fun `uszkodzony plik nie zatrzymuje aplikacji`() {
        plik.writeBytes(ByteArray(100) { 0x7F })
        uruchom { u, _ -> assertEquals(Motyw.SYSTEM, u.motyw.first()) }
    }

    @Test fun `pamięta poprzednią wersję`() = uruchom { u, _ ->
        assertNull(u.zapamietajWersje(1))
        assertEquals(1, u.zapamietajWersje(1))
        assertEquals(1, u.zapamietajWersje(2))
        assertEquals(2, u.zapamietajWersje(2))
    }
}
