package app.robfx.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.robfx.calc.Format
import app.robfx.data.HistoryPoint
import app.robfx.data.Range
import app.robfx.ui.theme.Pal
import java.time.format.DateTimeFormatter
import java.util.Locale

// Built per use so a locale change while the app is open is honoured.
private fun dateFmt(): DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())

@Composable
fun RateChart(
    points: List<HistoryPoint>,
    loading: Boolean,
    error: Boolean,
    range: Range,
    onRange: (Range) -> Unit,
    onRetry: () -> Unit,
    onScrub: () -> Unit,
    modifier: Modifier = Modifier,
    showHeader: Boolean = true,
    decimals: Int = Format.AUTO,
    style: ChartStyle = ChartStyle(),
) {
    val fmt = { v: Double -> Format.number(v, decimals) { Format.rate(it) } }
    val pal = Pal.current
    var scrub by remember(points) { mutableStateOf<Int?>(null) }
    val reveal = remember { Animatable(1f) }
    // Draw-in on every new series, but not when only its live end moved: a refresh shouldn't replay the whole chart.
    LaunchedEffect(points.firstOrNull()) {
        if (points.isNotEmpty()) {
            reveal.snapTo(0f)
            reveal.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        }
    }

    val shown = scrub?.let { points.getOrNull(it) } ?: points.lastOrNull()
    val first = points.firstOrNull()
    val change = if (shown != null && first != null && first.value != 0.0) shown.value / first.value - 1 else null

    // The rate itself is already printed above the chart, so at rest the header leads with what the chart adds: how far the
    // rate has moved, in percent and in money. While a finger is on the line it shows that day's rate instead.
    val scrubbing = scrub != null && shown != null
    val tone = if ((change ?: 0.0) >= 0) pal.positive else pal.negative
    val moved = if (shown != null && first != null) shown.value - first.value else null
    val movedText = moved?.let { m ->
        (if (m > 0) "+" else if (m < 0) "−" else "") + (if (m == 0.0) "0" else Format.number(kotlin.math.abs(m), decimals) { Format.rate(it, 3) })
    }

    BoxWithConstraints(modifier) {
    // Folded-keypad-open phones leave the chart ~140dp: too short for a two-line header plus a readable line. There the
    // header becomes one line and the high/low move onto the plot itself, so a small chart still says how big the move is.
    val condensed = maxHeight < 190.dp
    val hiLo = if (points.size > 1) points.maxOf { it.value } to points.minOf { it.value } else null
    Column(Modifier.fillMaxSize()) {
        // On short screens the header (value, change, high/low) gives its space to the line itself.
        if (showHeader) Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                val lead = when {
                    scrubbing -> fmt(shown!!.value)
                    change != null -> Format.percent(change)
                    else -> "—"
                }
                val leadColor = if (scrubbing || change == null) pal.text else tone
                if (!condensed) Text(lead, color = leadColor, fontSize = 22.sp, fontWeight = FontWeight.Light, maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (condensed) Text("$lead  ", color = leadColor, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                    val second = if (scrubbing) change?.let { Format.percent(it) } else movedText
                    if (second != null) {
                        Text(second, color = tone, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("  ·  ", color = pal.subtext, fontSize = 13.sp)
                    }
                    Text(
                        text = if (scrubbing) shown!!.date.format(dateFmt()) else "Past ${range.label}",
                        color = pal.subtext, fontSize = 13.sp, maxLines = 1,
                    )
                }
            }
            if (hiLo != null && !condensed) {
                val (hi, lo) = hiLo
                Column(horizontalAlignment = Alignment.End) {
                    Text("H  ${fmt(hi)}", color = pal.subtext, fontSize = 12.sp)
                    Text("L  ${fmt(lo)}", color = pal.subtext, fontSize = 12.sp)
                }
            }
        }

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            when {
                points.size >= 2 -> {
                    ChartCanvas(points, scrub, reveal.value, { scrub = it }, onScrub, tight = condensed, range = range, style = style)
                    if (condensed && hiLo != null) {
                        // Labels sit on the min and max hairlines, so the line's height can be read as a percentage.
                        val tag = Modifier.background(pal.bg.copy(alpha = 0.75f), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp)
                        // Each label goes to the side away from its own extreme, so it never sits on top of the line.
                        val hiLeft = points.indexOfFirst { it.value == hiLo.first } > points.size / 2
                        val loLeft = points.indexOfFirst { it.value == hiLo.second } > points.size / 2
                        Text(fmt(hiLo.first), color = pal.subtext, fontSize = 10.sp, modifier = Modifier.align(if (hiLeft) Alignment.TopStart else Alignment.TopEnd).padding(horizontal = 14.dp).then(tag))
                        Text(fmt(hiLo.second), color = pal.subtext, fontSize = 10.sp, modifier = Modifier.align(if (loLeft) Alignment.BottomStart else Alignment.BottomEnd).padding(horizontal = 14.dp).then(tag))
                    }
                }
                error -> Text("Chart unavailable · Retry", color = pal.subtext, fontSize = 14.sp, modifier = Modifier.clickable(onClick = onRetry).padding(16.dp))
                loading -> Text("Loading…", color = pal.subtext, fontSize = 14.sp)
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            for (r in Range.entries) {
                val sel = r == range
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (sel) pal.key else androidx.compose.ui.graphics.Color.Transparent)
                        .selectable(selected = sel, role = androidx.compose.ui.semantics.Role.Tab) { onRange(r) }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    Text(r.label, color = if (sel) pal.accent else pal.subtext, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    }
}

@Composable
private fun ChartCanvas(
    points: List<HistoryPoint>,
    scrub: Int?,
    reveal: Float,
    setScrub: (Int?) -> Unit,
    onScrub: () -> Unit,
    tight: Boolean,
    range: Range,
    style: ChartStyle,
) {
    val pal = Pal.current
    val lo = points.minOf { it.value }
    val hi = points.maxOf { it.value }
    // A flat series (a peg) would divide by zero; give it a sliver of height instead.
    val span = (hi - lo).takeIf { it > 0 } ?: (hi * 0.001).coerceAtLeast(1e-9)
    // Colour says which way it went, so a squashed line still reads at a glance (flat stays the theme accent).
    val net = points.last().value - points.first().value
    val accent = when { net > span * 0.02 -> pal.positive; net < -span * 0.02 -> pal.negative; else -> pal.accent }
    val grid = pal.key

    // Round-valued gridlines, labelled in a gutter on the left. A condensed chart keeps its min/max hairlines instead:
    // its high and low are already printed on them, and there's no room for a column of numbers too.
    val ticks = remember(lo, hi, tight, style.values) { if (tight || !style.values) null else ChartAxis.ticks(lo, hi) }?.takeIf { it.values.isNotEmpty() }
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(color = pal.subtext, fontSize = 10.sp)
    val labels = remember(ticks, labelStyle) { ticks?.labels?.map { measurer.measure(it, labelStyle) }.orEmpty() }
    // Date labels under the plot. Like the value labels, the condensed chart has no room for them.
    val dateTicks = remember(points, range, tight, style.dates) {
        if (tight || !style.dates) emptyList() else ChartAxis.dateTicks(points.map { it.date }, range)
    }
    val dateLabels = remember(dateTicks, labelStyle) { dateTicks.map { measurer.measure(it.label, labelStyle) } }
    val density = LocalDensity.current
    val edge = with(density) { 14.dp.toPx() }
    // Left inset of the series: the widest label plus a gap, or the plain edge inset when there are no labels.
    val padL = labels.maxOfOrNull { it.size.width }?.let { it + with(density) { 16.dp.toPx() } } ?: edge

    Canvas(
        Modifier
            .fillMaxSize()
            .pointerInput(points, padL) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    fun at(x: Float) = (((x - padL) / (size.width - padL - edge)) * (points.size - 1)).toInt().coerceIn(0, points.size - 1)
                    setScrub(at(down.position.x))
                    onScrub()
                    horizontalDrag(down.id) { ch ->
                        ch.consume()
                        val i = at(ch.position.x)
                        setScrub(i)
                    }
                    setScrub(null)
                }
            },
    ) {
        // Enough vertical room that a label centred on the top or bottom gridline isn't clipped.
        val padV = (if (tight) 5.dp else 12.dp).toPx()
        // The strip under the plot that holds the date labels.
        val dateBand = if (dateLabels.isEmpty()) 0f else dateLabels.maxOf { it.size.height } + 6.dp.toPx()
        val plotBottom = size.height - dateBand
        // Inset the series so the end-point marker isn't sliced by the screen edge.
        val padH = padL
        val w = size.width - padL - edge
        val h = plotBottom - padV * 2
        fun x(i: Int) = padH + if (points.size == 1) 0f else i.toFloat() / (points.size - 1) * w
        fun y(v: Double) = padV + (1 - ((v - lo) / span)).toFloat() * h

        if (dateLabels.isNotEmpty()) {
            // Left to right, each label is kept only if it clears the one before it and both edges; a crowded range
            // (a short week's worth of 1M labels on a narrow phone) thins itself rather than overprinting.
            var lastRight = Float.NEGATIVE_INFINITY
            val gap = 8.dp.toPx()
            dateTicks.forEachIndexed { i, tick ->
                val label = dateLabels[i]
                val cx = x(tick.index)
                val left = (cx - label.size.width / 2f).coerceAtLeast(0f)
                if (left < lastRight + gap || left + label.size.width > size.width) return@forEachIndexed
                lastRight = left + label.size.width
                drawLine(grid, Offset(cx, padV), Offset(cx, plotBottom), strokeWidth = 1.dp.toPx())
                drawText(label, topLeft = Offset(left, plotBottom + 4.dp.toPx()))
            }
        }

        if (ticks == null) {
            // Condensed, or value labels switched off: hairlines at min and max (the condensed high/low tags sit on them).
            for (f in listOf(0f, 1f)) {
                val gy = padV + f * h
                drawLine(grid, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.dp.toPx())
            }
        } else {
            ticks.values.forEachIndexed { i, v ->
                val gy = y(v)
                drawLine(grid, Offset(padL - 6.dp.toPx(), gy), Offset(size.width, gy), strokeWidth = 1.dp.toPx())
                val label = labels[i]
                // Right-aligned against the gutter, centred on its line.
                drawText(label, topLeft = Offset(padL - 10.dp.toPx() - label.size.width, gy - label.size.height / 2f))
            }
        }

        val line = Path().apply {
            moveTo(x(0), y(points[0].value))
            // Midpoint-controlled cubics: smooth without overshooting past the real highs and lows.
            for (i in 1 until points.size) {
                val x0 = x(i - 1); val y0 = y(points[i - 1].value)
                val x1 = x(i); val y1 = y(points[i].value)
                val mx = (x0 + x1) / 2
                cubicTo(mx, y0, mx, y1, x1, y1)
            }
        }
        val fill = Path().apply {
            addPath(line)
            lineTo(padH + w, plotBottom); lineTo(padH, plotBottom); close()
        }

        if (style.baseline && !tight) {
            // Where the range started: the line's distance above or below it is the change printed in the header.
            val by = y(points.first().value)
            drawLine(
                pal.subtext.copy(alpha = 0.55f), Offset(padH, by), Offset(padH + w, by), strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
            )
        }

        clipRect(right = padH + w * reveal + if (reveal >= 1f) edge else 0f) {
            drawPath(fill, Brush.verticalGradient(listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0f))))
            drawPath(line, accent, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        val idx = scrub ?: (points.size - 1)
        if (scrub != null || reveal >= 1f) {
            val cx = x(idx); val cy = y(points[idx].value)
            if (scrub != null) drawLine(accent.copy(alpha = 0.45f), Offset(cx, 0f), Offset(cx, plotBottom), strokeWidth = 1.dp.toPx())
            drawCircle(accent.copy(alpha = 0.22f), radius = 10.dp.toPx(), center = Offset(cx, cy))
            drawCircle(accent, radius = 4.5.dp.toPx(), center = Offset(cx, cy))
            drawCircle(pal.bg, radius = 1.8.dp.toPx(), center = Offset(cx, cy))
        }
    }
}

/** The chart's optional parts, from Settings -> Chart. */
data class ChartStyle(val values: Boolean = true, val dates: Boolean = true, val baseline: Boolean = true)
