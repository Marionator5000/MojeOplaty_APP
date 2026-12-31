package io.github.marionator5000.rachunki.aktualizacje

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.net.InetSocketAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

class PobieraczTest {
    @get:Rule val folder = TemporaryFolder()
    private lateinit var serwer: HttpServer
    private val tresc = ByteArray(300_000) { (it % 251).toByte() }
    private val pobieracz = HttpPobieracz(tylkoHttps = false)

    private fun adres(sciezka: String) = "http://127.0.0.1:${serwer.address.port}$sciezka"

    @Before fun start() {
        serwer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        serwer.createContext("/apk") { it.sendResponseHeaders(200, tresc.size.toLong()); it.responseBody.use { o -> o.write(tresc) } }
        serwer.createContext("/tekst") { it.sendResponseHeaders(200, 0); it.responseBody.use { o -> o.write("zażółć".toByteArray()) } }
        serwer.createContext("/przekierowanie") { it.responseHeaders.add("Location", "/apk"); it.sendResponseHeaders(302, -1); it.close() }
        serwer.createContext("/brak") { it.sendResponseHeaders(404, -1); it.close() }
        serwer.start()
    }

    @After fun stop() = serwer.stop(0)

    private fun blad(akcja: suspend () -> Unit): BladPobierania {
        val wynik = runBlocking { runCatching { akcja() } }.exceptionOrNull()
        assertTrue("oczekiwano BladPobierania, jest $wynik", wynik is BladPobierania)
        return wynik as BladPobierania
    }

    @Test fun `pobiera plik i podaje postęp`() = runBlocking {
        val cel = File(folder.root, "a.apk")
        val postep = mutableListOf<Int>()
        pobieracz.plik(adres("/przekierowanie"), cel, 1_000_000) { postep += it }
        assertArrayEquals(tresc, cel.readBytes())
        assertEquals(100, postep.last())
        assertEquals(postep.sorted().distinct(), postep)
    }

    @Test fun `czyta tekst`() = runBlocking { assertEquals("zażółć", pobieracz.tekst(adres("/tekst"), 1000)) }

    @Test fun `kod błędu jest znany`() = assertEquals(404, blad { pobieracz.tekst(adres("/brak"), 1000) }.kod)

    @Test fun `za duża odpowiedź jest przerywana, a plik znika`() {
        val cel = File(folder.root, "a.apk")
        blad { pobieracz.plik(adres("/apk"), cel, 1000) {} }
        blad { pobieracz.tekst(adres("/apk"), 1000) }
        assertEquals(0, folder.root.listFiles()!!.size)
    }

    @Test fun `urwane połączenie to błąd, a nie krótszy plik`() {
        val gniazdo = ServerSocket(0)
        val watek = thread {
            gniazdo.accept().use {
                it.getInputStream().read(ByteArray(4096))
                it.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 1000\r\n\r\nurwane".toByteArray())
            }
        }
        val cel = File(folder.root, "a.apk")
        blad { pobieracz.plik("http://127.0.0.1:${gniazdo.localPort}/x", cel, 10_000) {} }
        watek.join()
        gniazdo.close()
        assertFalse(cel.exists())
        assertEquals(0, folder.root.listFiles()!!.size)
    }

    @Test fun `brak serwera to błąd bez kodu`() {
        val wolny = ServerSocket(0).use { it.localPort }
        assertEquals(null, blad { pobieracz.tekst("http://127.0.0.1:$wolny/", 10) }.kod)
    }

    @Test fun `domyślnie tylko https`() {
        blad { HttpPobieracz().tekst(adres("/tekst"), 1000) }
    }
}
