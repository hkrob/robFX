package app.robfx.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import app.robfx.data.Range
import app.robfx.ui.ChartAxis
import app.robfx.ui.ChartStyle
import java.time.LocalDate

/**
 * The labelled chart a tall single-pair widget shows instead of its sparkline. Same rules as the app's chart - round-
 * valued gridlines from [ChartAxis.ticks], dates from [ChartAxis.dateTicks], a dashed starting line, each switched by
 * Settings -> Chart - but drawn to a bitmap, since a widget can't draw freely.
 *
 * [dates] may be null for a series cached before dates were kept; the chart then simply has no date labels.
 */
fun chartBitmap(
    values: List<Double>,
    dates: List<LocalDate>?,
    range: Range,
    widthPx: Int,
    heightPx: Int,
    density: Float,
    lineColor: Int,
    labelColor: Int,
    style: ChartStyle,
): Bitmap {
    val bmp = Bitmap.createBitmap(widthPx.coerceAtLeast(2), heightPx.coerceAtLeast(2), Bitmap.Config.ARGB_8888)
    if (values.size < 2) return bmp
    val canvas = Canvas(bmp)
    val lo = values.min()
    val hi = values.max()
    val span = (hi - lo).takeIf { it > 0 } ?: (hi * 0.001).coerceAtLeast(1e-9)
    fun dp(v: Float) = v * density

    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = labelColor; textSize = dp(10f) }
    val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = labelColor; alpha = 60; strokeWidth = dp(1f) }
    val ticks = if (style.values) ChartAxis.ticks(lo, hi) else null
    val dateTicks = if (style.dates && dates != null && dates.size == values.size) ChartAxis.dateTicks(dates, range) else emptyList()

    val textH = text.fontMetrics.let { it.descent - it.ascent }
    val padV = dp(8f)
    val padL = ticks?.labels?.maxOfOrNull { text.measureText(it) }?.let { it + dp(10f) } ?: dp(4f)
    val padR = dp(6f)
    val bottom = heightPx - if (dateTicks.isEmpty()) 0f else textH + dp(4f)
    val w = widthPx - padL - padR
    val h = bottom - padV * 2
    fun x(i: Int) = padL + i.toFloat() / (values.size - 1) * w
    fun y(v: Double) = padV + (1 - ((v - lo) / span)).toFloat() * h

    ticks?.values?.forEachIndexed { i, v ->
        val gy = y(v)
        canvas.drawLine(padL - dp(4f), gy, widthPx.toFloat(), gy, grid)
        val label = ticks.labels[i]
        canvas.drawText(label, padL - dp(7f) - text.measureText(label), gy - (text.fontMetrics.ascent + text.fontMetrics.descent) / 2, text)
    }

    var lastRight = Float.NEGATIVE_INFINITY
    for (tick in dateTicks) {
        val cx = x(tick.index)
        val lw = text.measureText(tick.label)
        val left = (cx - lw / 2).coerceAtLeast(0f)
        if (left < lastRight + dp(6f) || left + lw > widthPx) continue
        lastRight = left + lw
        canvas.drawLine(cx, padV, cx, bottom, grid)
        canvas.drawText(tick.label, left, heightPx - text.fontMetrics.descent, text)
    }

    if (style.baseline) {
        val by = y(values.first())
        val dash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = labelColor; alpha = 140; strokeWidth = dp(1f); this.style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(dp(3f), dp(3f)), 0f)
        }
        canvas.drawPath(Path().apply { moveTo(padL, by); lineTo(padL + w, by) }, dash)
    }

    val line = Path().apply {
        moveTo(x(0), y(values[0]))
        for (i in 1 until values.size) {
            val mx = (x(i - 1) + x(i)) / 2
            cubicTo(mx, y(values[i - 1]), mx, y(values[i]), x(i), y(values[i]))
        }
    }
    val fill = Path(line).apply { lineTo(padL + w, bottom); lineTo(padL, bottom); close() }
    canvas.drawPath(fill, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, padV, 0f, bottom, (lineColor and 0x00FFFFFF) or (0x40 shl 24), lineColor and 0x00FFFFFF, Shader.TileMode.CLAMP)
    })
    canvas.drawPath(line, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.style = Paint.Style.STROKE; color = lineColor; strokeWidth = dp(2f)
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    })
    val end = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = lineColor }
    canvas.drawCircle(x(values.size - 1), y(values.last()), dp(3.5f), end)
    return bmp
}
