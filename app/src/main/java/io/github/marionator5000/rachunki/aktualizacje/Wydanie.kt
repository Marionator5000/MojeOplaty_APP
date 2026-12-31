package io.github.marionator5000.rachunki.aktualizacje

import org.json.JSONObject

const val ADRES_LATEST_JSON = "https://github.com/Marionator5000/MojeOplaty_APP/releases/latest/download/latest.json"
const val MAKS_LATEST_JSON = 64 * 1024
const val MAKS_APK = 100L * 1024 * 1024

private const val DOBA_MS = 24 * 60 * 60 * 1000L
private const val MAKS_OPIS = 2000
private val ADRES_APK =
    Regex("https://github\\.com/Marionator5000/MojeOplaty_APP/releases/download/v\\d+\\.\\d{3}/[A-Za-z0-9_-][A-Za-z0-9._-]*\\.apk")
private val SHA256 = Regex("[0-9a-f]{64}")

data class Wydanie(
    val versionCode: Int,
    val versionName: String,
    val url: String,
    val sha256: String,
    val zmiany: String,
)

/** 1 → „0.001”, 1000 → „1.000”. Ta sama reguła jest w `app/build.gradle.kts`. */
fun nazwaWersji(n: Int): String = "${n / 1000}.${(n % 1000).toString().padStart(3, '0')}"

/** Treść z sieci jest niezaufana: każde pole musi pasować dokładnie, inaczej całość jest odrzucana. */
fun odczytajWydanie(json: String): Result<Wydanie> = runCatching {
    val o = JSONObject(json)
    val kod = o.getInt("versionCode")
    require(kod > 0) { "versionCode $kod" }
    val nazwa = o.getString("versionName")
    require(nazwa == nazwaWersji(kod)) { "versionName nie pasuje do versionCode $kod" }
    val url = o.getString("url")
    require(ADRES_APK.matches(url)) { "adres spoza wydań aplikacji" }
    val sha = o.getString("sha256").lowercase()
    require(SHA256.matches(sha)) { "zła suma SHA-256" }
    Wydanie(kod, nazwa, url, sha, o.getString("zmiany").take(MAKS_OPIS))
}

/** Data z przyszłości oznacza przestawiony zegar, więc jej nie ufamy. */
fun trzebaSprawdzic(ostatnio: Long?, teraz: Long): Boolean =
    ostatnio == null || ostatnio > teraz || teraz - ostatnio >= DOBA_MS
