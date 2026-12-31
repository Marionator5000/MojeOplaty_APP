package io.github.marionator5000.rachunki.aktualizacje

import java.io.File
import java.security.MessageDigest

enum class Powod { SUMA, NIECZYTELNY, PAKIET, WERSJA, PODPIS }

sealed interface WynikWeryfikacji {
    data object Dobry : WynikWeryfikacji
    data class Zly(val powod: Powod) : WynikWeryfikacji
}

/** [odciski]: SHA-256 certyfikatów podpisu, małe litery, bez dwukropków. */
data class DaneApk(val pakiet: String, val kod: Long, val odciski: Set<String>)

fun interface CzytnikApk {
    fun czytaj(apk: File): DaneApk?
}

fun interface SprawdzaczApk {
    fun sprawdz(apk: File, wydanie: Wydanie): WynikWeryfikacji
}

/** System też sprawdza podpis, ale dopiero po oknie z pytaniem. My odrzucamy zły plik, zanim ktokolwiek go zobaczy. */
class Weryfikator(
    private val czytnik: CzytnikApk,
    private val pakiet: String,
    private val obecnyKod: Int,
    private val odcisk: String,
) : SprawdzaczApk {
    override fun sprawdz(apk: File, wydanie: Wydanie): WynikWeryfikacji {
        if (sha256(apk) != wydanie.sha256) return WynikWeryfikacji.Zly(Powod.SUMA)
        val dane = czytnik.czytaj(apk) ?: return WynikWeryfikacji.Zly(Powod.NIECZYTELNY)
        return when {
            dane.pakiet != pakiet -> WynikWeryfikacji.Zly(Powod.PAKIET)
            dane.kod != wydanie.versionCode.toLong() || dane.kod <= obecnyKod -> WynikWeryfikacji.Zly(Powod.WERSJA)
            dane.odciski != setOf(odcisk) -> WynikWeryfikacji.Zly(Powod.PODPIS)
            else -> WynikWeryfikacji.Dobry
        }
    }
}

fun sha256(plik: File): String {
    val skrot = MessageDigest.getInstance("SHA-256")
    plik.inputStream().use { wejscie ->
        val bufor = ByteArray(64 * 1024)
        while (true) {
            val n = wejscie.read(bufor)
            if (n < 0) break
            skrot.update(bufor, 0, n)
        }
    }
    return skrot.digest().szesnastkowo()
}

fun ByteArray.szesnastkowo(): String = joinToString("") { "%02x".format(it) }
