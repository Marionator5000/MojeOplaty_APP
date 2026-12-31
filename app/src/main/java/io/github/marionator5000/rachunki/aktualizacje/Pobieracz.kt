package io.github.marionator5000.rachunki.aktualizacje

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URI

/** [kod] to odpowiedź HTTP albo null, gdy nie udało się połączyć. */
class BladPobierania(val kod: Int?, opis: String, przyczyna: Throwable? = null) : IOException(opis, przyczyna)

interface Pobieracz {
    suspend fun tekst(url: String, maksBajtow: Int): String

    /** Po błędzie [cel] nie istnieje. [postep] dostaje rosnące wartości 0–100. */
    suspend fun plik(url: String, cel: File, maksBajtow: Long, postep: (Int) -> Unit)
}

/** [tylkoHttps] wyłącza wyłącznie test z lokalnym serwerem. */
class HttpPobieracz(private val tylkoHttps: Boolean = true) : Pobieracz {

    override suspend fun tekst(url: String, maksBajtow: Int): String {
        val bufor = ByteArrayOutputStream()
        pobierz(url, bufor, maksBajtow.toLong()) {}
        return bufor.toString("UTF-8")
    }

    override suspend fun plik(url: String, cel: File, maksBajtow: Long, postep: (Int) -> Unit) {
        val czesc = File(cel.path + ".czesc")
        try {
            withContext(Dispatchers.IO) { czesc.outputStream() }.use { pobierz(url, it, maksBajtow, postep) }
            if (!czesc.renameTo(cel)) throw BladPobierania(null, "nie udało się zapisać pliku")
        } finally {
            czesc.delete()
        }
    }

    private suspend fun pobierz(url: String, dokad: OutputStream, maks: Long, postep: (Int) -> Unit) =
        withContext(Dispatchers.IO) {
            var polaczenie: HttpURLConnection? = null
            try {
                if (tylkoHttps && !url.startsWith("https://")) throw BladPobierania(null, "adres bez HTTPS")
                polaczenie = (URI(url).toURL().openConnection() as HttpURLConnection).apply {
                    connectTimeout = LIMIT_CZASU_MS
                    readTimeout = LIMIT_CZASU_MS
                    // Bez tego Android sam rozpakowuje gzip i ukrywa długość odpowiedzi.
                    setRequestProperty("Accept-Encoding", "identity")
                }
                val kod = polaczenie.responseCode
                if (kod != HttpURLConnection.HTTP_OK) throw BladPobierania(kod, "HTTP $kod")
                // Przekierowanie nie może sprowadzić nas na połączenie bez szyfrowania.
                if (tylkoHttps && polaczenie.url.protocol != "https") throw BladPobierania(null, "przekierowanie bez HTTPS")
                val dlugosc = polaczenie.contentLengthLong
                if (dlugosc > maks) throw BladPobierania(null, "odpowiedź za duża: $dlugosc")
                kopiuj(polaczenie, dokad, dlugosc, maks, postep)
            } catch (e: BladPobierania) {
                throw e
            } catch (e: IOException) {
                throw BladPobierania(null, e.message ?: e.javaClass.simpleName, e)
            } finally {
                polaczenie?.disconnect()
            }
        }

    private suspend fun kopiuj(z: HttpURLConnection, dokad: OutputStream, dlugosc: Long, maks: Long, postep: (Int) -> Unit) {
        val bufor = ByteArray(64 * 1024)
        var razem = 0L
        var ostatni = -1
        z.inputStream.use { wejscie ->
            while (true) {
                currentCoroutineContext().ensureActive()
                val n = wejscie.read(bufor)
                if (n < 0) break
                razem += n
                if (razem > maks) throw BladPobierania(null, "odpowiedź za duża")
                dokad.write(bufor, 0, n)
                val procent = if (dlugosc > 0) (razem * 100 / dlugosc).toInt() else 0
                if (procent > ostatni) postep(procent)
                ostatni = maxOf(ostatni, procent)
            }
        }
        if (dlugosc >= 0 && razem != dlugosc) throw BladPobierania(null, "połączenie urwane: $razem z $dlugosc")
    }

    private companion object {
        const val LIMIT_CZASU_MS = 15_000
    }
}
