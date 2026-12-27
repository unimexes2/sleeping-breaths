package app.sleepingbreaths

const val USUAL_LIMIT = 30
/** Up to the fastest that can be tapped: a backup must accept every number that counting can save. */
val POSSIBLE_RATES = 1..(60_000 / Counter.BOUNCE_MS).toInt()
val POSSIBLE_LIMITS = 10..100

/**
 * Below this, missed taps are more likely than such slow breathing, so the result asks for another count.
 * Healthy sleeping dogs average 13 (Rishniw 2012) and 6 can be normal (Clinician's Brief). Cats breathe faster: about 21 when
 * healthy (Ljungvall 2014), and the lowest average among 22 treated cats was 13 (Porciello 2016).
 */
val Pet.suspiciouslyLow get() = if (isCat) 10 else 6

fun perMinute(breaths: Int, seconds: Int): Int = Math.round(breaths * 60f / seconds)

/** One timed count. Times are milliseconds from a clock that never jumps (elapsedRealtime). */
class Counter(val seconds: Int, private val startedAt: Long) {
    private val taps = ArrayList<Long>()
    val breaths get() = taps.size

    fun left(now: Long): Long = (startedAt + seconds * 1000L - now).coerceAtLeast(0)
    fun isOver(now: Long) = left(now) == 0L

    /** Returns false for a tap that doesn't count: too late, or a finger bouncing on the glass. */
    fun tap(now: Long): Boolean {
        if (isOver(now)) return false
        if (taps.isNotEmpty() && now - taps.last() < BOUNCE_MS) return false
        return taps.add(now)
    }

    fun takeBack() {
        taps.removeLastOrNull()
    }

    companion object {
        /** Two breaths this close would be 300 a minute, which no dog or cat reaches. */
        const val BOUNCE_MS = 200L
    }
}
