package app.robfx.data

import kotlinx.serialization.Serializable
import java.time.LocalDate

/** One source's view of the world: units of each currency per 1 USD. */
@Serializable
data class RateTable(
    val source: String,
    val fetchedAt: Long,
    val asOf: String? = null,
    val rates: Map<String, Double>,
    /**
     * When the numbers themselves were set, which for a daily source can be most of a day before [fetchedAt]: the ECB
     * publishes once each afternoon, and a CDN can serve yesterday's file. Null means "as fresh as the fetch".
     */
    val dataAt: Long? = null,
    /** The source follows the market through the day, rather than publishing one table a day. See [Consensus.LIVE_MS]. */
    val intraday: Boolean = false,
) {
    val dataTime: Long get() = dataAt ?: fetchedAt
}

@Serializable
data class Snapshot(
    val tables: Map<String, RateTable> = emptyMap(),
    /** Per-pair quotes (Wise), keyed by the pair with its codes in alphabetical order so A/B and B/A share one entry. */
    val quotes: Map<String, RateTable> = emptyMap(),
)

fun pairKey(a: String, b: String) = if (a < b) "$a/$b" else "$b/$a"

/** Stale: nothing fetched for 12h. Delayed: fetched, but even the freshest numbers are hours old while markets trade. */
enum class Quality { Consensus, Single, Divergent, Delayed, Stale }

data class PairRate(
    val rate: Double,
    val perSource: Map<String, Double>,
    val spread: Double,
    val quality: Quality,
    val updatedAt: Long,
)

data class SourceStatus(
    val name: String,
    val ok: Boolean,
    val latencyMs: Long? = null,
    val updatedAt: Long? = null,
    val error: String? = null,
    /** When this source's numbers were set; can be most of a day before [updatedAt] for a daily feed. */
    val dataAt: Long? = null,
)

data class HistoryPoint(val date: LocalDate, val value: Double)

/**
 * The series ending at the live rate. Published history stops at the last published day, so a chart, a sparkline or a
 * "change" built on it alone disagrees with the live rate beside it whenever the market has moved since.
 */
fun List<HistoryPoint>.withLive(rate: PairRate?): List<HistoryPoint> {
    val last = lastOrNull()
    if (rate == null || last == null) return this
    val today = java.time.Instant.ofEpochMilli(rate.updatedAt).atZone(java.time.ZoneOffset.UTC).toLocalDate()
    return when {
        today > last.date -> this + HistoryPoint(today, rate.rate)
        today == last.date -> dropLast(1) + HistoryPoint(today, rate.rate)
        else -> this
    }
}

enum class Range(val label: String, val days: Long) {
    W1("1W", 7), M1("1M", 30), M3("3M", 91), M6("6M", 182), Y1("1Y", 365), Y5("5Y", 1826),
}

enum class ThemeMode(val label: String) { System("Auto"), Light("Light"), Dark("Dark"), Amoled("AMOLED") }
