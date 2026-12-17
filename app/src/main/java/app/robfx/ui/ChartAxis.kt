package app.robfx.ui

import java.math.BigDecimal
import java.text.NumberFormat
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
}
