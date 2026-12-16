package site.hammerlimbo.zerobars

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import site.hammerlimbo.zerobars.core.ai.DeviceStatus
import site.hammerlimbo.zerobars.core.design.ZeroBarsTheme
import site.hammerlimbo.zerobars.core.prefs.Prefs.ModelChoice
import site.hammerlimbo.zerobars.feature.home.HomeScreen

/** The home header with "On this phone" picked, at a narrow width and with larger system text. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w384dp-h832dp-xxhdpi", application = ZeroBarsApp::class)
class HeaderFitShots {
    @get:Rule val compose = createComposeRule()
    private val container get() = ApplicationProvider.getApplicationContext<ZeroBarsApp>().container

    private fun shot(name: String, scale: Float) {
        RuntimeEnvironment.setFontScale(scale)
        container.ai.injectStatus(DeviceStatus.AVAILABLE)
        container.prefs.setAssistantModel(ModelChoice.Device)
        compose.setContent { ZeroBarsTheme { HomeScreen(container, openTrail = {}, dialEmergency = {}) } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/shots/fit-$name.png")
    }

    @Test fun normal() = shot("100", 1.0f)
    @Test fun larger() = shot("115", 1.15f)
    @Test fun largest() = shot("130", 1.3f)
}
