package com.example.tvapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Сессия LimeHD обязана быть одна на установку — иначе сервер отвергает HLS-запросы плеера. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LimeHdSessionTest {

    private val context get() = RuntimeEnvironment.getApplication()

    @Test
    fun sessionIdIsStableAcrossInstances() {
        val first = AppPreferences(context).limehdSessionId
        val second = AppPreferences(context).limehdSessionId

        assertEquals(first, second)
        assertNotNull(first)
    }

    @Test
    fun allClientsShareSameSessionHeader() {
        val a = LimeHdClient(context)
        val b = LimeHdClient(context)

        assertEquals(
            a.playerRequestHeaders()["X-Session-ID"],
            b.playerRequestHeaders()["X-Session-ID"]
        )
        assertEquals(AppPreferences(context).limehdSessionId, a.playerRequestHeaders()["X-Session-ID"])
    }
}
