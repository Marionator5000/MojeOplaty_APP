package io.github.marionator5000.rachunki.kopia

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.time.Instant

enum class PowodBleduDysku { BRAK_SIECI, BRAK_DOSTEPU, BRAK_MIEJSCA, NIE_MA_PLIKU, ZAJETY, INNY }

/** Opis zawiera tylko kod i powód z API. Treść odpowiedzi może wymieniać konto, więc jej tu nie ma. */
class BladDysku(val powod: PowodBleduDysku, opis: String, przyczyna: Throwable? = null) : IOException(opis, przyczyna)

/** [rachunkow] jest puste, gdy kopię opisał kto inny. */
data class KopiaNaDysku(val id: String, val nazwa: String, val utworzono: Instant, val rachunkow: Int?)

/** Drive API v3, tylko potrzebne wywołania. [tylkoHttps] wyłącza wyłącznie test z lokalnym serwerem. */
class KlientDysku(private val adres: String = "https://www.googleapis.com", private val tylkoHttps: Boolean = true) {

    suspend fun szukaj(token: String, warunek: String): List<JsonObject> {
        val znalezione = mutableListOf<JsonObject>()
        var strona: String? = null
        do {
            val url = "/drive/v3/files?spaces=drive&pageSize=100&fields=${koduj("nextPageToken,files(id,name,createdTime,appProperties)")}" +
                "&q=${koduj("$warunek and trashed = false")}" + strona?.let { "&pageToken=${koduj(it)}" }.orEmpty()
            val wynik = json(zapytaj("GET", url, token))
            (wynik["files"] as? JsonArray)?.filterIsInstance<JsonObject>()?.let { znalezione += it }
            strona = wynik.tekst("nextPageToken")
        } while (strona != null)
        return znalezione
    }

    suspend fun nowyFolder(token: String, nazwa: String): String {
        val opis = buildJsonObject { put("name", nazwa); put("mimeType", TYP_FOLDERU) }
        return json(zapytaj("POST", "/drive/v3/files?fields=id", token, "application/json; charset=UTF-8", opis.toString().toByteArray())).wymagany("id")
    }

    /** Udaje się dopiero wtedy, gdy Dysk potwierdzi tę samą sumę SHA-256. */
    suspend fun wyslij(token: String, folder: String, nazwa: String, typ: String, tresc: ByteArray, wlasciwosci: Map<String, String> = emptyMap()): String {
        val opis = buildJsonObject {
            put("name", nazwa)
            put("mimeType", typ)
            putJsonArray("parents") { add(folder) }
            if (wlasciwosci.isNotEmpty()) putJsonObject("appProperties") { wlasciwosci.forEach { (k, w) -> put(k, w) } }
        }
        // Granica z sumy treści nie może wystąpić w samej treści.
        val granica = "granica-${sha256(tresc)}"
        val cialo = ByteArrayOutputStream().apply {
            write("--$granica\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$opis\r\n--$granica\r\nContent-Type: $typ\r\n\r\n".toByteArray())
            write(tresc)
            write("\r\n--$granica--\r\n".toByteArray())
        }.toByteArray()
        val url = "/upload/drive/v3/files?uploadType=multipart&fields=${koduj("id,sha256Checksum")}"
        val wynik = json(zapytaj("POST", url, token, "multipart/related; boundary=$granica", cialo))
        if (wynik.tekst("sha256Checksum") != sha256(tresc)) throw BladDysku(PowodBleduDysku.INNY, "suma kontrolna na Dysku jest inna")
        return wynik.wymagany("id")
    }

    suspend fun pobierz(token: String, id: String): InputStream =
        ByteArrayInputStream(zapytaj("GET", "/drive/v3/files/${koduj(id)}?alt=media", token))

    suspend fun usun(token: String, id: String) {
        zapytaj("DELETE", "/drive/v3/files/${koduj(id)}", token)
    }

    suspend fun konto(token: String): String? =
        (json(zapytaj("GET", "/drive/v3/about?fields=${koduj("user(emailAddress)")}", token))["user"] as? JsonObject)?.tekst("emailAddress")

    private suspend fun zapytaj(metoda: String, sciezka: String, token: String, typ: String? = null, cialo: ByteArray? = null): ByteArray =
        withContext(Dispatchers.IO) {
            if (tylkoHttps && !adres.startsWith("https://")) throw BladDysku(PowodBleduDysku.INNY, "adres bez HTTPS")
            val polaczenie = URI(adres + sciezka).toURL().openConnection() as HttpURLConnection
            try {
                polaczenie.apply {
                    requestMethod = metoda
                    connectTimeout = 15_000
                    readTimeout = 60_000
                    // Przekierowanie wysłałoby token pod adres, którego nie wybraliśmy.
                    instanceFollowRedirects = false
                    setRequestProperty("Authorization", "Bearer $token")
                    if (typ != null) setRequestProperty("Content-Type", typ)
                }
                if (cialo != null) {
                    polaczenie.doOutput = true
                    polaczenie.setFixedLengthStreamingMode(cialo.size)
                    polaczenie.outputStream.use { it.write(cialo) }
                }
                val kod = polaczenie.responseCode
                if (kod !in 200..299) throw blad(kod, polaczenie.errorStream?.use { it.readNBytes(MAKS_BLEDU) })
                if (kod == HttpURLConnection.HTTP_NO_CONTENT) ByteArray(0) else polaczenie.inputStream.use { it.readNBytes(MAKS_ODPOWIEDZI) }
            } catch (e: BladDysku) {
                throw e
            } catch (e: IOException) {
                throw BladDysku(PowodBleduDysku.BRAK_SIECI, e.javaClass.simpleName)
            } finally {
                polaczenie.disconnect()
            }
        }

    private fun blad(kod: Int, tresc: ByteArray?): BladDysku {
        val opis = runCatching { json(tresc ?: ByteArray(0))["error"] as? JsonObject }.getOrNull()
        val powod = ((opis?.get("errors") as? JsonArray)?.firstOrNull() as? JsonObject)?.tekst("reason")?.takeIf { p -> p.all { it.isLetter() } }
        val rodzaj = when {
            powod == "storageQuotaExceeded" -> PowodBleduDysku.BRAK_MIEJSCA
            kod == 429 || kod >= 500 || powod in OGRANICZENIA -> PowodBleduDysku.ZAJETY
            kod == 401 || powod in BRAK_UPRAWNIEN -> PowodBleduDysku.BRAK_DOSTEPU
            kod == 404 -> PowodBleduDysku.NIE_MA_PLIKU
            else -> PowodBleduDysku.INNY
        }
        return BladDysku(rodzaj, "$kod ${powod.orEmpty()}".trim())
    }

    private fun json(bajty: ByteArray): JsonObject =
        runCatching { Json.parseToJsonElement(bajty.decodeToString()) as JsonObject }.getOrNull() ?: throw BladDysku(PowodBleduDysku.INNY, "niezrozumiała odpowiedź")

    private fun JsonObject.wymagany(pole: String) = tekst(pole) ?: throw BladDysku(PowodBleduDysku.INNY, "odpowiedź bez pola $pole")
    private fun koduj(t: String) = URLEncoder.encode(t, "UTF-8")

    companion object {
        const val TYP_FOLDERU = "application/vnd.google-apps.folder"
        private const val MAKS_BLEDU = 100_000
        private const val MAKS_ODPOWIEDZI = 20_000_001
        private val OGRANICZENIA = setOf("rateLimitExceeded", "userRateLimitExceeded")
        private val BRAK_UPRAWNIEN = setOf("insufficientFilePermissions", "insufficientPermissions", "appNotAuthorizedToFile")
    }
}

internal fun JsonObject.tekst(pole: String): String? = (get(pole) as? JsonPrimitive)?.contentOrNull
