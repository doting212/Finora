package com.yehor.finora.ui.navigation

import com.yehor.finora.designsystem.gesture.SwipeDirection

/** The tab one step away in [direction], in bar order, or `null` at either end (no wrap). */
fun Tab.neighbour(direction: SwipeDirection): Tab? {
    val offset = if (direction == SwipeDirection.NEXT) 1 else -1
    return Tab.entries.getOrNull(ordinal + offset)
}
