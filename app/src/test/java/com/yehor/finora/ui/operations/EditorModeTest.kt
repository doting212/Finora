package com.yehor.finora.ui.operations

import androidx.compose.ui.unit.dp
import com.yehor.finora.designsystem.gesture.SwipeDirection.NEXT
import com.yehor.finora.designsystem.gesture.SwipeDirection.PREVIOUS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EditorModeTest {
    @Test
    fun newOpensOnAmount() = assertEquals(EditorStage.AMOUNT, initialStage(isEdit = false))

    @Test
    fun editOpensWithShelf() = assertEquals(EditorStage.DETAILS, initialStage(isEdit = true))

    @Test
    fun tallScreenGetsTheFullKeypad() {
        val layout = editorLayoutFor(700.dp)
        assertEquals(58.dp, layout.keyHeight)
        assertEquals(true, layout.showQuickAmounts)
    }

    @Test
    fun shortScreenShrinksKeysToTheTouchTargetAndDropsQuickAmounts() {
        // 360×640 with a 24dp status bar and 48dp 3-button navigation leaves 568dp.
        val layout = editorLayoutFor(568.dp)
        assertEquals(48.dp, layout.keyHeight)
        assertEquals(false, layout.showQuickAmounts)
    }

    @Test
    fun swipeNextFollowsPillOrder() {
        assertEquals(EditorMode.INCOME, EditorMode.EXPENSE.neighbour(NEXT))
        assertEquals(EditorMode.TRANSFER, EditorMode.INCOME.neighbour(NEXT))
        assertEquals(EditorMode.INCOME, EditorMode.TRANSFER.neighbour(PREVIOUS))
        assertEquals(EditorMode.EXPENSE, EditorMode.INCOME.neighbour(PREVIOUS))
    }

    @Test
    fun noSwipePastExpense() = assertNull(EditorMode.EXPENSE.neighbour(PREVIOUS))

    @Test
    fun noSwipePastTransfer() = assertNull(EditorMode.TRANSFER.neighbour(NEXT))
}
