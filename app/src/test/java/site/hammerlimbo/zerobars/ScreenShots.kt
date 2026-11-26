package site.hammerlimbo.zerobars

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import site.hammerlimbo.zerobars.core.design.ZeroBarsTheme
import site.hammerlimbo.zerobars.feature.home.HomeScreen
import site.hammerlimbo.zerobars.feature.trail.TrailShell
import site.hammerlimbo.zerobars.feature.trail.TrailTab

/**
 * Renders the real Compose screens on the JVM at the Galaxy S25's size (412 x 892 dp) into app/build/shots.
 * Run: ./gradlew :app:testDebugUnitTest --tests '*ScreenShots*'
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h892dp-xxhdpi", application = ZeroBarsApp::class)
class ScreenShots {
    @get:Rule val compose = createComposeRule()

    private val container get() = (ApplicationProvider.getApplicationContext<ZeroBarsApp>()).container

    private fun shot(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        kotlinx.coroutines.runBlocking { container.trips.load() }
        compose.setContent { ZeroBarsTheme(dark = dark) { content() } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/shots/$name.png")
    }

    @Test fun home() = shot("01-home") { HomeScreen(container, openTrail = {}, dialEmergency = {}) }
    @Test fun homeDark() = shot("01-home-dark", dark = true) { HomeScreen(container, openTrail = {}, dialEmergency = {}) }
    @Test fun trips() = shot("02-trips") { TrailShell(container, TrailTab.Trips, onExit = {}, dialEmergency = {}) }
    @Test fun triage() = shot("05-triage") { TrailShell(container, TrailTab.Triage, onExit = {}, dialEmergency = {}) }
    @Test fun sos() = shot("06-sos") { TrailShell(container, TrailTab.Sos, onExit = {}, dialEmergency = {}) }
}
