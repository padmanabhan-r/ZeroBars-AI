@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package site.hammerlimbo.zerobars.core.ai

import androidx.test.core.app.ApplicationProvider
import com.google.firebase.ai.InferenceMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class AiRouterTest {
    @Test fun quotaIsNotMistakenForEveryError() {
        // Every Firebase AI error names ":generateContent"; a loose "rate" pattern used to call all of them quota.
        val e = RuntimeException("Request to :generateContent failed: Unable to resolve host")
        assertEquals(AiFailure.OFFLINE, AiRouter.classify(e, InferenceMode.ONLY_IN_CLOUD))
        assertEquals(AiFailure.QUOTA, AiRouter.classify(RuntimeException("429 RESOURCE_EXHAUSTED"), InferenceMode.ONLY_IN_CLOUD))
    }

    @Test fun appCheckAndBusyAreTheirOwnStates() {
        assertEquals(AiFailure.APP_CHECK, AiRouter.classify(RuntimeException("Firebase App Check token is invalid"), null))
        assertEquals(AiFailure.BUSY, AiRouter.classify(RuntimeException("ErrorCode.BUSY"), InferenceMode.ONLY_ON_DEVICE))
        assertTrue(AiRouter.isCloudBusy(RuntimeException("503 model is overloaded")))
        assertFalse(AiRouter.isCloudBusy(RuntimeException("429 quota exceeded")))
    }

    @Test fun noDeviceModelOnlyOnDeviceSaysSo() {
        val e = RuntimeException("FirebaseAIOnDeviceNotAvailableException")
        assertEquals(AiFailure.NO_DEVICE_MODEL, AiRouter.classify(e, InferenceMode.ONLY_ON_DEVICE))
    }

    @Test fun modelJsonToleratesFencesAndRejectsJunk() {
        assertNotNull(ModelJson.objectOrNull("```json\n{\"a\":\"b\",\"c\":1}\n```"))
        assertNotNull(ModelJson.objectOrNull("Sure! {\"answer\":\"x\"} hope that helps"))
        assertNull(ModelJson.objectOrNull("{\"answer\": \"cut off"))
        assertNull(ModelJson.objectOrNull("no json here"))
    }

    @Test fun budgetStopsAtTheDailyShareAndResetsNextDay() {
        var day = LocalDate.of(2026, 11, 28)
        val b = CloudBudget(ApplicationProvider.getApplicationContext(), perDay = 2) { day }
        assertTrue(b.tryTake()); assertTrue(b.tryTake()); assertFalse(b.tryTake())
        day = day.plusDays(1)
        assertTrue(b.tryTake())
        assertEquals(1, b.usedToday())
    }
}
