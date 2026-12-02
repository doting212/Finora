package com.yehor.finora.designsystem.gesture

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.yehor.finora.designsystem.motion.FinoraMotion
import com.yehor.finora.designsystem.motion.rememberReduceMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Direction of a horizontal swipe: [PREVIOUS] steps back (finger moved right), [NEXT] steps forward (finger moved left). */
enum class SwipeDirection { PREVIOUS, NEXT }

/** A horizontal drag must cover this fraction of the container width to count as a swipe. */
internal const val SWIPE_DISTANCE_FRACTION = 0.25f

/** A fling must also cover at least this horizontal distance, so a quick twitch is not a swipe. */
internal val SWIPE_MIN_FLING_DISTANCE = 24.dp

/**
 * A fling must be at least this fast (per second) to swipe short of [SWIPE_DISTANCE_FRACTION]. The platform's
 * minimum fling (~50dp/s) let almost any slow release switch; this matches a pager's snap threshold.
 */
internal val SWIPE_MIN_FLING_VELOCITY = 400.dp

/**
 * Whether a drag of ([dx], [dy]) px is clearly horizontal: more than twice [touchSlop] sideways and at least twice
 * as far sideways as vertically. Only such a drag leans the content and can swipe.
 */
internal fun isClaim(dx: Float, dy: Float, touchSlop: Float): Boolean =
    abs(dx) > 2 * touchSlop && abs(dx) > 2 * abs(dy)

/**
 * How far the content can follow the finger, as a fraction of the width: a rubber-band limit. The
 * neighbour is not composed during the drag, so the content only leans toward it; the switch itself
 * is the caller's transition.
 */
internal const val SWIPE_FOLLOW_FRACTION = 0.12f

/** At an end (no neighbour that way) the content leans half as far: there is nothing more there. */
internal const val SWIPE_EDGE_FOLLOW_FRACTION = 0.06f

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
 * The rubber-band limit in px for following a finger travel of [x] px across [width]: finger right
 * (`x > 0`) leans toward the previous neighbour, left toward the next; an end without one leans half as far.
 */
internal fun swipeFollowLimit(
    x: Float,
    width: Float,
    hasPrevious: Boolean,
    hasNext: Boolean
): Float {
    val hasNeighbour = if (x >= 0f) hasPrevious else hasNext
    return width * if (hasNeighbour) SWIPE_FOLLOW_FRACTION else SWIPE_EDGE_FOLLOW_FRACTION
}

/**
 * Where a [horizontalSwipe]'s content is while the finger leans it sideways, and its spring back.
 * Remember it above content that is replaced by the swipe itself (the editor swaps forms between
 * kinds), so the new content picks up the lean and settles instead of jumping.
 */
@Stable
class HorizontalSwipeState internal constructor(private val scope: CoroutineScope) {
    private val offset = Animatable(0f, visibilityThreshold = 0.5f)

    /** The content's horizontal offset in px. */
    val offsetX: Float get() = offset.value

    internal fun follow(px: Float) {
        scope.launch { offset.snapTo(px) }
    }

    /** Springs back to rest, starting at [velocity] px/s (the finger's velocity through the resistance). */
    internal fun release(velocity: Float) {
        scope.launch { offset.animateTo(0f, FinoraMotion.settle(), initialVelocity = velocity) }
    }
}

@Composable
fun rememberHorizontalSwipeState(): HorizontalSwipeState {
    val scope = rememberCoroutineScope()
    return remember(scope) { HorizontalSwipeState(scope) }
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
 * Follow: from the claim, the element leans with the finger under rubber-band resistance (up to
 * [SWIPE_FOLLOW_FRACTION] of its width, [SWIPE_EDGE_FOLLOW_FRACTION] toward a side where [hasPrevious]
 * or [hasNext] is false), so the drag is felt before the release. On release, a cancel or a second
 * finger it springs back to rest ([FinoraMotion.settle]) carrying the finger's velocity, so a committed
 * swipe flows into the caller's transition. A drag that grabs it mid-spring carries on from where it
 * is. [state] holds the lean; hoist it when the swipe replaces the element. No lean under reduce motion.
 *
 * Decides on release only; a second finger or a cancelled gesture does nothing.
 */
fun Modifier.horizontalSwipe(
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    enabled: Boolean,
    hasPrevious: Boolean = true,
    hasNext: Boolean = true,
    state: HorizontalSwipeState? = null,
): Modifier = composed {
    val minFling = with(LocalDensity.current) { SWIPE_MIN_FLING_VELOCITY.toPx() }
    val minFlingDistance = with(LocalDensity.current) { SWIPE_MIN_FLING_DISTANCE.toPx() }
    val reduceMotion = rememberReduceMotion()
    val follow = state ?: rememberHorizontalSwipeState()
    val currentOnPrevious by rememberUpdatedState(onPrevious)
    val currentOnNext by rememberUpdatedState(onNext)
    val currentHasPrevious by rememberUpdatedState(hasPrevious)
    val currentHasNext by rememberUpdatedState(hasNext)
    // The detector sits outside the lean's layer, so the finger's positions are not moved by the lean itself.
    pointerInput(enabled, reduceMotion) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val tracker = VelocityTracker()
            tracker.addPosition(down.uptimeMillis, down.position)
            var claimed = false
            var released = false
            // Finger travel (past the claim) that the lean answers, starting from where the lean already is.
            var claimX = 0f
            var startTravel = 0f
            var travel = 0f
            val width = size.width.toFloat()
            fun limit(x: Float) = swipeFollowLimit(x, width, currentHasPrevious, currentHasNext)
            fun release(velocityX: Float) {
                released = true
                if (!reduceMotion) follow.release(
                    velocityX * rubberBandSlope(
                        travel,
                        limit(travel)
                    )
                )
            }
            try {
                while (true) {
                    // A cancelled gesture arrives as an up that is already consumed before any child
                    // sees it; a child's own up.consume() only happens later, in the Main pass.
                    val initial = awaitPointerEvent(PointerEventPass.Initial)
                    if (initial.changes.any { it.id == down.id && !it.pressed && it.isConsumed }) {
                        return@awaitEachGesture
                    }
                    val event = awaitPointerEvent()
                    if (event.changes.count { it.pressed } > 1) return@awaitEachGesture
                    val change =
                        event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                    if (!claimed && event.changes.any { it.isConsumed }) return@awaitEachGesture
                    tracker.addPosition(change.uptimeMillis, change.position)
                    val drag = change.position - down.position
                    if (!change.pressed) {
                        val velocityX = tracker.calculateVelocity().x
                        if (claimed) release(velocityX)
                        // Only a drag that is clearly horizontal can swipe; a quick flick may lift on the same
                        // event that crosses the claim, so the up's own travel counts too.
                        if (!claimed && !isClaim(drag.x, drag.y, viewConfiguration.touchSlop)) return@awaitEachGesture
                        when (
                            swipeDecision(
                                dx = drag.x,
                                dy = drag.y,
                                velocityX = velocityX,
                                width = width,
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
                        claimed = isClaim(drag.x, drag.y, viewConfiguration.touchSlop)
                        if (claimed) {
                            claimX = drag.x
                            val at = follow.offsetX
                            startTravel = rubberBandInverse(at, limit(at))
                        }
                    }
                    if (claimed) {
                        change.consume()
                        if (!reduceMotion) {
                            travel = startTravel + drag.x - claimX
                            follow.follow(rubberBand(travel, limit(travel)))
                        }
                    }
                }
            } finally {
                // A second finger, a cancel or the detector going away: the lean still goes home.
                if (claimed && !released) release(0f)
            }
        }
    }.then(if (reduceMotion) Modifier else Modifier.graphicsLayer { translationX = follow.offsetX })
}
