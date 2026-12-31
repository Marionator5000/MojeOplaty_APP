package io.github.marionator5000.rachunki.kopia

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.marionator5000.rachunki.MojeOplatyApp
import java.util.concurrent.TimeUnit

class PlanWorkManager(private val context: Context) : PlanKopii {
    override fun zaPiecMinut() = zaplanuj(ExistingWorkPolicy.REPLACE)
    override fun jesliNieMa() = zaplanuj(ExistingWorkPolicy.KEEP)

    private fun zaplanuj(gdyJuzJest: ExistingWorkPolicy) {
        val praca = OneTimeWorkRequestBuilder<PracaKopii>()
            .setInitialDelay(5, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(NAZWA, gdyJuzJest, praca)
    }

    companion object {
        const val NAZWA = "kopia"
    }
}

class PracaKopii(context: Context, parametry: WorkerParameters) : CoroutineWorker(context, parametry) {
    override suspend fun doWork(): Result {
        val app = applicationContext as MojeOplatyApp
        // Po awarii najpierw ma się pokazać jej ekran, a dopiero potem ruszyć reszta aplikacji.
        if (app.logi.awarie.jest()) return Result.retry()
        return when (val wynik = app.kontener.kopia.zrobTeraz()) {
            WynikKopii.Zrobiona, WynikKopii.PustaBaza -> Result.success()
            WynikKopii.JuzTrwa -> Result.retry()
            // Bez działania właściciela ponawianie nic nie da. Następna zmiana albo start aplikacji zaplanuje pracę od nowa.
            is WynikKopii.BrakZgody -> Result.failure()
            is WynikKopii.Nieudana -> when (wynik.powod) {
                PowodBleduDysku.BRAK_SIECI, PowodBleduDysku.ZAJETY -> Result.retry()
                else -> Result.failure()
            }
        }
    }
}
