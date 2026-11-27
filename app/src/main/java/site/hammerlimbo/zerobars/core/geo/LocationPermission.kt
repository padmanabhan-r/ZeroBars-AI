package site.hammerlimbo.zerobars.core.geo

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import site.hammerlimbo.zerobars.R
import site.hammerlimbo.zerobars.core.design.LocalZb
import site.hammerlimbo.zerobars.core.design.Sym
import site.hammerlimbo.zerobars.core.design.ZbButton
import site.hammerlimbo.zerobars.core.design.ZbButtonStyle

/**
 * Asks for location only when a screen needs it, and says why on the button itself. Once allowed it says so
 * ("Location on"), and if refused it says what still works; it checks again when the person comes back from Settings.
 */
@Composable
fun LocationPermissionButton(
    source: LocationSource,
    label: String = "Turn on location",
    modifier: Modifier = Modifier,
    grantedText: String = "Location on: finding your position…",
) {
    val p = LocalZb.current
    var granted by remember { mutableStateOf(source.granted()) }
    var refused by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) { granted = source.granted(); if (granted) source.start(); onPauseOrDispose { } }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        granted = result.values.any { it }
        refused = !granted
        if (granted) source.start()
    }
    when {
        granted -> Row(
            modifier.fillMaxWidth().heightIn(min = 56.dp).background(p.greenTint, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Sym(R.drawable.ic_check_circle_fill, tint = p.moss)
            Spacer(Modifier.width(10.dp))
            Text(grantedText, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight(700)), color = p.ink)
        }
        else -> {
            ZbButton(label, {
                launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }, modifier, ZbButtonStyle.Line, R.drawable.ic_my_location)
            if (refused) Text(
                "Location is off. Everything else still works; the map just can't show where you are. You can turn it on later in the phone's Settings.",
                Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall, color = p.ink2,
            )
        }
    }
}
