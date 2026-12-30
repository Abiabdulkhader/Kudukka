package com.kalam100.app.data

/**
 * Splits any target savings amount into [boxCount] ascending column values whose
 * sum equals [targetAmount] EXACTLY. Prefers clean round multiples (10, then 5, then 1)
 * and strictly unique progressive amounts whenever mathematically possible.
 */
object AmountAllocator {

    val SUPPORTED_COUNTS: List<Int> = listOf(30, 50, 70, 100)

    fun columnsForCount(boxCount: Int): Int = when (boxCount) {
        30 -> 5   // 5 x 6 exact rectangle
        50 -> 5   // 5 x 10 exact rectangle
        70 -> 7   // 7 x 10 exact rectangle
        100 -> 10 // 10 x 10 exact rectangle
        else -> when {
            boxCount <= 25 -> 5
            boxCount <= 55 -> 5
            boxCount <= 77 -> 7
            else -> 10
        }
    }

    fun generate(targetAmount: Long, boxCount: Int): List<Long> {
        val n = boxCount.coerceIn(1, 200)
        val target = targetAmount.coerceAtLeast(n.toLong())
        val halfNnm1 = n.toLong() * (n.toLong() - 1L) / 2L
        val minDistinct = n.toLong() * (n.toLong() + 1L) / 2L

        // Try clean step units: 10, 5, 1 (so round goals look natural & cash-friendly)
        for (unit in longArrayOf(10L, 5L, 1L)) {
            if (target % unit != 0L) continue
            val t = target / unit
            if (t < minDistinct) continue

            // 1. Prefer an exact integer arithmetic progression with small starting value
            //    (yields 10,30,...,1990 for 100k/100 and 20,40,...,2000 for 101k/100!)
            val maxSlope = ((2.0 * t.toDouble()) / (n.toDouble() * n.toDouble())).toLong() + 2L
            var bestAp: Pair<Long, Long>? = null
            for (d in 1L..maxSlope.coerceAtLeast(1L)) {
                val rem = t - d * halfNnm1
                if (rem > 0L && rem % n.toLong() == 0L) {
                    val a = rem / n.toLong()
                    if (a >= 1L) {
                        bestAp = a to d
                    }
                }
            }
            if (bestAp != null) {
                val (a, d) = bestAp
                return List(n) { i -> (a + i.toLong() * d) * unit }
            }

            // 2. Otherwise use largest integer step d >= 1 with start >= 1 and add remainder
            //    to the suffix so every single column stays strictly increasing & unique!
            val dMax = (t - n.toLong()) / halfNnm1
            if (dMax >= 1L) {
                val rem = t - dMax * halfNnm1
                val a = rem / n.toLong()
                val r = (rem % n.toLong()).toInt()
                if (a >= 1L) {
                    return List(n) { i ->
                        val v = a + i.toLong() * dMax + if (i >= n - r) 1L else 0L
                        v * unit
                    }
                }
            }
        }

        // Fallback when target < n*(n+1)/2 (strictly unique positive integers cannot sum to target)
        val q = target / n.toLong()
        val r = (target % n.toLong()).toInt()
        return List(n) { i -> q + if (i >= n - r) 1L else 0L }
    }
}
