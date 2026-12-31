package io.github.marionator5000.rachunki.kopia

import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationClient
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Status
import com.google.android.gms.tasks.Tasks
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

/** Usługi Google mogą zawieść na wiele sposobów. Żaden nie może zamknąć aplikacji. */
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class ZgodaGoogleTest {
    private fun zgoda(blad: Exception, odRazu: Boolean) = UslugiGoogle(
        Proxy.newProxyInstance(javaClass.classLoader, arrayOf(AuthorizationClient::class.java)) { _, _, _ ->
            if (odRazu) throw blad else Tasks.forException<Any>(blad)
        } as AuthorizationClient,
    )

    @Test fun `każdy błąd usług Google staje się wynikiem`() = runBlocking {
        assertEquals(WynikZgody.Niedostepna("ApiException 10"), zgoda(ApiException(Status(10)), false).token())
        for (odRazu in listOf(true, false)) {
            assertEquals(WynikZgody.Niedostepna("IllegalStateException"), zgoda(IllegalStateException("x"), odRazu).token())
            assertEquals(WynikZgody.Niedostepna("SecurityException"), zgoda(SecurityException("osoba@example.com"), odRazu).token())
            zgoda(IllegalStateException("x"), odRazu).uniewaznij("t")
        }
        assertEquals(WynikZgody.Niedostepna("NullPointerException"), zgoda(NullPointerException(), true).poOknie(null))
        assertEquals(WynikZgody.Niedostepna("ApiException 16"), zgoda(ApiException(Status(16)), true).poOknie(Intent()))
    }
}
