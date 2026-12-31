package io.github.marionator5000.rachunki.aktualizacje

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WydanieTest {
    private val sha = "ab".repeat(32)
    private val adres = "https://github.com/Marionator5000/MojeOplaty_APP/releases/download/v0.002/moje-oplaty-0.002.apk"

    private fun json(zmien: JSONObject.() -> Unit = {}) = JSONObject()
        .put("versionCode", 2).put("versionName", "0.002").put("url", adres).put("sha256", sha).put("zmiany", "Próba")
        .apply(zmien).toString()

    private fun odrzuca(tekst: String) = assertTrue(tekst, odczytajWydanie(tekst).isFailure)

    @Test fun `czyta poprawny plik`() =
        assertEquals(Wydanie(2, "0.002", adres, sha, "Próba"), odczytajWydanie(json()).getOrThrow())

    @Test fun `suma może być wielkimi literami`() =
        assertEquals(sha, odczytajWydanie(json { put("sha256", sha.uppercase()) }).getOrThrow().sha256)

    @Test fun `odrzuca brak któregokolwiek pola`() {
        for (pole in listOf("versionCode", "versionName", "url", "sha256", "zmiany")) odrzuca(json { remove(pole) })
    }

    @Test fun `odrzuca zły numer`() {
        odrzuca(json { put("versionCode", 0) })
        odrzuca(json { put("versionCode", -5) })
        odrzuca(json { put("versionCode", "dwa") })
        odrzuca(json { put("versionName", "0.003") })
    }

    @Test fun `odrzuca złą sumę`() {
        odrzuca(json { put("sha256", "abc") })
        odrzuca(json { put("sha256", "zz".repeat(32)) })
    }

    @Test fun `odrzuca obcy albo nieszyfrowany adres`() {
        for (zly in listOf(
            adres.replace("https", "http"),
            "https://example.com/moje-oplaty.apk",
            "https://github.com/KtosInny/MojeOplaty_APP/releases/download/v0.002/a.apk",
            "https://github.com/Marionator5000/MojeOplaty_APP/releases/download/../../../../zly/repo/a.apk",
            "https://github.com@example.com/Marionator5000/MojeOplaty_APP/releases/download/v0.002/a.apk",
            "$adres?x=1",
            "",
        )) odrzuca(json { put("url", zly) })
    }

    @Test fun `odrzuca coś, co nie jest JSON`() {
        odrzuca("")
        odrzuca("<html>404</html>")
        odrzuca("[]")
        odrzuca("null")
    }

    @Test fun `skraca zbyt długi opis`() =
        assertEquals(2000, odczytajWydanie(json { put("zmiany", "a".repeat(9000)) }).getOrThrow().zmiany.length)

    @Test fun `numer wersji ma trzy cyfry po kropce`() {
        assertEquals("0.001", nazwaWersji(1))
        assertEquals("0.099", nazwaWersji(99))
        assertEquals("1.000", nazwaWersji(1000))
        assertEquals("12.034", nazwaWersji(12034))
    }

    @Test fun `sprawdzamy najwyżej raz na dobę`() {
        val h = 3_600_000L
        val teraz = 1_000_000 * h
        assertTrue(trzebaSprawdzic(null, teraz))
        assertFalse(trzebaSprawdzic(teraz - 24 * h + 60_000, teraz))
        assertTrue(trzebaSprawdzic(teraz - 24 * h, teraz))
        assertTrue("zegar cofnięty", trzebaSprawdzic(teraz + h, teraz))
    }
}
