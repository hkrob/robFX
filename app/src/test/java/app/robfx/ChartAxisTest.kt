package app.robfx

import app.robfx.data.Range
import app.robfx.ui.ChartAxis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class ChartAxisTest {
    private val en = Locale.UK

    @Test fun audUsdOverSixMonthsGetsTwoCentSteps() {
        // The range in the reference chart: AUD/USD from 0.6388 to 0.7208.
        val t = ChartAxis.ticks(0.6388, 0.7208, locale = en)
        assertEquals(listOf("0.64", "0.66", "0.68", "0.70", "0.72"), t.labels)
    }

    @Test fun everyLineSitsInsideTheData() {
        val t = ChartAxis.ticks(5.0886, 5.2081, locale = en)
        assertTrue(t.values.size in 3..5)
        assertTrue(t.values.all { it in 5.0886..5.2081 })
    }

    @Test fun aPeggedPairGetsEnoughPrecisionToTellItsLinesApart() {
        val t = ChartAxis.ticks(7.7912, 7.8064, locale = en)
        assertEquals(t.labels.size, t.labels.toSet().size)
        assertTrue(t.labels.all { it.startsWith("7.7") || it.startsWith("7.8") })
        assertTrue(t.labels.first().substringAfter('.').length >= 3)
    }

    @Test fun largeValuesKeepTheirThousandsSeparators() {
        val t = ChartAxis.ticks(14_850.0, 16_120.0, locale = en)
        assertEquals(listOf("15,000", "15,500", "16,000"), t.labels)
    }

    @Test fun labelsFollowTheLocalesDecimalMark() {
        assertEquals(listOf("0,64", "0,66", "0,68", "0,70", "0,72"), ChartAxis.ticks(0.6388, 0.7208, locale = Locale.GERMANY).labels)
    }

    @Test fun noRangeMeansNoLines() {
        assertTrue(ChartAxis.ticks(7.8, 7.8).values.isEmpty())
        assertTrue(ChartAxis.ticks(Double.NaN, 1.0).values.isEmpty())
    }

    private fun days(from: String, to: String) =
        generateSequence(LocalDate.parse(from)) { it.plusDays(1) }.takeWhile { !it.isAfter(LocalDate.parse(to)) }.toList()

    @Test fun sixMonthsAreLabelledByMonthWithTheYearOnJanuary() {
        val ticks = ChartAxis.dateTicks(days("2026-10-17", "2027-04-16"), Range.M6, en)
        assertEquals(listOf("Nov", "Dec", "2027", "Feb", "Mar", "Apr"), ticks.map { it.label })
    }

    @Test fun aTickSitsOnTheFirstPointOfItsPeriod() {
        val d = days("2026-11-17", "2026-12-17")
        val ticks = ChartAxis.dateTicks(d, Range.M6, en)
        assertEquals(listOf(LocalDate.parse("2026-12-01")), ticks.map { d[it.index] })
    }

    @Test fun aMonthIsLabelledWeeklyFromMonday() {
        val d = days("2026-11-17", "2026-12-17")
        val ticks = ChartAxis.dateTicks(d, Range.M1, en)
        assertTrue(ticks.all { d[it.index].dayOfWeek == java.time.DayOfWeek.MONDAY })
        assertEquals("23 Nov", ticks.first().label)
    }

    @Test fun aWeekLabelsEveryDayIncludingTheFirst() {
        val ticks = ChartAxis.dateTicks(days("2026-12-10", "2026-12-16"), Range.W1, en)
        assertEquals(listOf("Thu", "Fri", "Sat", "Sun", "Mon", "Tue", "Wed"), ticks.map { it.label })
    }

    @Test fun fiveYearsAreLabelledByYear() {
        val d = days("2021-12-17", "2026-12-17").filterIndexed { i, _ -> i % 7 == 0 }
        assertEquals(listOf("2022", "2023", "2024", "2025", "2026"), ChartAxis.dateTicks(d, Range.Y5, en).map { it.label })
    }

    @Test fun oneYearIsLabelledByQuarter() {
        val labels = ChartAxis.dateTicks(days("2025-12-17", "2026-12-17"), Range.Y1, en).map { it.label }
        assertEquals(listOf("2026", "Apr", "Jul", "Oct"), labels)
    }
}
