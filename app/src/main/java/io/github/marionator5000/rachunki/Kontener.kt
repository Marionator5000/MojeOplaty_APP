package io.github.marionator5000.rachunki

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import io.github.marionator5000.rachunki.aktualizacje.AktualizacjeRepozytorium
import io.github.marionator5000.rachunki.aktualizacje.HttpPobieracz
import io.github.marionator5000.rachunki.aktualizacje.SystemowyCzytnikApk
import io.github.marionator5000.rachunki.aktualizacje.SystemowyInstalator
import io.github.marionator5000.rachunki.aktualizacje.Weryfikator
import io.github.marionator5000.rachunki.logi.Dziennik
import io.github.marionator5000.rachunki.logi.Logi
import io.github.marionator5000.rachunki.ustawienia.UstawieniaRepozytorium
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/** Zależności całej aplikacji. Powstaje dopiero, gdy wiadomo, że poprzedni start nie skończył się awarią. */
class Kontener(context: Context, val logi: Logi) {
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

    fun poStarcie() {
        zakres.launch {
            logi.oproznijKosz()
            val poprzednia = ustawienia.zapamietajWersje(BuildConfig.VERSION_CODE)
            if (poprzednia != null && poprzednia != BuildConfig.VERSION_CODE) {
                dziennik.info("aktualizacja", "zaktualizowano $poprzednia -> ${BuildConfig.VERSION_CODE}")
            }
            aktualizacje.sprawdz(recznie = false)
        }
    }
}
