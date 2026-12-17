package app.robfx

import app.robfx.ui.ChartAxis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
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
}
