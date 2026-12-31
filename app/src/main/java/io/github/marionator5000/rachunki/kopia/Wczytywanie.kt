package io.github.marionator5000.rachunki.kopia

import io.github.marionator5000.rachunki.dane.DaneRepozytorium
import io.github.marionator5000.rachunki.logi.Dziennik
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.ZonedDateTime

/** Jedna droga dla pliku startowego, pliku z dysku i kopii z Dysku Google. */
class Wczytywanie(
    private val repo: DaneRepozytorium,
    private val plikBezpieczenstwa: File,
    private val wersja: String,
    private val dziennik: Dziennik,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val teraz: () -> ZonedDateTime = ZonedDateTime::now,
) {
    private val jednoNaraz = Mutex()

    suspend fun sprawdz(otworz: suspend () -> InputStream): WynikOdczytu {
        val wynik = withContext(io) { otworz().use(::odczytajKopie) }
        when (wynik) {
            is WynikOdczytu.Dobra -> dziennik.info(MODUL, "plik poprawny, rachunków: ${wynik.dane.rachunki.size}")
            is WynikOdczytu.Zla -> dziennik.ostrzez(MODUL, "plik odrzucony: ${wynik.powod}")
        }
        return wynik
    }

    /** Najpierw odkłada obecne dane do pliku. Jeśli to się nie uda, niczego nie zmienia. */
    suspend fun zastosuj(kopia: WynikOdczytu.Dobra) = jednoNaraz.withLock {
        val obecne = repo.wszystko()
        withContext(io) { zapiszBezpiecznie(zapiszKopie(obecne, wersja, teraz())) }
        repo.podmien(kopia.dane)
        dziennik.info(MODUL, "wczytano rachunków: ${kopia.dane.rachunki.size}, było: ${obecne.rachunki.size}")
    }

    /** False, gdy nie ma do czego wracać. */
    suspend fun wrocDoPoprzednich(): Boolean = jednoNaraz.withLock {
        if (!plikBezpieczenstwa.exists()) return false
        val poprzednie = withContext(io) { plikBezpieczenstwa.inputStream().use(::odczytajKopie) } as? WynikOdczytu.Dobra ?: return false
        repo.podmien(poprzednie.dane)
        withContext(io) { plikBezpieczenstwa.delete() }
        dziennik.info(MODUL, "przywrócono rachunków: ${poprzednie.dane.rachunki.size}")
        true
    }

    suspend fun zapiszDo(otworz: () -> OutputStream) {
        val tresc = zapiszKopie(repo.wszystko(), wersja, teraz())
        withContext(io) { otworz().use { it.write(tresc.toByteArray()) } }
        dziennik.info(MODUL, "zapisano dane do wskazanego pliku")
    }

    /** Przerwany zapis nie może zniszczyć poprzedniego pliku. */
    private fun zapiszBezpiecznie(tresc: String) {
        val nowy = File(plikBezpieczenstwa.path + ".nowy")
        nowy.outputStream().use { it.write(tresc.toByteArray()); it.fd.sync() }
        if (!nowy.renameTo(plikBezpieczenstwa)) throw IOException("nie udało się odłożyć obecnych danych")
    }

    private companion object {
        const val MODUL = "kopia"
    }
}
