package io.github.marionator5000.rachunki.logi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class DziennikTest {
    @get:Rule val folder = TemporaryFolder()
    private val zegar = Clock.fixed(Instant.parse("2026-12-31T17:41:07.123Z"), ZoneId.of("Europe/Warsaw"))
    private val domyslny = Thread.getDefaultUncaughtExceptionHandler()

    @After fun sprzatnij() = Thread.setDefaultUncaughtExceptionHandler(domyslny)

    @Test fun `wpis ma czas, poziom, moduł i treść`() {
        val pliki = PlikiLogow(folder.root)
        val d = PlikowyDziennik(pliki, zegar)
        d.info("start", "aplikacja uruchomiona")
        d.ostrzez("sieć", "brak odpowiedzi")
        d.poczekaj()
        assertEquals(
            "2026-12-31 18:41:07.123 INFO start aplikacja uruchomiona\n" +
                "2026-12-31 18:41:07.123 WARN sieć brak odpowiedzi\n",
            pliki.wczytaj(),
        )
    }

    @Test fun `błąd ma pełny ślad, a treść jest cenzurowana`() {
        val pliki = PlikiLogow(folder.root)
        val d = PlikowyDziennik(pliki, zegar)
        d.blad("baza", "zapis 12,50 zł", IllegalStateException("jan@example.com", RuntimeException("przyczyna")))
        d.poczekaj()
        val log = pliki.wczytaj()
        assertTrue(log, log.contains("Caused by: java.lang.RuntimeException: przyczyna"))
        assertTrue(log, log.contains("DziennikTest.kt:"))
        assertFalse(log, log.contains("jan@example.com") || log.contains("12,50"))
    }

    @Test fun `wiele wierszy w treści nie udaje osobnych wpisów`() {
        val pliki = PlikiLogow(folder.root)
        val d = PlikowyDziennik(pliki, zegar)
        d.info("a", "raz\n2026-12-31 18:41:07.123 ERROR b dwa")
        d.poczekaj()
        assertEquals(1, podzielNaWpisy(pliki.wczytaj()).size)
    }

    @Test fun `podział łączy ślad z jego błędem`() {
        val wpisy = podzielNaWpisy(
            "2026-12-31 18:41:07.123 INFO start x\n2026-12-31 18:41:07.124 ERROR baza y\njava.lang.Error\n\tat a.b(C.kt:1)\n",
        )
        assertEquals(listOf(Poziom.INFO, Poziom.ERROR), wpisy.map { it.poziom })
        assertTrue(wpisy[1].tekst.endsWith("\tat a.b(C.kt:1)"))
    }

    @Test fun `awaria trafia do logu i do znacznika, a poprzedni handler ją dostaje`() {
        val pliki = PlikiLogow(folder.newFolder("logi"))
        val awarie = Awarie(File(folder.root, "awaria.txt"), pliki, zegar)
        var dostal: Throwable? = null
        Thread.setDefaultUncaughtExceptionHandler { _, e -> dostal = e }
        awarie.zainstaluj()
        val blad = IllegalStateException("anna@example.com", RuntimeException("głębiej"))
        val watek = Thread { throw blad }
        watek.start()
        watek.join()
        assertSame(blad, dostal)
        val tekst = awarie.oczekujaca()!!
        assertTrue(tekst, tekst.contains("Caused by: java.lang.RuntimeException: głębiej"))
        assertFalse(tekst, tekst.contains("anna@example.com"))
        assertTrue(pliki.wczytaj().contains("ERROR awaria"))
        awarie.obejrzana()
        assertNull(awarie.oczekujaca())
    }

    @Test fun `błąd zapisu nie zasłania awarii`() {
        val zajete = folder.newFile("nie-katalog")
        val awarie = Awarie(File(zajete, "awaria.txt"), PlikiLogow(File(zajete, "logi")), zegar)
        var dostal: Throwable? = null
        Thread.setDefaultUncaughtExceptionHandler { _, e -> dostal = e }
        awarie.zainstaluj()
        val blad = RuntimeException("pierwotny")
        Thread { throw blad }.apply { start(); join() }
        assertSame(blad, dostal)
        assertNull(awarie.oczekujaca())
    }

    @Test fun `wpisy sprzed awarii nie giną w kolejce`() {
        val pliki = PlikiLogow(folder.newFolder("logi"))
        val d = PlikowyDziennik(pliki, zegar)
        val awarie = Awarie(File(folder.root, "awaria.txt"), pliki, zegar, przedZapisem = { d.poczekaj() })
        repeat(200) { d.info("ekran", "krok $it") }
        awarie.zapisz("main", RuntimeException("koniec"))
        val log = pliki.wczytaj()
        assertTrue(log.indexOf("krok 199") in 0 until log.indexOf("ERROR awaria"))
    }

    @Test fun `nagłówek ma wszystko, co potrzebne`() {
        val n = naglowek(
            InfoOAplikacji("Moje Opłaty", "0.001", 1, "github", "samsung SM-X730", "17 (API 37)"),
            ZonedDateTime.now(zegar),
        )
        for (x in listOf("Moje Opłaty", "0.001", "versionCode 1", "github", "samsung SM-X730", "Android 17 (API 37)", "2026-12-31 18:41", "Europe/Warsaw")) {
            assertTrue("brak: $x w $n", n.contains(x))
        }
    }
}
