package io.github.marionator5000.rachunki.kopia

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationClient
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Dostęp wyłącznie do plików, które utworzyła ta aplikacja. */
const val ZAKRES_DYSKU = "https://www.googleapis.com/auth/drive.file"

sealed interface WynikZgody {
    /** Token żyje tylko w pamięci i nie pokazuje się w tekście, więc nie trafi przypadkiem do logu. */
    class Token(val wartosc: String) : WynikZgody {
        override fun toString() = "Token"
    }

    data class PotrzebnaZgoda(val okno: PendingIntent) : WynikZgody

    data class Niedostepna(val powod: String) : WynikZgody
}

interface ZgodaGoogle {
    /** Nigdy nie pokazuje okna. Gdy zgoda jest już udzielona, działa też w tle. */
    suspend fun token(): WynikZgody

    /** Wynik okna zgody. Rezygnacja użytkownika to [WynikZgody.Niedostepna]. */
    fun poOknie(dane: Intent?): WynikZgody

    /** Google trzyma token w pamięci podręcznej, więc odrzucony trzeba z niej usunąć. */
    suspend fun uniewaznij(token: String)
}

class UslugiGoogle(private val klient: AuthorizationClient) : ZgodaGoogle {
    constructor(context: Context) : this(Identity.getAuthorizationClient(context))

    override suspend fun token(): WynikZgody = try {
        val prosba = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(ZAKRES_DYSKU))).build()
        ocen(klient.authorize(prosba).poczekaj())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        niedostepna(e)
    }

    override suspend fun uniewaznij(token: String) {
        // Nieudane czyszczenie skończy się najwyżej ponownym 401.
        runCatching { klient.clearToken(ClearTokenRequest.builder().setToken(token).build()).poczekaj() }
    }

    override fun poOknie(dane: Intent?): WynikZgody = try {
        ocen(klient.getAuthorizationResultFromIntent(dane))
    } catch (e: Exception) {
        niedostepna(e)
    }

    /** Usługi Google działają poza aplikacją i mogą rzucić cokolwiek. Treść błędu bywa z adresem konta, więc jej nie ma. */
    private fun niedostepna(e: Exception) = WynikZgody.Niedostepna(e.javaClass.simpleName + if (e is ApiException) " ${e.statusCode}" else "")

    private fun ocen(wynik: AuthorizationResult): WynikZgody {
        val okno = wynik.pendingIntent
        val token = wynik.accessToken
        return when {
            wynik.hasResolution() && okno != null -> WynikZgody.PotrzebnaZgoda(okno)
            token == null -> WynikZgody.Niedostepna("brak tokenu")
            ZAKRES_DYSKU !in wynik.grantedScopes -> WynikZgody.Niedostepna("zgoda bez dostępu do Dysku")
            else -> WynikZgody.Token(token)
        }
    }
}

/** [okno] jest puste, gdy zgody nie da się teraz uzyskać, np. bez usług Google. */
class BrakZgodyGoogle(val okno: PendingIntent?, opis: String) : IOException(opis)

/** Domyślnie wynik przychodzi przez główny wątek. Kopia w tle nie może na nim polegać, więc odbieramy go od razu. */
private suspend fun <T> Task<T>.poczekaj(): T = suspendCancellableCoroutine { dalej ->
    val odRazu = Executor(Runnable::run)
    addOnSuccessListener(odRazu) { dalej.resume(it) }
    addOnFailureListener(odRazu) { dalej.resumeWithException(it) }
}
