package site.hammerlimbo.zerobars.feature.trail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import site.hammerlimbo.zerobars.core.design.AtkinsonNext
import site.hammerlimbo.zerobars.core.design.LocalZb
import site.hammerlimbo.zerobars.core.geo.Fix
import site.hammerlimbo.zerobars.core.trip.LatLon
import site.hammerlimbo.zerobars.core.trip.SavedTrip
import site.hammerlimbo.zerobars.core.trip.Topo
import kotlin.math.cos

/** Map position: the centre in metres east/north of the trip origin, and metres per dp. */
@Stable
class MapView(val origin: LatLon) {
    var cx by mutableFloatStateOf(0f)
    var cy by mutableFloatStateOf(0f)
    var mpp by mutableFloatStateOf(4.2f)
    private val kx = 111_320.0 * cos(Math.toRadians(origin.lat))
    private val ky = 110_574.0

    fun mx(p: LatLon) = ((p.lon - origin.lon) * kx).toFloat()
    fun my(p: LatLon) = (-(p.lat - origin.lat) * ky).toFloat()
    fun centreOn(p: LatLon) { cx = mx(p); cy = my(p); clamp() }

    /** The map data's extent in metres (from the pack's elevation grid). */
    var bounds: androidx.compose.ui.geometry.Rect? = null

    fun setBounds(latMin: Double, latMax: Double, lonMin: Double, lonMax: Double) {
        val a = LatLon(latMax, lonMin); val b = LatLon(latMin, lonMax)
        bounds = androidx.compose.ui.geometry.Rect(mx(a), my(a), mx(b), my(b))
    }

    /** Keeps the centre inside the mapped area. */
    fun clamp() { bounds?.let { b -> cx = cx.coerceIn(b.left, b.right); cy = cy.coerceIn(b.top, b.bottom) } }
    fun toScreen(p: LatLon, w: Float, h: Float, density: Float) = Offset((mx(p) - cx) / mpp * density + w / 2, (my(p) - cy) / mpp * density + h / 2)
}

private class Layers(
    val minor: Path, val index: Path, val water: Path, val trails: Path, val rough: Path,
    val walked: Path, val ahead: Path, val hazard: Path, val all: Path,
)

private fun line(v: MapView, pts: List<LatLon>, into: Path = Path()): Path {
    pts.forEachIndexed { i, p -> if (i == 0) into.moveTo(v.mx(p), v.my(p)) else into.lineTo(v.mx(p), v.my(p)) }
    return into
}

private fun List<List<Double>>.ll() = map { LatLon(it[0], it[1]) }

/**
 * The offline trail map, drawn from the pack: contours, water, nearby trails, the route (walked, ahead and the hazard
 * stretch), peaks, and the GPS dot with heading. Paths are built once in metres and drawn through one transform.
 */
@Composable
fun TopoMap(
    trip: SavedTrip,
    topo: Topo?,
    view: MapView,
    fix: Fix?,
    walkedM: Double?,
    modifier: Modifier = Modifier,
) {
    val p = LocalZb.current
    val measurer = rememberTextMeasurer()
    topo?.bbox?.takeIf { it.size == 4 }?.let { b -> if (view.bounds == null) view.setBounds(b[0], b[1], b[2], b[3]) }
    val layers = remember(trip, topo, walkedM?.let { (it / 25).toInt() }) {
        val minor = Path(); val index = Path(); val water = Path(); val trails = Path(); val rough = Path()
        topo?.contours?.forEach { line(view, it.line.ll(), if (it.index) index else minor) }
        topo?.water?.forEach { w -> line(view, w.ring.ll(), water); water.close() }
        topo?.trails?.filter { t -> t.name != trip.pack.name }?.forEach { line(view, it.line.ll(), if (it.rough) rough else trails) }
        // Split the route where the hiker is.
        val route = trip.trail
        var acc = 0.0
        val cut = walkedM ?: 0.0
        val walkedPts = mutableListOf(route.first())
        var splitAt = route.size - 1
        for (i in 1 until route.size) {
            acc += site.hammerlimbo.zerobars.core.geo.Geo.metres(route[i - 1], route[i])
            if (acc <= cut) walkedPts += route[i] else { splitAt = i - 1; break }
        }
        Layers(
            minor, index, water, trails, rough,
            walked = if (walkedM != null && walkedPts.size > 1) line(view, walkedPts) else Path(),
            ahead = line(view, if (walkedM != null) route.drop(splitAt) else route),
            hazard = line(view, trip.hazardStretch),
            all = line(view, route),
        )
    }
    val peakStyle = TextStyle(fontFamily = AtkinsonNext, fontWeight = FontWeight(700), fontSize = 12.sp, color = p.ink)
    val eleStyle = TextStyle(fontFamily = AtkinsonNext, fontSize = 11.sp, color = p.ink2)
    val haloColor = if (p.dark) p.paper else Color.White

    Canvas(
        modifier
            .clipToBounds() // the map never paints over the header above it
            .semantics { contentDescription = "Offline map of ${trip.pack.name}" }
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val d = density
                    val newMpp = (view.mpp / zoom).coerceIn(0.4f, 12f)
                    // Zoom about the fingers, then pan (screen px to dp to metres).
                    val fx = (centroid.x - size.width / 2f) / d; val fy = (centroid.y - size.height / 2f) / d
                    view.cx += fx * (view.mpp - newMpp); view.cy += fy * (view.mpp - newMpp)
                    view.mpp = newMpp
                    view.cx -= pan.x / d * view.mpp; view.cy -= pan.y / d * view.mpp
                    view.clamp()
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { o ->
                    val newMpp = (view.mpp / 2f).coerceAtLeast(0.4f)
                    view.cx += (o.x - size.width / 2f) / density * (view.mpp - newMpp); view.cy += (o.y - size.height / 2f) / density * (view.mpp - newMpp)
                    view.mpp = newMpp
                    view.clamp()
                })
            },
    ) {
        drawRect(p.paper2)
        val s = density / view.mpp
        val px = view.mpp // one dp in metres: stroke widths below are in dp
        withTransform({
            translate(size.width / 2f, size.height / 2f)
            scale(s, s, Offset.Zero)
            translate(-view.cx, -view.cy)
        }) {
            // The area the pack's map covers; outside it is plain, so the edge of the data reads as an edge.
            view.bounds?.let { b -> drawRect(if (p.dark) p.paper else Color(0xFFFCFDFC), Offset(b.left, b.top), androidx.compose.ui.geometry.Size(b.width, b.height)) }
            clipRect(view.bounds?.left ?: -1e7f, view.bounds?.top ?: -1e7f, view.bounds?.right ?: 1e7f, view.bounds?.bottom ?: 1e7f) {
            drawPath(layers.minor, if (p.dark) Color(0xFF26302A) else Color(0xFFE4E8E3), style = Stroke(0.9f * px))
            drawPath(layers.index, if (p.dark) Color(0xFF34403A) else Color(0xFFCBD3CC), style = Stroke(1.4f * px))
            drawPath(layers.water, if (p.dark) Color(0xFF1E2D33) else Color(0xFFDDE9EE), style = Fill)
            drawPath(layers.water, Color(0xFFA8C2CC), style = Stroke(0.9f * px))
            drawPath(layers.trails, p.ink3, style = Stroke(1.5f * px, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f * px, 3f * px))))
            drawPath(layers.rough, p.ink3, style = Stroke(1.7f * px, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.5f * px, 3f * px))))
            drawPath(layers.all, haloColor, style = Stroke(10f * px, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(layers.walked, p.fern.copy(alpha = 0.55f), style = Stroke(5f * px, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(layers.ahead, p.moss, style = Stroke(5.5f * px, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(layers.hazard, Color(0xFFC9661A), style = Stroke(5.5f * px, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f * px, 5f * px))))
            }
        }
        // Peaks and labels at constant size.
        trip.pois.filter { it.kind == "peak" }.forEach { poi ->
            val o = view.toScreen(poi.at, size.width, size.height, density)
            if (o.x < -40 || o.y < -40 || o.x > size.width + 40 || o.y > size.height + 40) return@forEach
            val d = density
            val tri = Path().apply { moveTo(o.x, o.y - 5f * d); lineTo(o.x + 4.5f * d, o.y + 3f * d); lineTo(o.x - 4.5f * d, o.y + 3f * d); close() }
            drawPath(tri, p.ink)
            label(measurer, poi.name, peakStyle, o + Offset(8f * d, -9f * d), haloColor)
            poi.ele?.let { label(measurer, site.hammerlimbo.zerobars.core.geo.Measure.height(it.toIntOrNull() ?: 0), eleStyle, o + Offset(8f * d, 6f * d), haloColor) }
        }
        trip.pois.filter { it.kind == "trailhead" }.forEach { poi ->
            val o = view.toScreen(poi.at, size.width, size.height, density)
            drawCircle(p.forest, 9f * density, o)
            val r = measurer.measure("P", peakStyle.copy(color = Color.White, fontSize = 11.sp))
            drawText(r, topLeft = o - Offset(r.size.width / 2f, r.size.height / 2f))
        }
        if (fix != null) dot(view.toScreen(fix.at, size.width, size.height, density), fix, view, p.forest, p.moss, density)
    }
}

private fun DrawScope.label(m: androidx.compose.ui.text.TextMeasurer, text: String, style: TextStyle, at: Offset, halo: Color?) {
    val r = m.measure(text, style)
    if (halo != null) drawRect(halo.copy(alpha = 0.8f), at, androidx.compose.ui.geometry.Size(r.size.width.toFloat(), r.size.height.toFloat()))
    drawText(r, topLeft = at)
}

private fun DrawScope.dot(o: Offset, fix: Fix, view: MapView, forest: Color, moss: Color, d: Float) {
    val acc = (fix.accuracyM / view.mpp).coerceIn(14f, 200f) * d
    drawCircle(moss.copy(alpha = 0.10f), acc, o)
    drawCircle(forest.copy(alpha = 0.35f), acc, o, style = Stroke(1.5f))
    fix.bearing?.let { b ->
        rotate(b, o) {
            val cone = Path().apply {
                moveTo(o.x, o.y); lineTo(o.x - 22f * d, o.y - 48f * d)
                quadraticTo(o.x, o.y - 56f * d, o.x + 22f * d, o.y - 48f * d); close()
            }
            drawPath(cone, moss.copy(alpha = 0.35f))
        }
    }
    drawCircle(Color.White, 11f * d, o)
    drawCircle(forest, 8f * d, o)
}
