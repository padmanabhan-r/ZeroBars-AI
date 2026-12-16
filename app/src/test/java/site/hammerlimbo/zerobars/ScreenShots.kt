package site.hammerlimbo.zerobars

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Before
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

    /** Kilometres unless a test asks for miles: the setting is global and leaked between renders in any order. */
    @Before fun metric() { site.hammerlimbo.zerobars.core.geo.Measure.imperial = false }

    private val container get() = (ApplicationProvider.getApplicationContext<ZeroBarsApp>()).container

    private fun shot(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        kotlinx.coroutines.runBlocking { container.trips.load() }
        compose.setContent { ZeroBarsTheme(dark = dark) { content() } }
        compose.waitForIdle()
        Thread.sleep(700) // let file loads on Dispatchers.IO land
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/shots/$name.png")
    }

    @Test fun onboarding() = shot("00-onboarding") { site.hammerlimbo.zerobars.feature.onboarding.OnboardingScreen(container) {} }
    @Test fun home() = shot("01-home") { HomeScreen(container, openTrail = {}, dialEmergency = {}) }
    @Test fun homeDark() = shot("01-home-dark", dark = true) { HomeScreen(container, openTrail = {}, dialEmergency = {}) }
    @Test fun trips() = shot("02-trips") { TrailShell(container, TrailTab.Trips, onExit = {}, dialEmergency = {}) }
    @Test fun ask() {
        kotlinx.coroutines.runBlocking {
            container.trips.load()
            val now = System.currentTimeMillis()
            listOf(
                site.hammerlimbo.zerobars.core.journal.Entry("1", "ask", "mount-seymour", now - 300_000, "Water nearby?",
                    "Sugar Bowl Pond is 0.3 km away, but it is standing water: treat it before drinking. The car park, 1.8 km back, is the sure source.",
                    "MEDIUM", false, "ON_DEVICE", 1400),
                site.hammerlimbo.zerobars.core.journal.Entry("2", "ask", "mount-seymour", now - 200_000, "Time to turn back?",
                    "Turn back by 16:25 to reach the car park before sunset at 17:17.", "HIGH", false, "ON_DEVICE", 1100),
                site.hammerlimbo.zerobars.core.journal.Entry("3", "ask", "mount-seymour", now - 60_000, "Will the fog lift before dark?",
                    "I can't tell from here. Your pack's forecast has low cloud clearing by midday.", "LOW", true, "ON_DEVICE", 1300,
                    prompt = "x", recheckState = "queued"),
            ).forEach { container.journal.add(it) }
        }
        shot("03-ask") { TrailShell(container, TrailTab.Ask, onExit = {}, dialEmergency = {}) }
    }
    @Test fun map() {
        container.location.inject(site.hammerlimbo.zerobars.core.geo.Fix(site.hammerlimbo.zerobars.core.trip.LatLon(49.381412, -122.942104), 8f, 345f, System.currentTimeMillis()))
        shot("04-map") { TrailShell(container, TrailTab.Map, onExit = {}, dialEmergency = {}) }
    }
    @Test fun log() {
        kotlinx.coroutines.runBlocking {
            val now = System.currentTimeMillis()
            container.journal.add(site.hammerlimbo.zerobars.core.journal.Entry("a", "ask", "mount-seymour", now - 900_000, "Water nearby?", "Sugar Bowl Pond is 0.3 km away; treat it.", "MEDIUM", false, "ON_DEVICE", 1400))
            container.journal.add(site.hammerlimbo.zerobars.core.journal.Entry("b", "ask", "mount-seymour", now - 600_000, "Will the fog lift before dark?", "I can't tell from here.", "LOW", true, "ON_DEVICE", 1300,
                recheckState = "done", recheckAnswer = "Low cloud is forecast to clear by early afternoon; plan for poor visibility near the summit until then.", recheckAtMillis = now))
            container.journal.add(site.hammerlimbo.zerobars.core.journal.Entry("c", "triage", "mount-seymour", now - 300_000, "Twisted or injured arm, leg or ankle", "Access emergency services now.", "High", true, "ON_DEVICE"))
        }
        shot("07-log") { TrailShell(container, TrailTab.Log, onExit = {}, dialEmergency = {}) }
    }
    @Test fun triage() = shot("05-triage") { TrailShell(container, TrailTab.Triage, onExit = {}, dialEmergency = {}) }
    /** Words for chest pain go straight to the emergency call, decided in code before any model reads them. */
    @Test fun triageCallNow() {
        kotlinx.coroutines.runBlocking { container.trips.load() }
        compose.setContent { ZeroBarsTheme(dark = false) { TrailShell(container, TrailTab.Triage, onExit = {}, dialEmergency = {}) } }
        compose.waitForIdle()
        compose.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("crushing pain in his chest, down his left arm")
        compose.onNodeWithText("Continue").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Then pick a guide below if one fits.").assertExists()
        compose.onRoot().captureRoboImage("build/shots/05b-triage-call-now.png")
    }
    @Test fun triageQuestion() {
        val tree = container.triageTree
        val s = tree.situation("sprain")!!
        var path = site.hammerlimbo.zerobars.core.triage.TriagePath.start(tree, s)
        path = path.choose(tree, path.current(tree).options.first { it.label == "Yes" })
        path = path.choose(tree, path.current(tree).options.first { it.label == "No" })
        shot("05b-triage-question") {
            site.hammerlimbo.zerobars.feature.trail.TriageQuestion(container, false, tree, path, path.current(tree), "Ana slipped on wet rock, her ankle is swelling", true, {}) {}
        }
    }
    @Test fun triageResult() {
        val tree = container.triageTree
        var path = site.hammerlimbo.zerobars.core.triage.TriagePath.start(tree, tree.situation("sprain")!!)
        listOf("Yes", "No", "Yes").forEach { l -> path = path.choose(tree, path.current(tree).options.first { it.label == l }) }
        shot("05c-triage-result") {
            site.hammerlimbo.zerobars.feature.trail.TriageResult(container, false, tree, path, path.current(tree), "Ana slipped on wet rock, her ankle is swelling", {}, {}, {})
        }
    }
    @Test fun sos() {
        container.location.inject(site.hammerlimbo.zerobars.core.geo.Fix(site.hammerlimbo.zerobars.core.trip.LatLon(49.381412, -122.942104), 8f, null, System.currentTimeMillis()))
        container.triageHandoff.value = site.hammerlimbo.zerobars.TriageHandoff("ankle", listOf("Can't walk", "Awake"), System.currentTimeMillis())
        shot("06-sos") { TrailShell(container, TrailTab.Sos, onExit = {}, dialEmergency = {}) }
    }

    @Test fun homeAssistant() {
        container.prefs.homeTab = "assistant"
        container.ai.injectStatus(site.hammerlimbo.zerobars.core.ai.DeviceStatus.AVAILABLE)
        kotlinx.coroutines.runBlocking { seedChat() }
        shot("10-assistant-home") { HomeScreen(container, openTrail = {}, dialEmergency = {}) }
        container.prefs.homeTab = "trail"
    }

    @Test fun chat() {
        container.ai.injectStatus(site.hammerlimbo.zerobars.core.ai.DeviceStatus.AVAILABLE)
        kotlinx.coroutines.runBlocking { seedChat() }
        shot("11-assistant-chat") {
            site.hammerlimbo.zerobars.feature.assistant.ChatScreen(container, "camp", onBack = {}, openTriage = {}, openSos = {}, dialEmergency = {}, openMemory = {})
        }
    }

    /** An answer with code in it: the code reads as a code block, never as bullets. */
    @Test fun codeAnswer() = shot("14-code-answer") {
        val answer = "Here is a Rust program that checks if a string is a palindrome:\n\n```rust\n" +
            "fn is_palindrome(s: &str) -> bool {\n    let cleaned: String = s.chars()\n        .filter(|c| c.is_alphanumeric())\n" +
            "        .flat_map(|c| c.to_lowercase())\n        .collect();\n    cleaned == cleaned.chars().rev().collect::<String>()\n}\n\n" +
            "fn main() {\n    let word = \"Racecar\";\n    println!(\"'{}' is a palindrome: {}\", word, is_palindrome(word));\n}\n```\n\n" +
            "This function keeps only letters and numbers, makes them lowercase, and compares the result with its reverse."
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(20.dp)) {
            site.hammerlimbo.zerobars.feature.assistant.RichTextView(
                site.hammerlimbo.zerobars.feature.assistant.AssistantPrompt.clean(answer),
                site.hammerlimbo.zerobars.core.design.LocalZb.current.ink,
            )
        }
    }

    @Test fun chatEmpty() {
        container.ai.injectStatus(site.hammerlimbo.zerobars.core.ai.DeviceStatus.AVAILABLE)
        shot("12-assistant-new") {
            site.hammerlimbo.zerobars.feature.assistant.ChatScreen(container, null, onBack = {}, openTriage = {}, openSos = {}, dialEmergency = {}, openMemory = {})
        }
    }

    @Test fun memory() {
        kotlinx.coroutines.runBlocking { seedChat() }
        shot("13-assistant-memory") { site.hammerlimbo.zerobars.feature.assistant.MemoryScreen(container, onBack = {}) }
    }

    private suspend fun seedChat() = DemoChat.seed(container)

    private fun modeHome(key: String, name: String) {
        container.prefs.homeTab = key
        container.ai.injectStatus(site.hammerlimbo.zerobars.core.ai.DeviceStatus.AVAILABLE)
        try { shot(name) { HomeScreen(container, openTrail = {}, dialEmergency = {}) } } finally { container.prefs.homeTab = "assistant" }
    }

    @Test fun flightHome() {
        kotlinx.coroutines.runBlocking {
            val s = container.assistant.store
            if (s.tasks.value.isEmpty()) {
                s.setPack("flight", site.hammerlimbo.zerobars.feature.assistant.ModePack("Flight to London",
                    "Time zone: Europe/London (UTC+0)\nMoney: pound sterling; cards almost everywhere\nPower: type G plugs, 230 V"))
                s.addTask(site.hammerlimbo.zerobars.feature.assistant.LandingTask(kind = "email", to = "team",
                    text = "Hi all, I land at 9 and will join the call late. Start without me; I'll catch up from the notes."))
                s.addTask(site.hammerlimbo.zerobars.feature.assistant.LandingTask(kind = "search", text = "Train times from the airport into the city tonight"))
            }
        }
        modeHome("flight", "20-flight-home")
    }

    @Test fun disasterHome() = modeHome("disaster", "21-disaster-home")
    @Test fun fieldHome() = modeHome("field", "22-field-home")

    @Test fun guide() = shot("23-guide") {
        site.hammerlimbo.zerobars.feature.assistant.GuideScreen(container, "earthquake", onBack = {}, dialEmergency = {})
    }

    @Test fun status() {
        container.location.inject(site.hammerlimbo.zerobars.core.geo.Fix(site.hammerlimbo.zerobars.core.trip.LatLon(49.381412, -122.942104), 8f, 345f, System.currentTimeMillis()))
        shot("24-status") { site.hammerlimbo.zerobars.feature.assistant.StatusScreen(container, onBack = {}) }
    }

    @Test fun trailHome() = modeHome("trail", "25-trail-home")

    @Test fun trailHomeMiles() {
        site.hammerlimbo.zerobars.core.geo.Measure.imperial = true
        try { modeHome("trail", "26-trail-home-miles") } finally { site.hammerlimbo.zerobars.core.geo.Measure.imperial = false }
    }

    @Test fun sampleMapMiles() {
        site.hammerlimbo.zerobars.core.geo.Measure.imperial = true
        container.location.inject(site.hammerlimbo.zerobars.core.geo.Fix(site.hammerlimbo.zerobars.core.trip.LatLon(49.38138, -122.94211), 8f, 345f, System.currentTimeMillis()))
        try { shot("27-map-miles") { TrailShell(container, TrailTab.Map, onExit = {}, dialEmergency = {}) } } finally { site.hammerlimbo.zerobars.core.geo.Measure.imperial = false }
    }
}
