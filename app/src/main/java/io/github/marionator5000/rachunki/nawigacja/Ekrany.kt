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
