package io.github.marionator5000.rachunki.logi

import android.content.Context
import android.os.Build
import io.github.marionator5000.rachunki.BuildConfig
import io.github.marionator5000.rachunki.R
import java.io.File
import java.time.ZonedDateTime

/** Wszystko, co działa także po awarii: nie zależy od bazy, sieci ani ustawień. */
class Logi(context: Context) : MagazynLogow {
    private val pliki = PlikiLogow(File(context.filesDir, "logi"))
    val dziennik = PlikowyDziennik(pliki)
    val awarie = Awarie(File(context.filesDir, "awaria.txt"), pliki, przedZapisem = { dziennik.poczekaj(500) })

    private val info = InfoOAplikacji(
        nazwa = context.getString(R.string.nazwa_aplikacji),
        wersja = BuildConfig.VERSION_NAME,
        kod = BuildConfig.VERSION_CODE,
        wariant = BuildConfig.WARIANT,
        model = "${Build.MANUFACTURER} ${Build.MODEL}",
        android = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
    )
    private val udostepniane = File(context.cacheDir, "udostepniane")

    /** Nagłówek i najnowsze wpisy. Schowek systemu ma ograniczoną pojemność, więc całość idzie tylko przez plik. */
    override fun doSchowka(): String {
        dziennik.poczekaj()
        return naglowek(info, ZonedDateTime.now()) + pliki.najnowsze(ZNAKOW_W_SCHOWKU)
    }

    override fun doPliku(): File {
        dziennik.poczekaj()
        udostepniane.deleteRecursively()
        udostepniane.mkdirs()
        return File(udostepniane, "moje-oplaty-logi.txt").apply { writeText(naglowek(info, ZonedDateTime.now()) + pliki.wczytaj()) }
    }

    override fun wpisy(): List<Wpis> {
        dziennik.poczekaj()
        return podzielNaWpisy(pliki.wczytaj())
    }

    override fun odlozDoKosza() {
        dziennik.poczekaj()
        pliki.odlozDoKosza()
    }

    override fun przywrocZKosza() {
        dziennik.poczekaj()
        pliki.przywrocZKosza()
    }

    override fun oproznijKosz() = pliki.oproznijKosz()

    private companion object {
        const val ZNAKOW_W_SCHOWKU = 100_000
    }
}
