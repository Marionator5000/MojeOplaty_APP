package io.github.marionator5000.rachunki.aktualizacje

import io.github.marionator5000.rachunki.logi.Dziennik
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

enum class PowodBledu { BRAK_SIECI, ZLA_ODPOWIEDZ, POBIERANIE, WERYFIKACJA, INSTALACJA }

sealed interface StanAktualizacji {
    /** Build testowy ma inny pakiet i podpis, więc nie może zaktualizować się do wydania. */
    data object Wylaczona : StanAktualizacji
    data object Nieznany : StanAktualizacji
    data object Sprawdzanie : StanAktualizacji
    data object Aktualna : StanAktualizacji
    data class Dostepna(val wydanie: Wydanie) : StanAktualizacji
    data class BrakZgody(val wydanie: Wydanie) : StanAktualizacji
    data class Pobieranie(val wydanie: Wydanie, val procent: Int) : StanAktualizacji
    data class Instalowanie(val wydanie: Wydanie) : StanAktualizacji
    /** [wydanie] jest znane, gdy można od razu ponowić pobieranie. */
    data class Blad(val powod: PowodBledu, val wydanie: Wydanie?) : StanAktualizacji
}

sealed interface WynikInstalacji {
    data object Anulowana : WynikInstalacji
    data class Nieudana(val opis: String) : WynikInstalacji
}

interface PamiecSprawdzen {
    suspend fun ostatnieSprawdzenie(): Long?
    suspend fun zapiszSprawdzenie(ms: Long)
}

interface Instalator {
    fun maZgode(): Boolean

    /** Przekazuje plik systemowi. Wynik przychodzi później przez [AktualizacjeRepozytorium.wynikInstalacji]. */
    suspend fun zainstaluj(apk: File)
}

class AktualizacjeRepozytorium(
    private val pobieracz: Pobieracz,
    private val pamiec: PamiecSprawdzen,
    private val instalator: Instalator,
    private val sprawdzacz: SprawdzaczApk,
    private val katalog: File,
    private val obecnyKod: Int,
    private val dziennik: Dziennik,
    private val wlaczone: Boolean,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val teraz: () -> Long = System::currentTimeMillis,
) {
    private val _stan = MutableStateFlow(if (wlaczone) StanAktualizacji.Nieznany else StanAktualizacji.Wylaczona)
    val stan: StateFlow<StanAktualizacji> = _stan.asStateFlow()
    private val zajete = Mutex()

    /** Automatyczne sprawdzenie działa najwyżej raz na dobę i nie pokazuje błędów. */
    suspend fun sprawdz(recznie: Boolean) = jednoNaraz {
        if (!recznie && !trzebaSprawdzic(pamiec.ostatnieSprawdzenie(), teraz())) return@jednoNaraz
        val poprzedni = _stan.value
        _stan.value = StanAktualizacji.Sprawdzanie
        val poczatek = teraz()
        val nowy = try {
            val tresc = pobieracz.tekst(ADRES_LATEST_JSON, MAKS_LATEST_JSON)
            zapamietajSprawdzenie()
            dziennik.info(MODUL, "GET $ADRES_LATEST_JSON 200, ${teraz() - poczatek} ms")
            odczytajWydanie(tresc).fold(
                onSuccess = { if (it.versionCode > obecnyKod) StanAktualizacji.Dostepna(it) else StanAktualizacji.Aktualna },
                onFailure = {
                    dziennik.ostrzez(MODUL, "latest.json odrzucony", it)
                    StanAktualizacji.Blad(PowodBledu.ZLA_ODPOWIEDZ, null)
                },
            )
        } catch (e: BladPobierania) {
            dziennik.ostrzez(MODUL, "GET $ADRES_LATEST_JSON ${e.kod ?: "bez odpowiedzi"}, ${teraz() - poczatek} ms: ${e.message}")
            if (e.kod != null) zapamietajSprawdzenie()
            StanAktualizacji.Blad(if (e.kod == null) PowodBledu.BRAK_SIECI else PowodBledu.ZLA_ODPOWIEDZ, null)
        } catch (e: CancellationException) {
            _stan.value = poprzedni
            throw e
        }
        _stan.value = if (nowy is StanAktualizacji.Blad && !recznie) poprzedni else nowy
    }

    /** Bez zapisanej daty najwyżej sprawdzimy znowu przy następnym starcie. */
    private suspend fun zapamietajSprawdzenie() = try {
        pamiec.zapiszSprawdzenie(teraz())
    } catch (e: IOException) {
        dziennik.ostrzez(MODUL, "nie zapisano daty sprawdzenia", e)
    }

    suspend fun pobierzIZainstaluj() = jednoNaraz {
        val wydanie = doPobrania(_stan.value) ?: return@jednoNaraz
        if (!instalator.maZgode()) {
            dziennik.info(MODUL, "brak zgody na instalowanie ${wydanie.versionName}")
            _stan.value = StanAktualizacji.BrakZgody(wydanie)
            return@jednoNaraz
        }
        val apk = File(katalog, "aktualizacja.apk")
        try {
            _stan.value = StanAktualizacji.Pobieranie(wydanie, 0)
            withContext(io) { katalog.mkdirs(); apk.delete() }
            pobieracz.plik(wydanie.url, apk, MAKS_APK) { _stan.value = StanAktualizacji.Pobieranie(wydanie, it) }
            when (val wynik = withContext(io) { sprawdzacz.sprawdz(apk, wydanie) }) {
                is WynikWeryfikacji.Zly -> {
                    dziennik.blad(MODUL, "plik ${wydanie.versionName} odrzucony: ${wynik.powod}")
                    _stan.value = StanAktualizacji.Blad(PowodBledu.WERYFIKACJA, wydanie)
                }
                WynikWeryfikacji.Dobry -> {
                    dziennik.info(MODUL, "plik ${wydanie.versionName} sprawdzony, przekazany do instalatora")
                    _stan.value = StanAktualizacji.Instalowanie(wydanie)
                    instalator.zainstaluj(apk)
                }
            }
        } catch (e: BladPobierania) {
            dziennik.ostrzez(MODUL, "pobieranie ${wydanie.versionName} nieudane: ${e.kod ?: ""} ${e.message}")
            _stan.value = StanAktualizacji.Blad(PowodBledu.POBIERANIE, wydanie)
        } catch (e: IOException) {
            dziennik.blad(MODUL, "instalacja ${wydanie.versionName} nieudana", e)
            _stan.value = StanAktualizacji.Blad(PowodBledu.INSTALACJA, wydanie)
        } catch (e: CancellationException) {
            _stan.value = StanAktualizacji.Dostepna(wydanie)
            throw e
        } finally {
            // Instalator ma już własną kopię w sesji.
            apk.delete()
        }
    }

    fun wynikInstalacji(wynik: WynikInstalacji) {
        val wydanie = (_stan.value as? StanAktualizacji.Instalowanie)?.wydanie ?: return
        _stan.value = when (wynik) {
            WynikInstalacji.Anulowana -> StanAktualizacji.Dostepna(wydanie)
            is WynikInstalacji.Nieudana -> {
                dziennik.blad(MODUL, "instalacja ${wydanie.versionName} nieudana: ${wynik.opis}")
                StanAktualizacji.Blad(PowodBledu.INSTALACJA, wydanie)
            }
        }
    }

    private fun doPobrania(stan: StanAktualizacji): Wydanie? = when (stan) {
        is StanAktualizacji.Dostepna -> stan.wydanie
        is StanAktualizacji.BrakZgody -> stan.wydanie
        is StanAktualizacji.Blad -> stan.wydanie
        // Okno systemu mogło się nie pokazać, gdy aplikacja była w tle.
        is StanAktualizacji.Instalowanie -> stan.wydanie
        else -> null
    }

    /** Drugie dotknięcie w trakcie pracy jest ignorowane, a nie kolejkowane. */
    private suspend fun jednoNaraz(praca: suspend () -> Unit) {
        if (!wlaczone || !zajete.tryLock()) return
        try {
            praca()
        } finally {
            zajete.unlock()
        }
    }

    private companion object {
        const val MODUL = "aktualizacja"
    }
}
