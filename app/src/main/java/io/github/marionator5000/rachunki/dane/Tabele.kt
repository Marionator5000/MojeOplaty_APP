package io.github.marionator5000.rachunki.dane

import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import kotlinx.serialization.Serializable

// Kwoty są w groszach, ceny w stutysięcznych złotego, ilości w tysięcznych jednostki. Daty to rrrr-mm-dd, miesiące rrrr-mm.
// Te same klasy trafiają do pliku kopii, więc zmiana pola wymaga nowej wersji bazy i formatu.

@Serializable
@Entity("kategoria", indices = [Index("nazwa", unique = true)])
data class Kategoria(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val nazwa: String,
    val kolejnosc: Int,
    val kolor: Int,
)

enum class SkadKwota { STALA, Z_RACHUNKU, Z_POZYCJAMI }

/** [vat] w procentach; null oznacza ceny brutto. [coIleMiesiecy] null oznacza opłatę nieregularną. */
@Serializable
@Entity(
    "oplata",
    foreignKeys = [ForeignKey(Kategoria::class, ["id"], ["kategoria"])],
    indices = [Index("kategoria"), Index("nazwa", unique = true)],
)
data class Oplata(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val kategoria: Long,
    val nazwa: String,
    val skadKwota: SkadKwota,
    val zwrot: Boolean = false,
    val stanyLicznikow: Boolean = false,
    val jednostka: String? = null,
    val vat: Int? = null,
    val coIleMiesiecy: Int? = null,
    val dzien: Int? = null,
    val przypomnienieDni: Int? = null,
    val pierwszyMiesiac: String? = null,
    val ostatniMiesiac: String? = null,
)

/** Stała kwota, obowiązująca od danego miesiąca do następnej zmiany. */
@Serializable
@Entity(
    "kwota_oplaty",
    foreignKeys = [ForeignKey(Oplata::class, ["id"], ["oplata"], ForeignKey.CASCADE)],
    indices = [Index("oplata", "odMiesiaca", unique = true)],
)
data class KwotaOplaty(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val oplata: Long,
    val odMiesiaca: String,
    val kwota: Long,
)

/** [pozycjeZgodne] null oznacza rachunek bez pozycji. Rachunki z arkusza nie mają terminu ani daty zapłaty. */
@Serializable
@Entity(
    "rachunek",
    foreignKeys = [ForeignKey(Oplata::class, ["id"], ["oplata"])],
    indices = [Index("oplata", "miesiac"), Index("miesiac")],
)
data class Rachunek(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val oplata: Long,
    val miesiac: String,
    val kwota: Long,
    val zaplacony: Boolean,
    val termin: String? = null,
    val dataZaplaty: String? = null,
    val pozycjeZgodne: Boolean? = null,
    val uwaga: String? = null,
)

@Serializable
@Entity("zuzycie", foreignKeys = [ForeignKey(Rachunek::class, ["id"], ["rachunek"], ForeignKey.CASCADE)])
data class Zuzycie(
    @PrimaryKey val rachunek: Long,
    val okresOd: String?,
    val okresDo: String?,
    val ilosc: Long,
)

@Serializable
@Entity("odczyt_wody", foreignKeys = [ForeignKey(Rachunek::class, ["id"], ["rachunek"], ForeignKey.CASCADE)])
data class OdczytWody(
    @PrimaryKey val rachunek: Long,
    val ciepla: Long,
    val zimna: Long,
    val stanCieplej: Long? = null,
    val stanZimnej: Long? = null,
)

enum class RodzajPozycji {
    ENERGIA, SIECIOWA_ZMIENNA, JAKOSCIOWA, OZE, KOGENERACYJNA, ABONAMENTOWA, SIECIOWA_STALA, PRZEJSCIOWA, MOCOWA,
    WODA_I_SCIEKI, PODGRZANIE, INNA,
}

enum class SposobLiczenia { ZA_JEDNOSTKE, ZA_MIESIAC, JEDNORAZOWO }

enum class Zrodlo { Z_FAKTURY, WYLICZONA }

/** [ilosc] i [cena] są puste, gdy znana jest tylko wartość. [vat] w procentach; null oznacza cenę brutto. */
@Serializable
@Entity(
    "pozycja",
    foreignKeys = [ForeignKey(Rachunek::class, ["id"], ["rachunek"], ForeignKey.CASCADE)],
    indices = [Index("rachunek")],
)
data class Pozycja(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val rachunek: Long,
    val kolejnosc: Int,
    val nazwa: String,
    val rodzaj: RodzajPozycji,
    val sposob: SposobLiczenia,
    val odDnia: String?,
    val doDnia: String?,
    val ilosc: Long?,
    val cena: Long?,
    val wartosc: Long,
    val vat: Int?,
    val zrodlo: Zrodlo,
)

/** Cała zawartość bazy, w kolejności identyfikatorów. */
@Serializable
data class Dane(
    val kategorie: List<Kategoria> = emptyList(),
    val oplaty: List<Oplata> = emptyList(),
    val kwotyOplat: List<KwotaOplaty> = emptyList(),
    val rachunki: List<Rachunek> = emptyList(),
    val zuzycia: List<Zuzycie> = emptyList(),
    val odczytyWody: List<OdczytWody> = emptyList(),
    val pozycje: List<Pozycja> = emptyList(),
)
