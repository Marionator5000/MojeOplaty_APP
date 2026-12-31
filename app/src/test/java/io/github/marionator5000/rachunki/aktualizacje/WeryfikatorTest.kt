package io.github.marionator5000.rachunki.aktualizacje

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.security.MessageDigest

class WeryfikatorTest {
    @get:Rule val folder = TemporaryFolder()
    private val pakiet = "io.github.marionator5000.rachunki"
    private val odcisk = "8b".repeat(32)
    private val apk by lazy { folder.newFile("a.apk").apply { writeText("zawartość") } }
    private val sha by lazy { MessageDigest.getInstance("SHA-256").digest(apk.readBytes()).joinToString("") { "%02x".format(it) } }

    private fun wynik(
        dane: DaneApk? = DaneApk(pakiet, 2, setOf(odcisk)),
        suma: String = sha,
        kod: Int = 2,
        obecny: Int = 1,
    ) = Weryfikator({ dane }, pakiet, obecny, odcisk).sprawdz(apk, Wydanie(kod, nazwaWersji(kod), "", suma, ""))

    private fun zly(powod: Powod, wynik: WynikWeryfikacji) = assertEquals(WynikWeryfikacji.Zly(powod), wynik)

    @Test fun `przepuszcza właściwy plik`() = assertEquals(WynikWeryfikacji.Dobry, wynik())
    @Test fun `zła suma`() = zly(Powod.SUMA, wynik(suma = "00".repeat(32)))
    @Test fun `plik nieczytelny`() = zly(Powod.NIECZYTELNY, wynik(dane = null))
    @Test fun `inny pakiet`() = zly(Powod.PAKIET, wynik(dane = DaneApk("$pakiet.zly", 2, setOf(odcisk))))
    @Test fun `numer w pliku inny niż zapowiedziany`() = zly(Powod.WERSJA, wynik(dane = DaneApk(pakiet, 3, setOf(odcisk))))
    @Test fun `ta sama albo starsza wersja`() {
        zly(Powod.WERSJA, wynik(obecny = 2))
        zly(Powod.WERSJA, wynik(obecny = 3))
    }
    @Test fun `obcy podpis`() = zly(Powod.PODPIS, wynik(dane = DaneApk(pakiet, 2, setOf("00".repeat(32)))))
    @Test fun `brak podpisu`() = zly(Powod.PODPIS, wynik(dane = DaneApk(pakiet, 2, emptySet())))
    @Test fun `dodatkowy obcy podpis`() = zly(Powod.PODPIS, wynik(dane = DaneApk(pakiet, 2, setOf(odcisk, "00".repeat(32)))))
}
