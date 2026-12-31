package io.github.marionator5000.rachunki.aktualizacje

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import io.github.marionator5000.rachunki.MojeOplatyApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest

class SystemowyCzytnikApk(private val pm: PackageManager) : CzytnikApk {
    override fun czytaj(apk: File): DaneApk? {
        val flagi = PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
        val info = pm.getPackageArchiveInfo(apk.path, flagi) ?: return null
        val odciski = info.signingInfo?.apkContentsSigners.orEmpty()
            .map { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).szesnastkowo() }
        return DaneApk(info.packageName, info.longVersionCode, odciski.toSet())
    }
}

class SystemowyInstalator(private val context: Context) : Instalator {
    override fun maZgode(): Boolean = context.packageManager.canRequestPackageInstalls()

    override suspend fun zainstaluj(apk: File) = withContext(Dispatchers.IO) {
        try {
            val instalator = context.packageManager.packageInstaller
            val parametry = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
                setSize(apk.length())
            }
            val id = instalator.createSession(parametry)
            instalator.openSession(id).use { sesja ->
                try {
                    sesja.openWrite("aktualizacja", 0, apk.length()).use { cel ->
                        apk.inputStream().use { it.copyTo(cel) }
                        sesja.fsync(cel)
                    }
                    sesja.commit(powiadomienieOWyniku(id).intentSender)
                } catch (e: Exception) {
                    sesja.abandon()
                    throw e
                }
            }
        } catch (e: SecurityException) {
            throw IOException("system odmówił instalacji", e)
        } catch (e: IllegalStateException) {
            throw IOException("sesja instalacji przerwana", e)
        }
    }

    // System dopisuje wynik do intencji, więc musi być zmienna. Wskazuje wprost nasz niewystawiony odbiornik.
    private fun powiadomienieOWyniku(id: Int) = PendingIntent.getBroadcast(
        context, id, Intent(context, WynikInstalacjiOdbiornik::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
    )
}

class WynikInstalacjiOdbiornik : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val aktualizacje = (context.applicationContext as MojeOplatyApp).kontener.aktualizacje
        when (val stan = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val okno = intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java) ?: return
                context.startActivity(okno.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_FAILURE_ABORTED -> aktualizacje.wynikInstalacji(WynikInstalacji.Anulowana)
            else -> aktualizacje.wynikInstalacji(
                WynikInstalacji.Nieudana("kod $stan, ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}"),
            )
        }
    }
}
