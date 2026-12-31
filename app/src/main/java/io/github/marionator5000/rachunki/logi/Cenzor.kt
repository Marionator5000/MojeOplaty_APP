package io.github.marionator5000.rachunki.logi

/** Usuwa z logu dane osobowe, tokeny i kwoty. Działa przy zapisie, więc w plikach nigdy ich nie ma. */
object Cenzor {
    // Kwota: grupy tysięcy mogą być rozdzielone zwykłą albo niełamliwą spacją.
    private const val SPACJA = "[ \\u00A0\\u202F]"

    private val zasady = listOf(
        Regex("(https?://[^\\s?#\"]+)[?#][^\\s\"]*") to "$1?[ukryte]",
        Regex("[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+") to "[e-mail]",
        Regex("(?i)\\bbearer\\s+[^\\s\",]+") to "Bearer [token]",
        Regex("\\bya29\\.[\\w-]+") to "[token]",
        Regex("\\beyJ[\\w-]+\\.[\\w-]+\\.[\\w-]+") to "[token]",
        Regex("(?i)((?:access_|refresh_|id_)?token|password|hasło|haslo|secret|api[_-]?key)(\"?\\s*[=:]\\s*\"?)[^\\s\"&,}]+") to "$1$2[ukryte]",
        Regex("(?:PL)?(?<!\\d)\\d{2}(?:$SPACJA?\\d{4}){6}(?!\\d)") to "[konto]",
        Regex("-?(?<![\\d.,])(?:\\d{1,3}(?:$SPACJA\\d{3})+|\\d+)(?:[.,]\\d{1,2})?$SPACJA?(?:zł|PLN)(?!\\p{L})") to "[kwota]",
    )

    fun oczysc(tekst: String): String = zasady.fold(tekst) { t, (wzor, zamiast) -> wzor.replace(t, zamiast) }
}
