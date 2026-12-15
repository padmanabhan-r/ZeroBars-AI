package site.hammerlimbo.zerobars.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.hammerlimbo.zerobars.feature.assistant.Routing

/** A phone whose AICore hasn't fetched Gemini Nano yet must never be told it has no on-device AI. */
class DeviceStatusTest {
    @Test fun noAicoreMeansNoOnDeviceAi() =
        assertEquals(DeviceStatus.UNAVAILABLE, withoutModel(aicoreInstalled = false, aicoreEnabled = false))

    @Test fun aicoreWithoutItsModelIsStillSettingUp() =
        assertEquals(DeviceStatus.NOT_READY, withoutModel(aicoreInstalled = true, aicoreEnabled = true))

    @Test fun aicoreTurnedOffAsksToTurnItOn() =
        assertEquals(DeviceStatus.AICORE_OFF, withoutModel(aicoreInstalled = true, aicoreEnabled = false))

    @Test fun settingUpNeverSaysNoAi() {
        val words = statusWords(DeviceStatus.NOT_READY, 0)
        assertFalse(words, words.contains("No on-device AI"))
        assertTrue(words, words.contains("setting up"))
        assertFalse(Routing.deviceBlocked(DeviceStatus.NOT_READY)!!.contains("has no on-device AI"))
        assertFalse(Routing.deviceBlocked(DeviceStatus.AICORE_OFF)!!.contains("has no on-device AI"))
    }

    @Test fun everyNotReadyStateHasSomethingToTap() {
        assertEquals("Which phones?", statusLink(DeviceStatus.UNAVAILABLE))
        assertEquals("What now?", statusLink(DeviceStatus.NOT_READY))
        assertEquals("Turn on", statusLink(DeviceStatus.AICORE_OFF))
        assertNull(statusLink(DeviceStatus.AVAILABLE))
    }
}
