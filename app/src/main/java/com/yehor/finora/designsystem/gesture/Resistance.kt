package com.yehor.finora.designsystem.gesture

import kotlin.math.abs
import kotlin.math.sign

/** How hard a past-the-edge drag resists: the classic iOS rubber-band constant. */
internal const val RUBBER_BAND = 0.55f

/**
 * Rubber-band resistance: how far content moves for a drag of [x] px past an edge, never more than
 * [limit] px. The further the drag goes, the less the content follows, so a soft boundary reads as
 * "nothing more here" instead of a frozen hard stop. Keeps the sign of [x]; 0 for a non-positive [limit].
 */
internal fun rubberBand(x: Float, limit: Float): Float {
    if (limit <= 0f) return 0f
    val distance = abs(x)
    return sign(x) * distance * limit * RUBBER_BAND / (limit + RUBBER_BAND * distance)
}

/**
 * The inverse of [rubberBand]: the drag that puts content at [y] px. Lets a drag that grabs content
 * mid-animation carry on from where the content is. [y] is clamped just inside [limit].
 */
internal fun rubberBandInverse(y: Float, limit: Float): Float {
    if (limit <= 0f) return 0f
    val distance = abs(y).coerceAtMost(limit * 0.99f)
    return sign(y) * distance * limit / (RUBBER_BAND * (limit - distance))
}

/**
 * How fast content under [rubberBand] moves per px of finger travel at a drag of [x] px: multiply a
 * finger velocity by it to hand the content's own velocity to a spring.
 */
internal fun rubberBandSlope(x: Float, limit: Float): Float {
    if (limit <= 0f) return 0f
    val denominator = limit + RUBBER_BAND * abs(x)
    return limit * limit * RUBBER_BAND / (denominator * denominator)
}
