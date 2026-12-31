package io.github.marionator5000.rachunki

import android.app.Application
import io.github.marionator5000.rachunki.logi.Logi

class MojeOplatyApp : Application() {
    lateinit var logi: Logi
        private set

    private val leniwyKontener = lazy { Kontener(this, logi).also { it.poStarcie() } }
    val kontener: Kontener by leniwyKontener

    /** Czy ruszyło coś więcej niż logi. */
    val kontenerDziala: Boolean get() = leniwyKontener.isInitialized()

    override fun onCreate() {
        super.onCreate()
        logi = Logi(this)
        logi.awarie.zainstaluj()
        logi.dziennik.info("start", "aplikacja uruchomiona, wersja ${BuildConfig.VERSION_NAME}")
    }
}
