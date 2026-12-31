package io.github.marionator5000.rachunki.nawigacja

import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import io.github.marionator5000.rachunki.R
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

@Serializable
sealed interface Ekran : NavKey {
    @Serializable data object Platnosci : Ekran
    @Serializable data object Rok : Ekran
    @Serializable data object Analiza : Ekran
    @Serializable data object Oplaty : Ekran
    @Serializable data object Ustawienia : Ekran
    @Serializable data object Logi : Ekran
    @Serializable data class WczytajPlik(val uri: String) : Ekran
    @Serializable data class WczytajKopie(val id: String) : Ekran

    /** Z tabeli wiadomo tylko, która opłata i miesiąc. [id] wskazuje rachunek, gdy jest ich w miesiącu kilka. */
    @Serializable data class Rachunek(val oplata: Long, val miesiac: String, val id: Long? = null) : Ekran

    /**
     * Bez parametrów, bo adres pliku zawiera jego nazwę. Nie `simpleName`: po R8 daje ono „Ekran$Rok”,
     * bo znika informacja o klasach zagnieżdżonych.
     */
    val nazwaWLogu: String get() = javaClass.name.substringAfterLast('$').lowercase()
}

/**
 * Jawna lista ekranów do zapisania przy obrocie i zamknięciu przez system. Bez niej biblioteka szuka klas
 * po nazwie, a R8 może je usunąć i błąd pojawiłby się dopiero w wydaniu.
 */
val ZapisEkranow = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(Ekran.Platnosci::class, Ekran.Platnosci.serializer())
            subclass(Ekran.Rok::class, Ekran.Rok.serializer())
            subclass(Ekran.Analiza::class, Ekran.Analiza.serializer())
            subclass(Ekran.Oplaty::class, Ekran.Oplaty.serializer())
            subclass(Ekran.Ustawienia::class, Ekran.Ustawienia.serializer())
            subclass(Ekran.Logi::class, Ekran.Logi.serializer())
            subclass(Ekran.WczytajPlik::class, Ekran.WczytajPlik.serializer())
            subclass(Ekran.WczytajKopie::class, Ekran.WczytajKopie.serializer())
            subclass(Ekran.Rachunek::class, Ekran.Rachunek.serializer())
        }
    }
}

enum class Zakladka(val ekran: Ekran, @param:StringRes val nazwa: Int) {
    PLATNOSCI(Ekran.Platnosci, R.string.zakladka_platnosci),
    ROK(Ekran.Rok, R.string.zakladka_rok),
    ANALIZA(Ekran.Analiza, R.string.zakladka_analiza),
    OPLATY(Ekran.Oplaty, R.string.zakladka_oplaty),
    USTAWIENIA(Ekran.Ustawienia, R.string.zakladka_ustawienia),
}
