package site.hammerlimbo.zerobars.core.geo

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import site.hammerlimbo.zerobars.R
import site.hammerlimbo.zerobars.core.design.ZbButton
import site.hammerlimbo.zerobars.core.design.ZbButtonStyle

/** Asks for location only when a screen needs it, and says why on the button itself. */
@Composable
fun LocationPermissionButton(source: LocationSource, label: String = "Turn on location", modifier: Modifier = Modifier) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) source.start()
    }
    ZbButton(label, {
        launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }, modifier, ZbButtonStyle.Line, R.drawable.ic_my_location)
}
