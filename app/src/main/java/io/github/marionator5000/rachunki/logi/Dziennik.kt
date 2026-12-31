package io.github.marionator5000.rachunki.logi

import java.time.Clock
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

enum class Poziom { INFO, WARN, ERROR }

interface Dziennik {
    fun info(modul: String, tresc: String)
    fun ostrzez(modul: String, tresc: String, blad: Throwable? = null)
    fun blad(modul: String, tresc: String, blad: Throwable? = null)
}

/** Zapisuje wpisy do plików w jednym wątku w tle, w kolejności zgłoszenia. */
class PlikowyDziennik(
    private val pliki: PlikiLogow,
    private val zegar: Clock = Clock.systemDefaultZone(),
) : Dziennik {
    private val watek = Executors.newSingleThreadExecutor { Thread(it, "logi").apply { isDaemon = true } }

    override fun info(modul: String, tresc: String) = zapisz(Poziom.INFO, modul, tresc, null)
    override fun ostrzez(modul: String, tresc: String, blad: Throwable?) = zapisz(Poziom.WARN, modul, tresc, blad)
    override fun blad(modul: String, tresc: String, blad: Throwable?) = zapisz(Poziom.ERROR, modul, tresc, blad)

    /** Czeka, aż wcześniejsze wpisy trafią do plików. Nigdy dłużej niż [ms]. */
    fun poczekaj(ms: Long = 2_000) {
        runCatching { watek.submit {}.get(ms, TimeUnit.MILLISECONDS) }
    }

    private fun zapisz(poziom: Poziom, modul: String, tresc: String, blad: Throwable?) {
        val czas = ZonedDateTime.now(zegar)
        // Brak miejsca na dysku nie może przerwać pracy aplikacji.
        watek.execute { runCatching { pliki.dopisz(wpis(czas, poziom, modul, tresc, blad)) } }
    }
}

private val FORMAT_CZASU = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")

internal fun wpis(czas: ZonedDateTime, poziom: Poziom, modul: String, tresc: String, blad: Throwable?): String {
    val jedenWiersz = tresc.replace("\r", "").replace("\n", " | ")
    val slad = blad?.stackTraceToString()?.trimEnd()?.let { "\n" + wciecieFalszywychWpisow(it) }.orEmpty()
    return Cenzor.oczysc("${FORMAT_CZASU.format(czas)} $poziom $modul $jedenWiersz$slad") + "\n"
}

private val POCZATEK_WPISU = Regex("^\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}\\.\\d{3} (INFO|WARN|ERROR) .*")

/** Treść wyjątku może zawierać tekst wyglądający jak nowy wpis. Wcięcie sprawia, że nim nie jest. */
private fun wciecieFalszywychWpisow(slad: String) =
    slad.lines().joinToString("\n") { if (POCZATEK_WPISU.matches(it)) "  $it" else it }

data class Wpis(val poziom: Poziom, val tekst: String)

/** Dzieli log na wpisy. Ślad stosu należy do wpisu, po którym następuje. */
fun podzielNaWpisy(log: String): List<Wpis> {
    val wpisy = mutableListOf<Wpis>()
    var poziom = Poziom.INFO
    val tekst = StringBuilder()
    fun zamknij() {
        if (tekst.isNotEmpty()) wpisy += Wpis(poziom, tekst.toString())
        tekst.clear()
    }
    for (wiersz in log.lineSequence()) {
        val poczatek = POCZATEK_WPISU.matchEntire(wiersz)
        if (poczatek != null) {
            zamknij()
            poziom = Poziom.valueOf(poczatek.groupValues[1])
        } else if (wiersz.isEmpty()) {
            continue
        }
        if (tekst.isNotEmpty()) tekst.append('\n')
        tekst.append(wiersz)
    }
    zamknij()
    return wpisy
}
