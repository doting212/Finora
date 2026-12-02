package com.yehor.finora.designsystem.component.sheet

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailsSheetLogicTest {
    private fun dismisses(offset: Float, velocity: Float) =
        sheetDragDismisses(offset, velocity, dismissDistance = 200f, dismissVelocity = 1200f, keepVelocity = 300f)

    @Test fun `past the line and still dismisses`() = assertTrue(dismisses(offset = 250f, velocity = 0f))
    @Test fun `short of the line and slow stays`() = assertFalse(dismisses(offset = 150f, velocity = 500f))
    @Test fun `fast fling down dismisses from anywhere`() = assertTrue(dismisses(offset = 10f, velocity = 1300f))
    @Test fun `pushing back up past the line stays`() = assertFalse(dismisses(offset = 250f, velocity = -400f))
    @Test fun `a slight upward drift past the line still dismisses`() = assertTrue(dismisses(offset = 250f, velocity = -100f))
}
