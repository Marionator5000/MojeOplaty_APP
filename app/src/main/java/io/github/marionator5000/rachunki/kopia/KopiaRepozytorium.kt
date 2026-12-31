package io.github.marionator5000.rachunki.kopia

import android.app.PendingIntent
import io.github.marionator5000.rachunki.dane.DaneRepozytorium
import io.github.marionator5000.rachunki.logi.Dziennik
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import java.io.IOException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private const val TYDZIEN_MS = 7 * 24 * 3_600_000L

/**
 * Czasy w milisekundach. [bezKopiiOd] to najstarsza zmiana, której nie ma jeszcze w żadnej kopii.
 * [blad] to nazwa powodu ostatniej nieudanej kopii albo null po udanej.
 */
data class ZapisKopii(
    val polaczono: Boolean = false,
    val ostatniaZmiana: Long? = null,
    val bezKopiiOd: Long? = null,
    val ostatniaKopia: Long? = null,
    val blad: String? = null,
) {
    fun zalegla(teraz: Long) = bezKopiiOd != null && teraz - bezKopiiOd > TYDZIEN_MS
}

interface PamiecKopii {
    val zapis: Flow<ZapisKopii>
    suspend fun zmien(jak: (ZapisKopii) -> ZapisKopii)
}

interface PlanKopii {
    /** Każde wezwanie przesuwa termin, więc seria zmian daje jedną kopię. */
    fun zaPiecMinut()

    /** Nie rusza pracy, która już czeka albo trwa. */
    fun jesliNieMa()
}

sealed interface WynikKopii {
    data object Zrobiona : WynikKopii
    data object PustaBaza : WynikKopii
    data object JuzTrwa : WynikKopii
    data class BrakZgody(val okno: PendingIntent?) : WynikKopii
    data class Nieudana(val powod: PowodBleduDysku) : WynikKopii
}

const val BLAD_BRAK_ZGODY = "BRAK_ZGODY"

class KopiaRepozytorium(
    private val repo: DaneRepozytorium,
    private val dysk: Dysk,
    private val pamiec: PamiecKopii,
    private val plan: PlanKopii,
    private val wersja: String,
    private val dziennik: Dziennik,
    private val teraz: () -> ZonedDateTime = ZonedDateTime::now,
) {
    private val zajete = Mutex()
    private val _trwa = MutableStateFlow(false)
    val trwa: StateFlow<Boolean> = _trwa.asStateFlow()

    suspend fun poZmianie() {
        val chwila = teraz().toInstant().toEpochMilli()
        pamiec.zmien { it.copy(ostatniaZmiana = chwila, bezKopiiOd = it.bezKopiiOd ?: chwila) }
        if (pamiec.zapis.first().polaczono) plan.zaPiecMinut()
    }

    suspend fun poStarcie() {
        val zapis = pamiec.zapis.first()
        if (zapis.polaczono && zapis.bezKopiiOd != null) plan.jesliNieMa()
    }

    suspend fun polaczono() = pamiec.zmien { it.copy(polaczono = true, blad = null) }

    suspend fun lista(): List<KopiaNaDysku> = dysk.kopie()

    suspend fun pobierz(id: String) = dysk.pobierz(id)

    suspend fun konto(): String? = dysk.konto()

    suspend fun zrobTeraz(): WynikKopii {
        if (!zajete.tryLock()) return WynikKopii.JuzTrwa
        _trwa.value = true
        return try {
            zrob()
        } finally {
            _trwa.value = false
            zajete.unlock()
        }
    }

    private suspend fun zrob(): WynikKopii {
        // Czas sprzed odczytu: zmiana zrobiona w trakcie wysyłania zostaje uznana za nową.
        val chwila = teraz()
        val dane = repo.wszystko()
        // Po ponownej instalacji baza jest pusta. Taka kopia wypierałaby dobre, więc nie powstaje.
        if (dane.rachunki.isEmpty() && dane.oplaty.isEmpty()) return WynikKopii.PustaBaza
        try {
            dysk.wyslijKopie(dysk.nazwaKopii(ZNACZNIK.format(chwila)), zapiszKopie(dane, wersja, chwila), dane.rachunki.size)
        } catch (e: BrakZgodyGoogle) {
            dziennik.ostrzez(MODUL, "brak zgody Google: ${e.message}")
            pamiec.zmien { it.copy(blad = BLAD_BRAK_ZGODY) }
            return WynikKopii.BrakZgody(e.okno)
        } catch (e: BladDysku) {
            dziennik.ostrzez(MODUL, "kopia nieudana: ${e.powod} ${e.message}")
            pamiec.zmien { it.copy(blad = e.powod.name) }
            return WynikKopii.Nieudana(e.powod)
        }
        val ms = chwila.toInstant().toEpochMilli()
        pamiec.zmien { z -> z.copy(ostatniaKopia = ms, blad = null, bezKopiiOd = z.ostatniaZmiana?.takeIf { it > ms }) }
        dziennik.info(MODUL, "kopia zapisana, rachunków: ${dane.rachunki.size}")
        dodatek("nie zapisano tabeli CSV") { dysk.wyslijCsv(zapiszCsv(dane)) }
        dodatek("nie usunięto starej kopii") { kopieDoUsuniecia(dysk.kopie()).forEach { dysk.usun(it.id) } }
        return WynikKopii.Zrobiona
    }

    /** Kopia jest już bezpieczna, więc te kroki mogą poczekać do następnej. */
    private suspend fun dodatek(opis: String, praca: suspend () -> Unit) = try {
        praca()
    } catch (e: IOException) {
        dziennik.ostrzez(MODUL, "$opis: ${e.message}")
    }

    private companion object {
        const val MODUL = "kopia"
        val ZNACZNIK: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm")
    }
}
