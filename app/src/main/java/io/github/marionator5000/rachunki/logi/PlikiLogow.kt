package io.github.marionator5000.rachunki.logi

import java.io.File

/**
 * Logi w kilku plikach o ograniczonym rozmiarze. Najnowszy to `log.0.txt`, najstarszy ma najwyższy numer.
 * Wpis zawsze trafia w całości do jednego pliku. Wszystkie operacje są zsynchronizowane.
 */
class PlikiLogow(
    private val katalog: File,
    private val maksPlik: Long = 1_000_000,
    private val maksPlikow: Int = 5,
) {
    private val kosz = File(katalog, "kosz")

    @Synchronized
    fun dopisz(tekst: String) {
        val bajty = przytnij(tekst).toByteArray()
        katalog.mkdirs()
        val biezacy = plik(0)
        if (biezacy.length() > 0 && biezacy.length() + bajty.size > maksPlik) przesun()
        plik(0).appendBytes(bajty)
    }

    @Synchronized
    fun wczytaj(): String = wczytajZ(katalog)

    /** Najwyżej [znakow] ostatnich znaków, od początku wiersza. */
    @Synchronized
    fun najnowsze(znakow: Int): String {
        val calosc = wczytaj()
        if (calosc.length <= znakow) return calosc
        val koniec = calosc.takeLast(znakow)
        return if (calosc[calosc.length - znakow - 1] == '\n') koniec else koniec.substringAfter('\n', koniec)
    }

    @Synchronized
    fun odlozDoKosza() {
        oproznijKosz()
        kosz.mkdirs()
        numery.forEach { plik(it).renameTo(File(kosz, plik(it).name)) }
    }

    @Synchronized
    fun przywrocZKosza() {
        if (kosz.listFiles().isNullOrEmpty()) return
        val nowsze = wczytaj()
        numery.forEach { plik(it).delete() }
        numery.forEach { File(kosz, plik(it).name).renameTo(plik(it)) }
        oproznijKosz()
        if (nowsze.isNotEmpty()) dopisz(nowsze)
    }

    @Synchronized
    fun oproznijKosz() {
        kosz.deleteRecursively()
    }

    private val numery get() = 0 until maksPlikow

    private fun plik(numer: Int) = File(katalog, "log.$numer.txt")

    private fun przesun() {
        plik(maksPlikow - 1).delete()
        for (n in maksPlikow - 2 downTo 0) plik(n).renameTo(plik(n + 1))
    }

    private fun wczytajZ(skad: File): String =
        numery.reversed().map { File(skad, plik(it).name) }.filter { it.isFile }.joinToString("") { it.readText() }

    /** Skraca wpis większy niż plik. Znak UTF-8 ma najwyżej 3 bajty na jednostkę `char`. */
    private fun przytnij(tekst: String): String {
        if (tekst.toByteArray().size <= maksPlik) return tekst
        return tekst.take((maksPlik / 3 - 1).toInt().coerceAtLeast(1)).trimEnd() + "\n"
    }
}
