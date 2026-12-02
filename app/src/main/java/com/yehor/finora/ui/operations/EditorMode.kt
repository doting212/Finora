package com.yehor.finora.ui.operations

import androidx.annotation.Keep
import com.yehor.finora.designsystem.gesture.SwipeDirection

/**
 * The three tabs of the unified transaction editor; the `kind` of the editor's navigation keys.
 * Kept so its serializer survives minification.
 */
@Keep
enum class EditorMode {
    EXPENSE,
    INCOME,
    TRANSFER,
}

/** The kind one step away in [direction], in pill order, or `null` at either end (no wrap). */
fun EditorMode.neighbour(direction: SwipeDirection): EditorMode? {
    val offset = if (direction == SwipeDirection.NEXT) 1 else -1
    return EditorMode.entries.getOrNull(ordinal + offset)
}
