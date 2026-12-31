package io.github.marionator5000.rachunki

import android.content.Context
import androidx.core.net.toUri
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import io.github.marionator5000.rachunki.aktualizacje.AktualizacjeRepozytorium
import io.github.marionator5000.rachunki.aktualizacje.HttpPobieracz
import io.github.marionator5000.rachunki.aktualizacje.SystemowyCzytnikApk
import io.github.marionator5000.rachunki.aktualizacje.SystemowyInstalator
import io.github.marionator5000.rachunki.aktualizacje.Weryfikator
import io.github.marionator5000.rachunki.dane.BazaOplat
import io.github.marionator5000.rachunki.dane.DaneRepozytorium
import io.github.marionator5000.rachunki.dane.StanDanych
import io.github.marionator5000.rachunki.kopia.Dysk
import io.github.marionator5000.rachunki.kopia.KlientDysku
import io.github.marionator5000.rachunki.kopia.KopiaRepozytorium
import io.github.marionator5000.rachunki.kopia.KopiaViewModel
import io.github.marionator5000.rachunki.kopia.PlanWorkManager
import io.github.marionator5000.rachunki.kopia.UslugiGoogle
import io.github.marionator5000.rachunki.kopia.Wczytywanie
import io.github.marionator5000.rachunki.kopia.WczytywanieViewModel
import io.github.marionator5000.rachunki.logi.Dziennik
import io.github.marionator5000.rachunki.logi.Logi
import io.github.marionator5000.rachunki.nawigacja.Ekran
import io.github.marionator5000.rachunki.obliczenia.Historia
import io.github.marionator5000.rachunki.obliczenia.StanHistorii
import io.github.marionator5000.rachunki.ustawienia.UstawieniaRepozytorium
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** Zależności całej aplikacji. Powstaje dopiero, gdy wiadomo, że poprzedni start nie skończył się awarią. */
class Kontener(private val context: Context, val logi: Logi) {
    val dziennik: Dziennik = logi.dziennik

    /** Praca, która ma przeżyć zmianę ekranu. Jej błąd trafia do logu, a nie zamyka aplikacji. */
    val zakres = CoroutineScope(
        SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, e -> dziennik.blad("tło", "nieobsłużony błąd", e) },
    )

    val ustawienia = UstawieniaRepozytorium(
        PreferenceDataStoreFactory.create(ReplaceFileCorruptionHandler { emptyPreferences() }) {
            File(context.filesDir, "ustawienia.preferences_pb")
        },
    )

    private val baza = Room.databaseBuilder<BazaOplat>(context, "oplaty.db").setDriver(AndroidSQLiteDriver()).build()
    val dane = DaneRepozytorium(baza) { zakres.launch { kopia.poZmianie() } }
    val stanDanych: StateFlow<StanDanych> = dane.podsumowanie
        .map { if (it.rachunkow == 0) StanDanych.Pusto else StanDanych.Sa(it) }
        .catch { e ->
            dziennik.blad("dane", "nie udało się otworzyć bazy", e)
            emit(StanDanych.Blad)
        }
        .stateIn(zakres, SharingStarted.WhileSubscribed(5_000), StanDanych.Ladowanie)

    /** Dane przeliczone do oglądania. Liczone poza głównym wątkiem i tylko wtedy, gdy ktoś na nie patrzy. */
    val historia: StateFlow<StanHistorii> = dane.dane
        .map { d -> if (d.rachunki.isEmpty()) StanHistorii.Pusto else StanHistorii.Jest(Historia(d)) }
        .catch { e ->
            dziennik.blad("dane", "nie udało się przeliczyć historii", e)
            emit(StanHistorii.Blad)
        }
        .stateIn(zakres, SharingStarted.WhileSubscribed(5_000), StanHistorii.Ladowanie)

    val wczytywanie = Wczytywanie(dane, File(context.filesDir, "przed-wczytaniem.json"), BuildConfig.VERSION_NAME, dziennik)

    fun wczytywanieViewModel(otworz: suspend () -> InputStream) = WczytywanieViewModel(wczytywanie, dane, zakres, dziennik, otworz)

    fun otworzPlik(uri: String): InputStream = context.contentResolver.openInputStream(uri.toUri()) ?: throw IOException("dostawca nie oddał pliku")

    fun otworzDoZapisu(uri: String): OutputStream = context.contentResolver.openOutputStream(uri.toUri(), "wt") ?: throw IOException("dostawca nie oddał pliku")

    private val zgoda = UslugiGoogle(context)

    // Build testowy należy do tego samego projektu Google, więc ma osobny folder i osobne nazwy plików.
    private val dysk = Dysk(
        zgoda, KlientDysku(), folder = "${context.getString(R.string.nazwa_aplikacji)} – kopie",
        przedrostek = if (BuildConfig.DEBUG) "test-moje-oplaty" else "moje-oplaty",
    )
    val kopia: KopiaRepozytorium = KopiaRepozytorium(dane, dysk, ustawienia, PlanWorkManager(context), BuildConfig.VERSION_NAME, dziennik)

    /** Liczone od nowa przy każdym powrocie do aplikacji, bo zależy od upływu czasu. */
    val kopiaZalegla: StateFlow<Boolean> = ustawienia.zapis.map { it.zalegla(System.currentTimeMillis()) }
        .stateIn(zakres, SharingStarted.WhileSubscribed(5_000), false)

    fun kopiaViewModel() = KopiaViewModel(kopia, zgoda, ustawienia.zapis, zakres, dziennik)

    val aktualizacje = AktualizacjeRepozytorium(
        pobieracz = HttpPobieracz(),
        pamiec = ustawienia,
        instalator = SystemowyInstalator(context),
        sprawdzacz = Weryfikator(SystemowyCzytnikApk(context.packageManager), context.packageName, BuildConfig.VERSION_CODE, BuildConfig.ODCISK_KLUCZA),
        katalog = File(context.cacheDir, "aktualizacje"),
        obecnyKod = BuildConfig.VERSION_CODE,
        dziennik = dziennik,
        wlaczone = BuildConfig.AKTUALIZACJE,
    )

    private var ostatniEkran: Ekran? = null

    /** Obrót tworzy ekran od nowa, ale nie jest przejściem, więc nie dostaje drugiego wpisu. */
    fun zapiszEkran(ekran: Ekran) {
        if (ekran != ostatniEkran) dziennik.info("ekran", ekran.nazwaWLogu)
        ostatniEkran = ekran
    }

    fun poStarcie() {
        zakres.launch {
            logi.oproznijKosz()
            val poprzednia = ustawienia.zapamietajWersje(BuildConfig.VERSION_CODE)
            if (poprzednia != null && poprzednia != BuildConfig.VERSION_CODE) {
                dziennik.info("aktualizacja", "zaktualizowano $poprzednia -> ${BuildConfig.VERSION_CODE}")
            }
            kopia.poStarcie()
            aktualizacje.sprawdz(recznie = false)
        }
    }
}
