package site.hammerlimbo.zerobars.core.ai

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import site.hammerlimbo.zerobars.R
import site.hammerlimbo.zerobars.core.design.LocalZb
import site.hammerlimbo.zerobars.core.design.Sym

/** The on-device model's state in plain words, for the band under Home's top bar. */
fun statusWords(s: DeviceStatus, bytes: Long): String = when (s) {
    DeviceStatus.AVAILABLE -> "AI ready on this phone"
    DeviceStatus.CHECKING -> "Checking the AI on this phone"
    DeviceStatus.DOWNLOADABLE -> "On-device AI can be downloaded"
    DeviceStatus.DOWNLOADING -> if (bytes > 0) "Downloading on-device AI · ${bytes / 1_000_000} MB" else "Downloading on-device AI"
    DeviceStatus.UNAVAILABLE -> "No on-device AI on this phone: answers come online"
    DeviceStatus.NO_FIREBASE -> "AI is not set up in this build"
}

@Composable
fun AiStatusLine(ai: AiRouter, trailing: String? = null, modifier: Modifier = Modifier, inset: androidx.compose.ui.unit.Dp = 20.dp) {
    val p = LocalZb.current
    val s by ai.status.collectAsStateWithLifecycle()
    val bytes by ai.downloadedBytes.collectAsStateWithLifecycle()
    val ready = s == DeviceStatus.AVAILABLE
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // No on-device model: the line opens the list of phones that have one.
    val tap = if (s == DeviceStatus.UNAVAILABLE) Modifier.clickable {
        runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://zerobars-ai.web.app/#phones"))) }
    } else Modifier
    Row(modifier.fillMaxWidth().heightIn(min = 40.dp).then(tap).padding(horizontal = inset), verticalAlignment = Alignment.CenterVertically) {
        Sym(
            if (ready) R.drawable.ic_check_circle_fill else R.drawable.ic_schedule,
            size = 18.dp, tint = if (ready) p.moss else p.ink3,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            statusWords(s, bytes), Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight(700)),
            color = if (ready) p.moss else p.ink2,
        )
        if (trailing != null) Text(trailing, style = MaterialTheme.typography.bodySmall, color = p.ink2)
        else if (s == DeviceStatus.UNAVAILABLE) Text("Which phones?", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight(700)), color = p.moss)
    }
}
