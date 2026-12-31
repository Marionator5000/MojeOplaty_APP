package io.github.marionator5000.rachunki.kopia

import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker.Result
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.marionator5000.rachunki.MojeOplatyApp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PracaKopiiTest {
    private val app = ApplicationProvider.getApplicationContext<MojeOplatyApp>()

    @Before fun start() = WorkManagerTestInitHelper.initializeTestWorkManager(app)

    private fun czekajace() = WorkManager.getInstance(app).getWorkInfosForUniqueWork(PlanWorkManager.NAZWA).get().filter { it.state == WorkInfo.State.ENQUEUED }

    @Test fun `seria zmian zostawia jedną pracę, która czeka na internet`() {
        val plan = PlanWorkManager(app)
        repeat(3) { plan.zaPiecMinut() }
        val praca = czekajace().single()
        assertEquals(NetworkType.CONNECTED, praca.constraints.requiredNetworkType)
        assertEquals(300_000, praca.initialDelayMillis)
        plan.jesliNieMa()
        assertEquals("start aplikacji nie rusza czekającej pracy", praca.id, czekajace().single().id)
    }

    @Test fun `pusta baza kończy pracę bez błędu`() = runBlocking {
        assertEquals(Result.success(), TestListenableWorkerBuilder<PracaKopii>(app).build().doWork())
    }

    @Test fun `po nieobejrzanej awarii praca czeka i nie rusza aplikacji`() = runBlocking {
        app.logi.awarie.zapisz("main", IllegalStateException("celowa"))
        assertEquals(Result.retry(), TestListenableWorkerBuilder<PracaKopii>(app).build().doWork())
        assertFalse(app.kontenerDziala)
    }
}
