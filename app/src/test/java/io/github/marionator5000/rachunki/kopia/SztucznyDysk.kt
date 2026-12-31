package io.github.marionator5000.rachunki.kopia

import android.content.Intent
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.add
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.time.Instant

/** Dysk Google w pamięci: tyle z API v3, ile używa aplikacja. */
class SztucznyDysk : AutoCloseable {
    class Plik(val id: String, val nazwa: String, val typ: String, val rodzic: String?, val tresc: ByteArray, var utworzono: Instant, val wlasciwosci: JsonObject?, var wKoszu: Boolean = false)

    val pliki = mutableListOf<Plik>()
    val zapytania = mutableListOf<String>()
    var token = "dobry-token"
    var zegar: Instant = Instant.parse("2026-12-31T11:00:00Z")
    var psujSume = false
    /** Warunek wyszukiwania, na którym aplikacja nie może polegać. */
    var odmawiaj: Regex? = null
    /** Najbliższe odpowiedzi dla zapytań pasujących do wzoru: kod i powód. */
    val bledy = ArrayDeque<Triple<Regex, Int, String>>()
    private var numer = 0
    private val serwer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply { createContext("/", ::obsluz); start() }
    val adres = "http://127.0.0.1:${serwer.address.port}"

    fun dodaj(nazwa: String, tresc: String = "x", typ: String = "application/json", kiedy: Instant = zegar, rodzic: String? = null, wlasciwosci: JsonObject? = null) =
        Plik("id${++numer}", nazwa, typ, rodzic, tresc.toByteArray(), kiedy, wlasciwosci).also { pliki += it }

    fun kopie() = pliki.filter { it.typ == "application/json" }

    override fun close() = serwer.stop(0)

    private fun obsluz(w: HttpExchange) {
        val opis = "${w.requestMethod} ${w.requestURI.path}"
        val cialo = w.requestBody.readBytes()
        synchronized(this) {
            zapytania += opis
            val blad = bledy.firstOrNull()?.takeIf { it.first.containsMatchIn(opis) }
            when {
                w.requestHeaders.getFirst("Authorization") != "Bearer $token" -> odpowiedzBledem(w, 401, "authError")
                blad != null -> { bledy.removeFirst(); odpowiedzBledem(w, blad.second, blad.third) }
                else -> wykonaj(w, cialo)
            }
        }
    }

    private fun wykonaj(w: HttpExchange, cialo: ByteArray) {
        val p = w.requestURI.rawQuery.orEmpty().split("&").filter { "=" in it }.associate { it.substringBefore("=") to URLDecoder.decode(it.substringAfter("="), "UTF-8") }
        val sciezka = w.requestURI.path
        val id = sciezka.substringAfter("/drive/v3/files/", "")
        when {
            sciezka == "/drive/v3/about" -> odpowiedz(w, """{"user":{"emailAddress":"osoba@example.com"}}""")
            sciezka == "/drive/v3/files" && w.requestMethod == "GET" -> lista(w, p)
            sciezka == "/drive/v3/files" && w.requestMethod == "POST" -> nowy(w, Json.parseToJsonElement(cialo.decodeToString()).jsonObject, ByteArray(0))
            sciezka == "/upload/drive/v3/files" && p["uploadType"] == "multipart" -> {
                val granica = w.requestHeaders.getFirst("Content-Type").substringAfter("boundary=")
                val czesci = cialo.decodeToString().split("--$granica").drop(1).dropLast(1).map { it.substringAfter("\r\n\r\n").removeSuffix("\r\n") }
                nowy(w, Json.parseToJsonElement(czesci[0]).jsonObject, czesci[1].toByteArray())
            }
            id.isNotEmpty() && pliki.none { it.id == id } -> odpowiedzBledem(w, 404, "notFound")
            w.requestMethod == "DELETE" -> { pliki.removeAll { it.id == id }; w.sendResponseHeaders(204, -1); w.close() }
            w.requestMethod == "GET" && p["alt"] == "media" -> odpowiedz(w, pliki.first { it.id == id }.tresc)
            else -> odpowiedzBledem(w, 400, "badRequest")
        }
    }

    private fun lista(w: HttpExchange, p: Map<String, String>) {
        val q = p.getValue("q")
        if (odmawiaj?.containsMatchIn(q) == true) return odpowiedzBledem(w, 400, "invalid")
        val zawiera = Regex("name contains '([^']*)'").find(q)?.groupValues?.get(1)
        val nazwa = Regex("name = '([^']*)'").find(q)?.groupValues?.get(1)
        val typ = Regex("mimeType = '([^']*)'").find(q)?.groupValues?.get(1)
        val pasuje = pliki.filter { f ->
            (zawiera == null || zawiera in f.nazwa) && (nazwa == null || nazwa == f.nazwa) && (typ == null || typ == f.typ) && ("trashed = false" !in q || !f.wKoszu)
        }
        val od = p["pageToken"]?.toInt() ?: 0
        // Dysk może oddać mniej, niż prosimy, więc strony są tu bardzo krótkie.
        val strona = pasuje.drop(od).take(2)
        odpowiedz(w, buildJsonObject {
            if (od + 2 < pasuje.size) put("nextPageToken", "${od + 2}")
            putJsonArray("files") { strona.forEach { add(opis(it)) } }
        }.toString())
    }

    private fun nowy(w: HttpExchange, meta: JsonObject, tresc: ByteArray) {
        zegar = zegar.plusSeconds(1)
        val f = Plik(
            "id${++numer}", meta.getValue("name").jsonPrimitive.content, meta.getValue("mimeType").jsonPrimitive.content,
            meta["parents"]?.jsonArray?.first()?.jsonPrimitive?.content, tresc, zegar, meta["appProperties"]?.jsonObject,
        )
        pliki += f
        odpowiedz(w, opis(f).toString())
    }

    private fun opis(f: Plik) = buildJsonObject {
        put("id", f.id); put("name", f.nazwa); put("createdTime", f.utworzono.toString()); put("size", f.tresc.size.toString())
        put("sha256Checksum", if (psujSume) "0" else sha256(f.tresc))
        f.wlasciwosci?.let { put("appProperties", it) }
    }

    private fun odpowiedz(w: HttpExchange, tekst: String) = odpowiedz(w, tekst.toByteArray())
    private fun odpowiedz(w: HttpExchange, bajty: ByteArray) { w.sendResponseHeaders(200, if (bajty.isEmpty()) -1 else bajty.size.toLong()); w.responseBody.use { it.write(bajty) } }
    private fun odpowiedzBledem(w: HttpExchange, kod: Int, powod: String) {
        val b = """{"error":{"code":$kod,"message":"Tajna treść osoba@example.com","errors":[{"domain":"x","reason":"$powod"}]}}""".toByteArray()
        w.sendResponseHeaders(kod, b.size.toLong()); w.responseBody.use { it.write(b) }
    }
}

/** Zgoda sterowana z testu. */
class SztucznaZgoda(private val dysk: SztucznyDysk?) : ZgodaGoogle {
    var wynik: WynikZgody? = null
    var tokenow = 0
    val uniewaznione = mutableListOf<String>()
    var wydawany: String? = null
    override suspend fun token(): WynikZgody { tokenow++; return wynik ?: WynikZgody.Token(wydawany ?: dysk!!.token) }
    var poOknie: WynikZgody = WynikZgody.Niedostepna("ApiException 16")
    override fun poOknie(dane: Intent?) = poOknie
    override suspend fun uniewaznij(token: String) { uniewaznione += token; wydawany = null }
}
