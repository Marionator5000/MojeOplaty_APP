package io.github.marionator5000.rachunki.logi

import java.io.File
import java.time.Clock
import java.time.ZonedDateTime

/**
 * Zapisuje awarię, zanim system zamknie aplikację. Plik [znacznik] mówi następnemu startowi,
 * że najpierw trzeba pokazać ekran po awarii.
 */
class Awarie(
    private val znacznik: File,
    private val pliki: PlikiLogow,
    private val zegar: Clock = Clock.systemDefaultZone(),
    private val przedZapisem: () -> Unit = {},
) {
    fun zainstaluj() {
        val poprzedni = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { watek, blad ->
            try {
                zapisz(watek.name, blad)
            } finally {
                poprzedni?.uncaughtException(watek, blad)
            }
        }
    }

    fun zapisz(watek: String, blad: Throwable) {
        runCatching(przedZapisem)
        val tekst = runCatching {
            wpis(ZonedDateTime.now(zegar), Poziom.ERROR, "awaria", "wątek $watek", blad)
        }.getOrElse { "awaria ${blad.javaClass.name}\n" }
        // Każdy zapis osobno: gdy zawiedzie jeden, drugi nadal ma szansę.
        runCatching { znacznik.writeText(tekst) }
        runCatching { pliki.dopisz(tekst) }
    }

    fun jest(): Boolean = znacznik.isFile

    /** Treść ostatniej awarii, której właściciel jeszcze nie widział, albo null. */
    fun oczekujaca(): String? = if (jest()) runCatching { znacznik.readText() }.getOrDefault("") else null

    fun obejrzana() {
        znacznik.delete()
    }
}
