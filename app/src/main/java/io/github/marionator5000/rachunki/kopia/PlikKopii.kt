package io.github.marionator5000.rachunki.kopia

import io.github.marionator5000.rachunki.dane.Dane
import io.github.marionator5000.rachunki.dane.podsumuj
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.InputStream
import java.security.MessageDigest
import java.time.DateTimeException
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private const val FORMAT = 1
private const val MAKS_BAJTOW = 20_000_000
private const val MAKS_ZAGNIEZDZENIE = 20
private const val MAKS_KWOTA = 100_000_000_000L

enum class PowodOdrzucenia { NIE_TEN_PLIK, ZA_DUZY, USZKODZONY, NOWSZA_WERSJA, NIEZGODNE_SUMY }

sealed interface WynikOdczytu {
    /** [zArkuszem]: plik miał sumy lat policzone w arkuszu i zgadzają się co do grosza. */
    data class Dobra(val utworzono: OffsetDateTime, val wersjaAplikacji: String, val zArkuszem: Boolean, val dane: Dane) : WynikOdczytu
    data class Zla(val powod: PowodOdrzucenia) : WynikOdczytu
}

private val json = Json { encodeDefaults = true }

/** Suma kontrolna obejmuje tekst pola „dane” bez odstępów, w kolejności pól z pliku. */
fun zapiszKopie(dane: Dane, wersjaAplikacji: String, teraz: ZonedDateTime): String {
    val tresc = json.encodeToJsonElement(dane)
    return buildJsonObject {
        put("format", FORMAT)
        put("aplikacja", wersjaAplikacji)
        put("utworzono", DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(teraz))
        put("suma", sha256(tresc.toString().toByteArray()))
        put("dane", tresc)
    }.toString()
}

/** Zły plik to wynik, a nie wyjątek. Wyjątek [java.io.IOException] oznacza, że pliku nie dało się przeczytać. */
fun odczytajKopie(wejscie: InputStream): WynikOdczytu {
    val bajty = wejscie.readNBytes(MAKS_BAJTOW + 1)
    if (bajty.size > MAKS_BAJTOW) return zla(PowodOdrzucenia.ZA_DUZY)
    val tekst = bajty.decodeToString()
    // Początek pliku wystarcza, żeby odróżnić uszkodzoną kopię od zupełnie innego pliku.
    if (!tekst.startsWith("{") || "\"format\"" !in tekst.take(200) || zaGlebokie(tekst)) return zla(PowodOdrzucenia.NIE_TEN_PLIK)
    // Treść błędu parsera cytuje plik, więc celowo jej nie zapisujemy.
    val korzen = runCatching { json.parseToJsonElement(tekst) as? JsonObject }.getOrNull() ?: return zla(PowodOdrzucenia.USZKODZONY)
    val format = korzen.liczba("format") ?: return zla(PowodOdrzucenia.USZKODZONY)
    if (format > FORMAT) return zla(PowodOdrzucenia.NOWSZA_WERSJA)

    val tresc = korzen["dane"] ?: return zla(PowodOdrzucenia.USZKODZONY)
    if (korzen.tekst("suma") != sha256(tresc.toString().toByteArray())) return zla(PowodOdrzucenia.USZKODZONY)
    val dane = runCatching { json.decodeFromJsonElement<Dane>(tresc) }.getOrNull()
    val utworzono = runCatching { OffsetDateTime.parse(korzen.tekst("utworzono")) }.getOrNull()
    if (dane == null || utworzono == null || !poprawne(dane)) return zla(PowodOdrzucenia.USZKODZONY)
    val kontrola = korzen["kontrola"]
    if (kontrola != null && !zgodneSumy(kontrola, dane)) return zla(PowodOdrzucenia.NIEZGODNE_SUMY)
    return WynikOdczytu.Dobra(utworzono, korzen.tekst("aplikacja").orEmpty(), zArkuszem = kontrola != null, dane)
}

fun sha256(bajty: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bajty).joinToString("") { "%02x".format(it) }

private fun zla(powod: PowodOdrzucenia) = WynikOdczytu.Zla(powod)
private fun JsonObject.tekst(pole: String) = (get(pole) as? JsonPrimitive)?.contentOrNull
private fun JsonObject.liczba(pole: String) = (get(pole) as? JsonPrimitive)?.intOrNull

/** Parser schodzi w głąb rekurencyjnie, więc spreparowany plik mógłby przepełnić stos. */
private fun zaGlebokie(tekst: String): Boolean {
    var poziom = 0
    var wNapisie = false
    var ucieczka = false
    for (z in tekst) {
        when {
            ucieczka -> ucieczka = false
            z == '\\' -> ucieczka = wNapisie
            z == '"' -> wNapisie = !wNapisie
            wNapisie -> Unit
            z == '{' || z == '[' -> if (++poziom > MAKS_ZAGNIEZDZENIE) return true
            z == '}' || z == ']' -> poziom--
        }
    }
    return false
}

/** „kontrola” to sumy lat policzone poza aplikacją, z kolumny „Razem” w arkuszu. */
private fun zgodneSumy(kontrola: JsonElement, dane: Dane): Boolean {
    val oczekiwane = (kontrola as? JsonObject)?.entries?.associate { it.key.toIntOrNull() to (it.value as? JsonPrimitive)?.longOrNull }
    return oczekiwane == dane.podsumuj().sumyLat
}

private fun poprawne(d: Dane): Boolean {
    val kategorie = d.kategorie.mapTo(HashSet()) { it.id }
    val oplaty = d.oplaty.mapTo(HashSet()) { it.id }
    val rachunki = d.rachunki.mapTo(HashSet()) { it.id }
    return niepowtarzalne(d.kategorie) { it.id } && niepowtarzalne(d.kategorie) { it.nazwa } &&
        niepowtarzalne(d.oplaty) { it.id } && niepowtarzalne(d.oplaty) { it.nazwa } &&
        niepowtarzalne(d.kwotyOplat) { it.id } && niepowtarzalne(d.kwotyOplat) { it.oplata to it.odMiesiaca } &&
        niepowtarzalne(d.rachunki) { it.id } && niepowtarzalne(d.zuzycia) { it.rachunek } &&
        niepowtarzalne(d.odczytyWody) { it.rachunek } && niepowtarzalne(d.pozycje) { it.id } &&
        d.oplaty.all { it.kategoria in kategorie && miesiac(it.pierwszyMiesiac) && miesiac(it.ostatniMiesiac) } &&
        d.kwotyOplat.all { it.oplata in oplaty && miesiac(it.odMiesiaca) && kwota(it.kwota) } &&
        d.rachunki.all { it.oplata in oplaty && miesiac(it.miesiac) && dzien(it.termin) && dzien(it.dataZaplaty) && kwota(it.kwota) } &&
        d.zuzycia.all { it.rachunek in rachunki && okres(it.okresOd, it.okresDo) } &&
        d.odczytyWody.all { it.rachunek in rachunki } &&
        d.pozycje.all { it.rachunek in rachunki && okres(it.odDnia, it.doDnia) && kwota(it.wartosc) }
}

private inline fun <T, K> niepowtarzalne(lista: List<T>, klucz: (T) -> K) = lista.distinctBy(klucz).size == lista.size
private fun kwota(k: Long) = k in -MAKS_KWOTA..MAKS_KWOTA
private fun okres(od: String?, doDnia: String?) = dzien(od) && dzien(doDnia) && (od == null || doDnia == null || od <= doDnia)
private fun miesiac(m: String?) = m == null || m.length == 7 && daSie { YearMonth.parse(m) }
private fun dzien(d: String?) = d == null || d.length == 10 && daSie { LocalDate.parse(d) }
private inline fun daSie(co: () -> Unit) = try { co(); true } catch (_: DateTimeException) { false }
