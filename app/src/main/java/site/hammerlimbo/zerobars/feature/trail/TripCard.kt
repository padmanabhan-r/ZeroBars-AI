package site.hammerlimbo.zerobars.feature.trail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import site.hammerlimbo.zerobars.R
import site.hammerlimbo.zerobars.core.design.Hairline
import site.hammerlimbo.zerobars.core.design.LocalZb
import site.hammerlimbo.zerobars.core.design.Sym
import site.hammerlimbo.zerobars.core.geo.Sun
import site.hammerlimbo.zerobars.core.trip.SavedTrip
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The trip's clock: the offset saved at planning time first (a phone's zone data can predate a rule change, as BC's
 * move to year-round UTC-7 in Nov 2026 showed), then the pack's zone, then the phone's.
 */
fun SavedTrip.zone(): ZoneId = pack.utcOffsetMinutes?.let { java.time.ZoneOffset.ofTotalSeconds(it * 60) }
    ?: runCatching { ZoneId.of(pack.timeZone) }.getOrDefault(ZoneId.systemDefault())

fun formatBytes(b: Long): String = if (b < 1_000_000) "${(b + 999) / 1000} KB" else String.format(Locale.UK, "%.1f MB", b / 1_000_000.0)

/** Today's sunset at the trailhead, computed in code and formatted in the trip's time zone. */
fun SavedTrip.sunsetToday(): String {
    val z = zone()
    val at = Sun.sunset(pack.trailhead.lat, pack.trailhead.lon, LocalDate.now(z)) ?: return "—"
    return DateTimeFormatter.ofPattern("HH:mm", Locale.UK).format(at.atZone(z))
}

fun formatKm(m: Double): String = site.hammerlimbo.zerobars.core.geo.Measure.dist(m)

@Composable
fun TripCard(trip: SavedTrip, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalZb.current
    Surface(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = p.paper,
        border = BorderStroke(1.5.dp, p.ink),
    ) {
        Column {
            Row(Modifier.padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(trip.pack.name, style = MaterialTheme.typography.titleLarge, color = p.ink)
                    Text(
                        trip.pack.region.substringBefore(",") + if (trip.pack.tripId in SAMPLE_TRIPS) " · Sample trail: plan any trail with Plan trip" else "",
                        style = MaterialTheme.typography.bodyMedium, color = p.ink2,
                    )
                }
                Sym(R.drawable.ic_chevron_right, tint = p.moss, size = 28.dp)
            }
            Hairline()
            Row(Modifier.height(IntrinsicSize.Min)) {
                site.hammerlimbo.zerobars.core.geo.LocalImperial.current // redraw when units change
                Fact(site.hammerlimbo.zerobars.core.geo.Measure.dist(trip.pack.distanceKm * 1000), "return", Modifier.weight(1f))
                Box(Modifier.width(1.dp).fillMaxHeight().background(p.rule))
                Fact(site.hammerlimbo.zerobars.core.geo.Measure.height(trip.pack.summit?.elevationM ?: trip.pack.elevationGainM), "summit", Modifier.weight(1f))
                Box(Modifier.width(1.dp).fillMaxHeight().background(p.rule))
                Fact(trip.sunsetToday(), "sunset", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Fact(value: String, label: String, modifier: Modifier) {
    val p = LocalZb.current
    Column(modifier.padding(start = 16.dp, top = 10.dp, bottom = 12.dp)) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = p.ink)
        Text(label, style = MaterialTheme.typography.bodySmall, color = p.ink2)
    }
}

/** Trip packs that ship with the app so the offline map works on first launch; any trail can be planned. */
val SAMPLE_TRIPS = setOf("mount-seymour")
