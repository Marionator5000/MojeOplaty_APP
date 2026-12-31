package io.github.marionator5000.rachunki.logi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.concurrent.thread

class PlikiLogowTest {
    @get:Rule val folder = TemporaryFolder()

    private fun pliki(maks: Long = 1_000_000, ile: Int = 5) = PlikiLogow(folder.root, maks, ile)

    @Test fun `pusty katalog daje pusty tekst`() = assertEquals("", pliki().wczytaj())

    @Test fun `wpisy wracają w kolejności, także po ponownym otwarciu`() {
        pliki().dopisz("pierwszy\n")
        pliki().dopisz("drugi\n")
        assertEquals("pierwszy\ndrugi\n", pliki().wczytaj())
    }

    @Test fun `najstarszy plik znika, a całość mieści się w limicie`() {
        val p = pliki(maks = 100, ile = 5)
        repeat(100) { p.dopisz("wpis %03d ąę\n".format(it)) }
        val tekst = p.wczytaj()
        assertTrue(folder.root.listFiles()!!.filter { it.isFile }.sumOf { it.length() } <= 500)
        assertEquals(5, folder.root.listFiles()!!.count { it.isFile })
        assertTrue(tekst.endsWith("wpis 099 ąę\n"))
        assertFalse(tekst.contains("wpis 000"))
        assertTrue("uszkodzone znaki", tekst.lines().filter { it.isNotEmpty() }.all { it.matches(Regex("wpis \\d{3} ąę")) })
    }

    @Test fun `wpis większy niż plik jest przycięty, a nie gubiony`() {
        val p = pliki(maks = 100)
        p.dopisz("POCZĄTEK" + "x".repeat(1000) + "\n")
        assertTrue(p.wczytaj().startsWith("POCZĄTEK"))
        assertTrue(p.wczytaj().toByteArray().size <= 100)
    }

    @Test fun `najnowsze bierze koniec i zaczyna od pełnego wiersza`() {
        val p = pliki()
        repeat(100) { p.dopisz("wpis %03d\n".format(it)) }
        val tekst = p.najnowsze(50)
        assertTrue(tekst.length <= 50)
        assertTrue(tekst, tekst.startsWith("wpis "))
        assertTrue(tekst.endsWith("wpis 099\n"))
    }

    @Test fun `pełne 5 MB da się wczytać, a kopia bierze najnowsze 100 000 znaków`() {
        val p = pliki()
        val porcja = (1..1000).joinToString("") { "2026-12-31 10:00:00.000 INFO test wiersz %04d %s\n".format(it, "x".repeat(50)) }
        repeat(60) { p.dopisz(porcja) }
        p.dopisz("2026-12-31 10:00:01.000 ERROR test ostatni\n")
        val calosc = p.wczytaj()
        assertTrue("${calosc.length}", calosc.length in 4_000_000..5_000_000)
        assertEquals(Poziom.ERROR, podzielNaWpisy(calosc).last().poziom)
        val kopia = p.najnowsze(100_000)
        assertTrue(kopia.length in 99_000..100_000)
        assertTrue(kopia.startsWith("2026-12-31") && kopia.endsWith("ostatni\n"))
    }

    @Test fun `najnowsze zwraca całość, gdy jest krótka`() {
        val p = pliki()
        p.dopisz("jedyny\n")
        assertEquals("jedyny\n", p.najnowsze(100_000))
    }

    @Test fun `kosz przywraca wszystko razem z wpisami dodanymi później`() {
        val p = pliki(maks = 30)
        repeat(5) { p.dopisz("stary wpis $it\n") }
        val przed = p.wczytaj()
        p.odlozDoKosza()
        assertEquals("", p.wczytaj())
        p.dopisz("nowy\n")
        p.przywrocZKosza()
        assertEquals(przed + "nowy\n", p.wczytaj())
    }

    @Test fun `opróżniony kosz niczego nie przywraca`() {
        val p = pliki()
        p.dopisz("a\n")
        p.odlozDoKosza()
        p.oproznijKosz()
        p.przywrocZKosza()
        assertEquals("", p.wczytaj())
    }

    @Test fun `wątki nie mieszają wierszy`() {
        val p = pliki()
        listOf("A", "B", "C").map { z -> thread { repeat(200) { p.dopisz(z.repeat(40) + "\n") } } }.forEach { it.join() }
        val wiersze = p.wczytaj().lines().filter { it.isNotEmpty() }
        assertEquals(600, wiersze.size)
        assertTrue(wiersze.all { w -> w.length == 40 && w.toSet().size == 1 })
    }
}
