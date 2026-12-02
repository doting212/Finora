package com.yehor.finora.designsystem.gesture

import android.view.ViewConfiguration
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Direction of a horizontal swipe: [PREVIOUS] steps back (finger moved right), [NEXT] steps forward (finger moved left). */
enum class SwipeDirection { PREVIOUS, NEXT }

/** A horizontal drag must cover this fraction of the container width to count as a swipe. */
internal const val SWIPE_DISTANCE_FRACTION = 0.25f

/** A fling must also cover at least this horizontal distance, so a quick twitch is not a swipe. */
internal val SWIPE_MIN_FLING_DISTANCE = 24.dp

/**
 * Decides whether a finished drag is a swipe.
 *
 * A gesture counts when it is mainly horizontal ([abs] of `dx` greater than `dy`) and either
 * covers at least [SWIPE_DISTANCE_FRACTION] of [width], or is a fling at least
 * [minFlingVelocity] px/s in the drag direction that covers at least [minFlingDistance].
 * Returns `null` otherwise.
 * `dx < 0` (finger moved left) is [SwipeDirection.NEXT].
 *
 * Used by the tab bar swipe and the transaction editor's kind swipe. Thresholds may be tuned after device testing.
 *
 * @param dx total horizontal drag in px
 * @param dy total vertical drag in px
 * @param velocityX horizontal fling velocity in px/s
 * @param width container width in px; a non-positive width never produces a distance swipe
 * @param minFlingVelocity minimum fling speed in px/s
 * @param minFlingDistance minimum horizontal drag in px for the fling path
 */
internal fun swipeDecision(
    dx: Float,
    dy: Float,
    velocityX: Float,
    width: Float,
    minFlingVelocity: Float,
    minFlingDistance: Float,
): SwipeDirection? {
    if (abs(dx) <= abs(dy)) return null
    val byDistance = width > 0f && abs(dx) >= width * SWIPE_DISTANCE_FRACTION
    val byFling = abs(velocityX) >= minFlingVelocity &&
        (velocityX < 0f) == (dx < 0f) &&
        abs(dx) >= minFlingDistance
    if (!byDistance && !byFling) return null
    return if (dx < 0f) SwipeDirection.NEXT else SwipeDirection.PREVIOUS
}

/**
 * Calls [onNext] or [onPrevious] when a one-finger drag over this element ends as a swipe
 * ([swipeDecision] against this element's width). Does nothing while [enabled] is false.
 *
 * Children see each event first. Until the drag claims the gesture, it is abandoned as soon as
 * any change is consumed, so a child that handles a horizontal drag itself (a scrolling row, a
 * pager, a title swipe) must consume its move changes, which the standard scroll and drag
 * detectors do. A consumed down alone (a clickable child) does not block the swipe.
 *
 * Claim: once the finger has moved more than twice the touch slop horizontally, and at least
 * twice as far horizontally as vertically, with nothing consumed so far, this modifier owns the
 * gesture and consumes the finger's moves from then on. That cancels a clickable child's tap, so
 * swiping across a clickable row (a list row, a keypad key) swipes instead of clicking it. The margin is there so a
 * tap that drifts a little sideways stays a tap, and a slanted vertical drag still reaches a
 * vertical list. Children claim at the plain touch slop, earlier, so a child that handles the
 * drag (and consumes from its first move past touch slop) keeps it. Before the claim nothing is
 * consumed.
 *
 * Acts on release only; a second finger or a cancelled gesture does nothing.
 */
fun Modifier.horizontalSwipe(onPrevious: () -> Unit, onNext: () -> Unit, enabled: Boolean): Modifier = composed {
    val context = LocalContext.current
    val minFling = remember(context) {
        ViewConfiguration.get(context).scaledMinimumFlingVelocity.toFloat()
    }
    val minFlingDistance = with(LocalDensity.current) { SWIPE_MIN_FLING_DISTANCE.toPx() }
    val currentOnPrevious by rememberUpdatedState(onPrevious)
    val currentOnNext by rememberUpdatedState(onNext)
    pointerInput(enabled) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val tracker = VelocityTracker()
            tracker.addPosition(down.uptimeMillis, down.position)
            var claimed = false
            while (true) {
                // A cancelled gesture arrives as an up that is already consumed before any child
                // sees it; a child's own up.consume() only happens later, in the Main pass.
                val initial = awaitPointerEvent(PointerEventPass.Initial)
                if (initial.changes.any { it.id == down.id && !it.pressed && it.isConsumed }) {
                    return@awaitEachGesture
                }
                val event = awaitPointerEvent()
                if (event.changes.count { it.pressed } > 1) return@awaitEachGesture
                val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                if (!claimed && event.changes.any { it.isConsumed }) return@awaitEachGesture
                tracker.addPosition(change.uptimeMillis, change.position)
                val drag = change.position - down.position
                if (!change.pressed) {
                    when (
                        swipeDecision(
                            dx = drag.x,
                            dy = drag.y,
                            velocityX = tracker.calculateVelocity().x,
                            width = size.width.toFloat(),
                            minFlingVelocity = minFling,
                            minFlingDistance = minFlingDistance,
                        )
                    ) {
                        SwipeDirection.NEXT -> currentOnNext()
                        SwipeDirection.PREVIOUS -> currentOnPrevious()
                        null -> Unit
                    }
                    return@awaitEachGesture
                }
                if (!claimed) {
                    claimed = abs(drag.x) > 2 * viewConfiguration.touchSlop && abs(drag.x) > 2 * abs(drag.y)
                }
                if (claimed) change.consume()
            }
        }
    }
}
