package app.robfx.data

/**
 * Combines several sources into one rate. Each source is crossed independently
 * (to/from through its own USD base) and the median of those crosses wins, so a
 * single bad table can't move the answer once there are three of them.
 */
object Consensus {
    /** ECB reference rates and mid-market feeds routinely differ by a couple of tenths of a percent; beyond this, say so. */
    const val DIVERGENCE = 0.005
    const val FRESH_MS = 12L * 60 * 60 * 1000

    /**
     * A source whose data is this much older than the freshest source's is left out. Daily feeds are all "fresh" when
     * fetched, but on 25 Nov 2026 two of three were still on the previous day while AUD/HKD had moved 1%: their median
     * outvoted the one current source and the pill still said the sources agreed.
     */
    const val LAG_MS = 18L * 60 * 60 * 1000

    /**
     * When at least two intraday sources have data this close to the freshest, only they vote. A daily table can be
     * minutes old and still carry yesterday's rate, so "live" is the source's nature, not its timestamp. On 10 Dec 2026 AUD fell 1% in the
     * afternoon: Coinbase and Wise had it, while the ECB's 15:00 fixing, ExchangeRate-API's midnight table and a lagging
     * FloatRates were all inside [LAG_MS] and outvoted them, leaving AUD/HKD 0.5% high.
     */
    const val LIVE_MS = 2L * 60 * 60 * 1000

    /** Freshest data older than this, on a trading day, is flagged as delayed rather than passed off as current. */
    const val DELAYED_MS = 6L * 60 * 60 * 1000

    /**
     * Forex trades from Sunday ~21:00 UTC (Sydney's open) to Friday ~22:00 UTC (New York's close). Outside that window
     * Friday's close *is* the latest rate, so old data is expected and not worth a warning.
     */
    fun marketOpen(now: Long): Boolean {
        val t = java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneOffset.UTC)
        return when (t.dayOfWeek) {
            java.time.DayOfWeek.SATURDAY -> false
            java.time.DayOfWeek.SUNDAY -> t.hour >= 21
            java.time.DayOfWeek.FRIDAY -> t.hour < 22
            else -> true
        }
    }

    fun pair(tables: Collection<RateTable>, from: String, to: String, now: Long): PairRate? {
        if (tables.isEmpty()) return null
        val fresh = tables.filter { now - it.fetchedAt <= FRESH_MS }
        val pool = fresh.ifEmpty { tables }.filter { it.rates[from] != null && it.rates[to] != null }
        val newest = pool.maxOfOrNull { it.dataTime } ?: return null
        val current = pool.filter { newest - it.dataTime <= LAG_MS }
        val live = current.filter { it.intraday && newest - it.dataTime <= LIVE_MS }
        val use = if (live.size >= 2) live else current

        val per = LinkedHashMap<String, Double>()
        for (t in use) {
            val f = t.rates[from] ?: continue
            val q = t.rates[to] ?: continue
            if (f > 0 && q > 0) per[t.source] = q / f
        }
        if (per.isEmpty()) return null

        val v = per.values.sorted()
        val median = if (v.size % 2 == 1) v[v.size / 2] else (v[v.size / 2 - 1] + v[v.size / 2]) / 2
        val spread = if (v.size > 1) (v.last() - v.first()) / median else 0.0
        val quality = when {
            fresh.isEmpty() -> Quality.Stale
            marketOpen(now) && now - newest > DELAYED_MS -> Quality.Delayed
            v.size == 1 -> Quality.Single
            spread > DIVERGENCE -> Quality.Divergent
            else -> Quality.Consensus
        }
        // The time shown is when the newest numbers were set, not merely when they were downloaded.
        return PairRate(median, per, spread, quality, minOf(newest, use.maxOf { it.fetchedAt }))
    }
}
