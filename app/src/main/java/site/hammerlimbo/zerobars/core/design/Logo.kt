package site.hammerlimbo.zerobars.core.design

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay

/**
 * The mark: four signal bars at zero. [fill] gives each bar's fill (0 = outline only) and [drop] how far each filled
 * bar has fallen, for the splash where the bars drop away one by one, right to left.
 */
@Composable
fun BarsMark(
    modifier: Modifier = Modifier,
    color: Color = LocalZb.current.forest,
    fill: List<Float> = listOf(0f, 0f, 0f, 0f),
    drop: List<Float> = listOf(0f, 0f, 0f, 0f),
    stroke: Dp = 2.2.dp,
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val gap = w * 0.1f
        val bw = (w - gap * 3) / 4f
        val heights = listOf(0.32f, 0.53f, 0.75f, 0.97f)
        // The outline scales with the bar: at header size a fixed 2.2 dp line closed up the bars and they looked full.
        val sw = minOf(stroke.toPx(), bw * 0.22f)
        heights.forEachIndexed { i, f ->
            val bh = h * f
            val x = i * (bw + gap)
            val top = h - bh
            val r = CornerRadius(sw * 0.8f)
            drawRoundRect(color, Offset(x + sw / 2, top + sw / 2), Size(bw - sw, bh - sw), r, style = Stroke(sw))
            val a = fill.getOrElse(i) { 0f }
            if (a > 0f) {
                val dy = drop.getOrElse(i) { 0f } * h * 0.5f
                drawRoundRect(color.copy(alpha = a), Offset(x, top + dy), Size(bw, bh), r)
            }
        }
    }
}

@Composable
fun Wordmark(size: TextUnit = 21.sp, modifier: Modifier = Modifier) {
    val p = LocalZb.current
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = p.ink)) { append("ZeroBars ") }
            withStyle(SpanStyle(color = p.moss)) { append("AI") }
        },
        modifier,
        style = MaterialTheme.typography.titleLarge.copy(fontSize = size),
    )
}

/** True when the person has turned animations off in system settings. */
@Composable
fun reducedMotion(): Boolean {
    val ctx = LocalContext.current
    return remember {
        Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * The opener: four filled bars fall away right to left, then the name arrives (under a second). With reduced motion
 * the last frame shows at once. Calls [onDone] when finished.
 */
@Composable
fun LogoIntro(onDone: () -> Unit) {
    val p = LocalZb.current
    val still = reducedMotion()
    val fills = remember { List(4) { Animatable(if (still) 0f else 1f) } }
    val drops = remember { List(4) { Animatable(0f) } }
    val word = remember { Animatable(if (still) 1f else 0f) }
    val fall = CubicBezierEasing(0.55f, 0f, 0.75f, 0.2f)
    LaunchedEffect(Unit) {
        if (!still) {
            // Paced so each bar can be seen going (Paddy, 27 Nov: the first version was too fast to read).
            delay(450)
            (3 downTo 0).map { i ->
                async {
                    delay((3 - i) * 280L)
                    awaitAll(
                        async { drops[i].animateTo(1f, tween(420, easing = fall)) },
                        async { fills[i].animateTo(0f, tween(420, easing = fall)) },
                    )
                }
            }.awaitAll()
            delay(200)
            word.animateTo(1f, tween(650, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)))
            delay(900)
        } else {
            delay(500)
        }
        onDone()
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            BarsMark(
                Modifier.size(width = 58.dp, height = 52.dp),
                color = if (p.dark) p.mint else p.forest,
                fill = fills.map { it.value },
                drop = drops.map { it.value },
                stroke = 3.dp,
            )
            Wordmark(
                size = 34.sp,
                modifier = Modifier.graphicsLayer {
                    alpha = word.value
                    translationX = (1f - word.value) * -8.dp.toPx()
                },
            )
        }
    }
}
