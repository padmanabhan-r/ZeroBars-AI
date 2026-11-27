package site.hammerlimbo.zerobars

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import site.hammerlimbo.zerobars.core.design.ZeroBarsTheme
import site.hammerlimbo.zerobars.core.geo.Fix
import site.hammerlimbo.zerobars.core.journal.Entry
import site.hammerlimbo.zerobars.core.trip.LatLon
import site.hammerlimbo.zerobars.core.triage.TriagePath
import site.hammerlimbo.zerobars.feature.home.HomeScreen
import site.hammerlimbo.zerobars.feature.trail.TrailShell
import site.hammerlimbo.zerobars.feature.trail.TrailTab
import site.hammerlimbo.zerobars.feature.trail.TriageQuestion
import site.hammerlimbo.zerobars.feature.trail.TriageResult

/**
 * Store screenshots from the real screens, at Play's sizes: phone 1236 x 2472 (2:1), 7-inch 1224 x 2176 and
 * 10-inch 1602 x 2848 (both 9:16). Run: STORE_SHOTS=1 ./gradlew :app:testDebugUnitTest --tests '*StoreShots*'
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = ZeroBarsApp::class)
class StoreShots {
    @get:Rule val compose = createComposeRule()
    private val c get() = ApplicationProvider.getApplicationContext<ZeroBarsApp>().container

    private fun scene() = kotlinx.coroutines.runBlocking {
        c.trips.load()
        c.ai.injectStatus(site.hammerlimbo.zerobars.core.ai.DeviceStatus.AVAILABLE)
        c.location.inject(Fix(LatLon(49.381412, -122.942104), 8f, 345f, System.currentTimeMillis()))
        DemoChat.seed(c)
        c.triageHandoff.value = TriageHandoff("ankle, possible fracture", listOf("Can't walk", "Awake"), System.currentTimeMillis())
        if (c.journal.entries.value.isEmpty()) {
            val now = System.currentTimeMillis()
            c.journal.add(Entry("1", "ask", "mount-seymour", now - 300_000, "Water nearby?", "Sugar Bowl Pond is 0.3 km away, but it is standing water: treat it before drinking. The car park, 1.8 km back, is the sure source.", "MEDIUM", false, "ON_DEVICE", 1400))
            c.journal.add(Entry("2", "ask", "mount-seymour", now - 200_000, "Time to turn back?", "Turn back by 16:25 to reach the car park before sunset at 17:17.", "HIGH", false, "ON_DEVICE", 1100))
            c.journal.add(Entry("3", "ask", "mount-seymour", now - 60_000, "Will the fog lift before dark?", "I can't tell from here. Your pack's forecast has low cloud clearing by midday.", "LOW", true, "ON_DEVICE", 1300, prompt = "x", recheckState = "queued"))
        }
    }

    private fun shot(dir: String, name: String, content: @Composable () -> Unit) {
        assumeTrue(System.getenv("STORE_SHOTS") == "1")
        scene()
        compose.setContent { ZeroBarsTheme(dark = false) { content() } }
        compose.waitForIdle(); Thread.sleep(700); compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/store/$dir/$name.png")
    }

    @Test @Config(qualifiers = "w412dp-h824dp-xxhdpi") fun phone1() = shot("phone", "1-home") { HomeScreen(c, {}, {}) }
    @Test @Config(qualifiers = "w412dp-h824dp-xxhdpi") fun phone2() { val t = c.triageTree; shot("phone", "2-triage-question") {
        var p = TriagePath.start(t, t.situation("sprain")!!); listOf("Yes", "No").forEach { l -> p = p.choose(t, p.current(t).options.first { it.label == l }) }
        TriageQuestion(c, false, t, p, p.current(t), "Ana slipped on wet rock, her ankle is swelling", true, {}) {} } }
    @Test @Config(qualifiers = "w412dp-h824dp-xxhdpi") fun phone3() { val t = c.triageTree; shot("phone", "3-triage-result") {
        var p = TriagePath.start(t, t.situation("sprain")!!); listOf("Yes", "No", "Yes").forEach { l -> p = p.choose(t, p.current(t).options.first { it.label == l }) }
        TriageResult(c, false, t, p, p.current(t), "Ana slipped on wet rock, her ankle is swelling", {}, {}, {}) } }
    @Test @Config(qualifiers = "w412dp-h824dp-xxhdpi") fun phone4() = shot("phone", "4-sos") { TrailShell(c, TrailTab.Sos, {}, {}) }
    @Test @Config(qualifiers = "w412dp-h824dp-xxhdpi") fun phone5() = shot("phone", "5-map") { TrailShell(c, TrailTab.Map, {}, {}) }
    @Test @Config(qualifiers = "w412dp-h824dp-xxhdpi") fun phone6() = shot("phone", "6-ask") { TrailShell(c, TrailTab.Ask, {}, {}) }
    @Test @Config(qualifiers = "w412dp-h824dp-xxhdpi") fun phone7() = shot("phone", "7-assistant-chat") {
        site.hammerlimbo.zerobars.feature.assistant.ChatScreen(c, "camp", {}, {}, {}, {}, {})
    }
    @Test @Config(qualifiers = "w412dp-h824dp-xxhdpi") fun phone8() {
        c.prefs.homeTab = "assistant"
        try { shot("phone", "8-assistant-home") { HomeScreen(c, {}, {}) } } finally { c.prefs.homeTab = "trail" }
    }
    @Test @Config(qualifiers = "w612dp-h1088dp-xhdpi") fun tab7a() = shot("tablet7", "1-home") { HomeScreen(c, {}, {}) }
    @Test @Config(qualifiers = "w612dp-h1088dp-xhdpi") fun tab7b() = shot("tablet7", "2-map") { TrailShell(c, TrailTab.Map, {}, {}) }
    @Test @Config(qualifiers = "w612dp-h1088dp-xhdpi") fun tab7c() = shot("tablet7", "3-sos") { TrailShell(c, TrailTab.Sos, {}, {}) }
    @Test @Config(qualifiers = "w801dp-h1424dp-xhdpi") fun tab10a() = shot("tablet10", "1-home") { HomeScreen(c, {}, {}) }
    @Test @Config(qualifiers = "w801dp-h1424dp-xhdpi") fun tab10b() = shot("tablet10", "2-map") { TrailShell(c, TrailTab.Map, {}, {}) }
    @Test @Config(qualifiers = "w801dp-h1424dp-xhdpi") fun tab10c() = shot("tablet10", "3-sos") { TrailShell(c, TrailTab.Sos, {}, {}) }
}
