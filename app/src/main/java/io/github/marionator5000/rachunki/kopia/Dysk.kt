package io.github.marionator5000.rachunki.kopia

import kotlinx.serialization.json.JsonObject
import java.io.InputStream
import java.time.Instant

/**
 * Kopie na Dysku właściciela. Szukamy ich po nazwie, a nie po folderze, więc przeniesienie folderu ich nie ukryje.
 * [przedrostek] odróżnia build testowy: oba widzą te same pliki, bo należą do jednego projektu Google.
 */
class Dysk(private val zgoda: ZgodaGoogle, private val klient: KlientDysku, private val folder: String, private val przedrostek: String) {
    private val wzorNazwy = Regex("^${Regex.escape(przedrostek)}-\\d{4}-\\d{2}-\\d{2}-\\d{4}\\.json$")

    /** Od najnowszej. */
    suspend fun kopie(): List<KopiaNaDysku> = zTokenem { token ->
        klient.szukaj(token, "name contains '$przedrostek-' and mimeType = '$TYP_KOPII'").mapNotNull(::kopia).sortedByDescending { it.utworzono }
    }

    suspend fun wyslijKopie(nazwa: String, tresc: String, rachunkow: Int) = zTokenem { token ->
        klient.wyslij(token, folder(token), nazwa, TYP_KOPII, tresc.toByteArray(), mapOf(RACHUNKOW to "$rachunkow"))
        Unit
    }

    /** Najpierw nowy plik, potem usunięcie starego, więc tabela nigdy nie znika. */
    suspend fun wyslijCsv(tresc: String) = zTokenem { token ->
        val nazwa = "$przedrostek.csv"
        val stare = klient.szukaj(token, "name = '$nazwa' and mimeType = '$TYP_CSV'")
        klient.wyslij(token, folder(token), nazwa, TYP_CSV, tresc.toByteArray())
        stare.mapNotNull { it.tekst("id") }.forEach { klient.usun(token, it) }
    }

    suspend fun pobierz(id: String): InputStream = zTokenem { klient.pobierz(it, id) }

    suspend fun usun(id: String) = zTokenem { klient.usun(it, id) }

    suspend fun konto(): String? = zTokenem { klient.konto(it) }

    fun nazwaKopii(znacznik: String) = "$przedrostek-$znacznik.json"

    private suspend fun folder(token: String): String =
        klient.szukaj(token, "name = '$folder' and mimeType = '${KlientDysku.TYP_FOLDERU}'").minByOrNull { it.tekst("createdTime").orEmpty() }?.tekst("id")
            ?: klient.nowyFolder(token, folder)

    private fun kopia(plik: JsonObject): KopiaNaDysku? {
        val nazwa = plik.tekst("name")?.takeIf(wzorNazwy::matches) ?: return null
        val utworzono = runCatching { Instant.parse(plik.tekst("createdTime")) }.getOrNull() ?: return null
        return KopiaNaDysku(plik.tekst("id") ?: return null, nazwa, utworzono, (plik["appProperties"] as? JsonObject)?.tekst(RACHUNKOW)?.toIntOrNull())
    }

    /** Token może wygasnąć w każdej chwili, więc po odmowie bierzemy nowy i próbujemy jeszcze raz. */
    private suspend fun <T> zTokenem(praca: suspend (String) -> T): T {
        val token = token()
        return try {
            praca(token)
        } catch (e: BladDysku) {
            if (e.powod != PowodBleduDysku.BRAK_DOSTEPU) throw e
            zgoda.uniewaznij(token)
            praca(token())
        }
    }

    private suspend fun token(): String = when (val w = zgoda.token()) {
        is WynikZgody.Token -> w.wartosc
        is WynikZgody.PotrzebnaZgoda -> throw BrakZgodyGoogle(w.okno, "potrzebna zgoda")
        is WynikZgody.Niedostepna -> throw BrakZgodyGoogle(null, w.powod)
    }

    private companion object {
        const val TYP_KOPII = "application/json"
        const val TYP_CSV = "text/csv"
        const val RACHUNKOW = "rachunkow"
    }
}
