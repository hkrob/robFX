package app.robfx.ui

import app.robfx.data.Range
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.IsoFields
import java.util.Locale

/**
 * Round values for the chart's horizontal gridlines: 0.66 / 0.68 / 0.70 / 0.72, not the min, mid and max of whatever
 * the data happened to do. Round steps are what make the lines readable at a glance - a reader can count from one to
 * the next - and the label precision follows the step, so a pegged pair gets 7.790 / 7.795 rather than 7.79 three times.
 */
object ChartAxis {
    /** Each step's mantissa, largest first. No 2.5: 0.650 / 0.675 / 0.700 is harder to count along than 0.66 / 0.68. */
    private val mantissas = listOf("5", "2", "1").map(::BigDecimal)

    data class Ticks(val values: List<Double>, val labels: List<String>)

    /**
     * The coarsest round step that puts between [min] and [max] gridlines inside [lo]..[hi], with labels formatted
     * for [locale]. Empty when there is no range to divide.
     */
    fun ticks(lo: Double, hi: Double, min: Int = 3, max: Int = 5, locale: Locale = Locale.getDefault()): Ticks {
        val span = hi - lo
        if (!(span > 0) || !lo.isFinite() || !hi.isFinite()) return Ticks(emptyList(), emptyList())
        val top = Math.floor(Math.log10(span)).toInt()
        // Coarse to fine: the first step that yields enough lines wins, so the chart never gets more than it needs.
        for (power in top downTo top - 3) {
            for (m in mantissas) {
                val step = m.scaleByPowerOfTen(power)
                val first = BigDecimal(lo).divide(step, 0, java.math.RoundingMode.CEILING).multiply(step)
                val values = generateSequence(first) { it + step }.takeWhile { it.toDouble() <= hi }.take(max + 1).toList()
                if (values.size in min..max) return Ticks(values.map { it.toDouble() }, format(values, step, locale))
            }
        }
        return Ticks(emptyList(), emptyList())
    }

    private fun format(values: List<BigDecimal>, step: BigDecimal, locale: Locale): List<String> {
        val decimals = step.stripTrailingZeros().scale().coerceAtLeast(0)
        val nf = NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = decimals
            maximumFractionDigits = decimals
            isGroupingUsed = true
        }
        return values.map { nf.format(it) }
    }

    data class DateTick(val index: Int, val label: String)

    /**
     * Where the date labels go: at each point where the series crosses into a new day (1W), week (1M), month (3M, 6M),
     * quarter (1Y) or year (5Y). The first point gets one only on 1W - elsewhere it would sit on the chart's edge and say
     * nothing the range button doesn't. Within a year's labels January shows the year instead, so a range that crosses
     * New Year still says which year is which.
     */
    fun dateTicks(dates: List<LocalDate>, range: Range, locale: Locale = Locale.getDefault()): List<DateTick> {
        if (dates.size < 2) return emptyList()
        val day = DateTimeFormatter.ofPattern("EEE", locale)
        val dayMonth = DateTimeFormatter.ofPattern("d MMM", locale)
        val month = DateTimeFormatter.ofPattern("MMM", locale)
        val year = DateTimeFormatter.ofPattern("yyyy", locale)
        fun key(d: LocalDate): Any = when (range) {
            Range.W1 -> d
            Range.M1 -> d.get(IsoFields.WEEK_BASED_YEAR) * 100 + d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
            Range.M3, Range.M6 -> d.year * 100 + d.monthValue
            Range.Y1 -> d.year * 10 + d.get(IsoFields.QUARTER_OF_YEAR)
            Range.Y5 -> d.year
        }
        fun label(d: LocalDate): String = when (range) {
            Range.W1 -> d.format(day)
            Range.M1 -> d.format(dayMonth)
            Range.M3, Range.M6, Range.Y1 -> if (d.monthValue == 1) d.format(year) else d.format(month)
            Range.Y5 -> d.format(year)
        }
        return buildList {
            if (range == Range.W1) add(DateTick(0, label(dates[0])))
            for (i in 1 until dates.size) {
                if (key(dates[i]) != key(dates[i - 1])) add(DateTick(i, label(dates[i])))
            }
        }
    }
}
