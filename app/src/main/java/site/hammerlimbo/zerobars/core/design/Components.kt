package site.hammerlimbo.zerobars.core.design

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import site.hammerlimbo.zerobars.R

/** A Material Symbols Rounded icon, drawn from the vector set in res/drawable. */
@Composable
fun Sym(
    @DrawableRes id: Int,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    size: Dp = 24.dp,
    contentDescription: String? = null,
) = Icon(painterResource(id), contentDescription, modifier.size(size), tint)

enum class ZbButtonStyle { Primary, Alarm, Line, LineAlarm }

/** Buttons are at least 56 dp tall: they are pressed with gloves on. */
@Composable
fun ZbButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ZbButtonStyle = ZbButtonStyle.Primary,
    @DrawableRes icon: Int? = null,
    height: Dp = 56.dp,
    enabled: Boolean = true,
) {
    val p = LocalZb.current
    val (bg, fg, border) = when (style) {
        ZbButtonStyle.Primary -> Triple(p.moss, p.onPrimary, null)
        ZbButtonStyle.Alarm -> Triple(p.high, if (p.dark) Color(0xFF0F1A14) else Color.White, null)
        ZbButtonStyle.Line -> Triple(p.paper, p.ink, BorderStroke(1.5.dp, p.ink))
        ZbButtonStyle.LineAlarm -> Triple(p.paper, p.high, BorderStroke(1.5.dp, p.high))
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = height).fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (enabled) bg else p.paper2,
        contentColor = if (enabled) fg else p.ink3,
        border = border,
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Sym(icon, size = 22.dp)
                Spacer(Modifier.width(10.dp))
            }
            // Tall buttons read two sp larger than the theme's button size (so triage and SOS stay large under LargeType).
            val base = MaterialTheme.typography.labelLarge.fontSize.value
            Text(text, style = MaterialTheme.typography.labelLarge.copy(fontSize = (if (height > 56.dp) base + 2 else base).sp))
        }
    }
}

/** The connectivity chip: "No signal" with the system glyph, never the logo's bars. */
@Composable
fun SignalChip(online: Boolean, modifier: Modifier = Modifier) {
    val p = LocalZb.current
    Row(
        modifier
            .height(36.dp)
            .border(1.5.dp, p.ink, RoundedCornerShape(8.dp))
            .padding(start = 8.dp, end = 12.dp)
            .semantics { contentDescription = if (online) "Online" else "No signal" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Sym(if (online) R.drawable.ic_check_circle_fill else R.drawable.ic_signal_cellular_off, size = 18.dp,
            tint = if (online) p.moss else p.ink3)
        Spacer(Modifier.width(6.dp))
        Text(if (online) "Online" else "No signal", style = MaterialTheme.typography.labelMedium, color = p.ink)
    }
}

/** Where and when an answer was made, in plain words: "On this phone · 15:02". */
@Composable
fun Stamp(text: String, modifier: Modifier = Modifier, color: Color = LocalZb.current.moss) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight(700)), color = color)
    }
}

enum class Urgency(val label: String, val steps: Int) { Low("Low", 1), Moderate("Moderate", 2), High("High", 3) }

/** Three steps, read by count and by word as well as colour. */
@Composable
fun UrgencyScale(level: Urgency, trailing: String, modifier: Modifier = Modifier) {
    val p = LocalZb.current
    val fill = when (level) { Urgency.Low -> p.low; Urgency.Moderate -> p.mod; Urgency.High -> p.high }
    val edge = if (level == Urgency.Moderate) p.modInk else fill
    Column(modifier.semantics(mergeDescendants = true) { contentDescription = "Urgency ${level.label}, ${level.steps} of 3" }) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("Urgency", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight(700)), color = p.ink2)
            Spacer(Modifier.width(6.dp))
            Text(level.label, style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp),
                color = if (level == Urgency.High) p.high else p.ink)
            Spacer(Modifier.weight(1f))
            Text(trailing, style = MaterialTheme.typography.bodySmall, color = p.ink2)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(3) { i ->
                val on = i < level.steps
                Box(
                    Modifier.weight(1f).height(12.dp)
                        .background(if (on) fill else Color.Transparent, RoundedCornerShape(3.dp))
                        .border(1.5.dp, if (on) edge else p.ink3, RoundedCornerShape(3.dp)),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Urgency.entries.forEach { u ->
                Text(
                    u.label, Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (u == level) FontWeight(800) else FontWeight(500)),
                    color = if (u == level) (if (u == Urgency.High) p.high else p.ink) else p.ink3,
                )
            }
        }
    }
}

/** A 2 dp ink rule opens a section; hairlines divide fields. */
@Composable
fun HeavyRule(modifier: Modifier = Modifier) = HorizontalDivider(modifier, thickness = 2.dp, color = LocalZb.current.ink)

@Composable
fun Hairline(modifier: Modifier = Modifier) = HorizontalDivider(modifier, thickness = 1.dp, color = LocalZb.current.rule)

/** The app bar used on every screen: title, optional subtitle, and the connectivity chip. */
@Composable
fun ZbTopBar(
    title: String,
    online: Boolean,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val p = LocalZb.current
    Row(
        modifier.fillMaxWidth().height(60.dp).padding(start = if (onBack == null) 16.dp else 4.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Surface(onClick = onBack, shape = CircleShape, color = Color.Transparent, modifier = Modifier.size(48.dp)) {
                Box(contentAlignment = Alignment.Center) { Sym(R.drawable.ic_arrow_back, tint = p.ink, contentDescription = "Back") }
            }
            Spacer(Modifier.width(4.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = p.ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = p.ink2, maxLines = 1)
        }
        if (trailing != null) trailing() else SignalChip(online)
    }
}

/** An honest empty state: what is missing, and what will put something here. */
@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    val p = LocalZb.current
    Column(modifier.padding(horizontal = 20.dp, vertical = 28.dp)) {
        HeavyRule()
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = p.ink)
        Spacer(Modifier.height(6.dp))
        Text(body, style = MaterialTheme.typography.bodyLarge, color = p.ink2)
        if (action != null) {
            Spacer(Modifier.height(18.dp))
            action()
        }
    }
}
