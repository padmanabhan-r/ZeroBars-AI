package site.hammerlimbo.zerobars.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import site.hammerlimbo.zerobars.AppContainer
import site.hammerlimbo.zerobars.core.ai.AiStatusLine
import site.hammerlimbo.zerobars.core.design.BarsMark
import site.hammerlimbo.zerobars.core.design.Hairline
import site.hammerlimbo.zerobars.core.design.HeavyRule
import site.hammerlimbo.zerobars.core.design.LocalZb
import site.hammerlimbo.zerobars.core.design.Wordmark
import site.hammerlimbo.zerobars.core.design.ZbButton
import site.hammerlimbo.zerobars.core.geo.LocationPermissionButton

/** First run only: what it does, what stays on the phone, the on-device model, and location with its reason. */
@Composable
fun OnboardingScreen(container: AppContainer, onDone: () -> Unit) {
    val p = LocalZb.current
    Column(Modifier.fillMaxSize().background(p.paper).statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Spacer(Modifier.size(28.dp))
            Row { BarsMark(Modifier.size(width = 30.dp, height = 26.dp), color = if (p.dark) p.mint else p.forest); Spacer(Modifier.width(10.dp)); Wordmark() }
            Text("The AI that works at zero bars.", Modifier.padding(top = 20.dp).semantics { heading() }, style = MaterialTheme.typography.displaySmall, color = p.ink)
            Spacer(Modifier.size(20.dp))
            HeavyRule()
            Point("1", "When something goes wrong out here", "Triage walks you through first aid one question at a time, and drafts an SOS text with your exact spot. Both work with no signal.")
            Point("2", "It stays on this phone", "Triage, your location and your SOS drafts never leave the phone. A question goes online only when the phone can't answer it, and every answer says where it was made.")
            Point("3", "Prepare while you have signal", "A trip pack saves the trail, an offline map, water, bail-out points and the weather before you go.")
            Spacer(Modifier.size(8.dp))
            AiStatusLine(container.ai, inset = 0.dp)
            Hairline()
            Text("Location is used only while the app is open: for the map, the off-trail warning and the coordinates in an SOS you send yourself.",
                Modifier.padding(top = 14.dp, bottom = 10.dp), style = MaterialTheme.typography.bodyMedium, color = p.ink2)
            LocationPermissionButton(container.location, "Allow location while using the app", grantedText = "Location on: you can continue")
            Spacer(Modifier.size(16.dp))
            Text("Guidance only — not a diagnosis. Call emergency services if in doubt. For adults.", style = MaterialTheme.typography.bodySmall, color = p.ink3)
            Spacer(Modifier.size(16.dp))
        }
        Column(Modifier.padding(20.dp)) { ZbButton("Continue", onDone, height = 64.dp) }
    }
}

@Composable
private fun Point(n: String, title: String, body: String) {
    val p = LocalZb.current
    Column(Modifier.padding(vertical = 12.dp)) {
        Row {
            Text(n, Modifier.width(26.dp), style = MaterialTheme.typography.titleSmall, color = p.moss)
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize), color = p.ink)
        }
        Text(body, Modifier.padding(start = 26.dp, top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = p.ink2)
    }
    Hairline()
}
