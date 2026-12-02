package com.yehor.finora.ui.navigation

import com.yehor.finora.designsystem.gesture.SwipeDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TabSwipeTest {
    @Test fun `neighbours follow bar order`() {
        assertEquals(Tab.TRANSACTIONS, Tab.DASHBOARD.neighbour(SwipeDirection.NEXT))
        assertEquals(Tab.ACCOUNTS, Tab.STATISTICS.neighbour(SwipeDirection.PREVIOUS))
    }

    @Test fun `no wrap around at the ends`() {
        assertNull(Tab.DASHBOARD.neighbour(SwipeDirection.PREVIOUS))
        assertNull(Tab.STATISTICS.neighbour(SwipeDirection.NEXT))
    }
}
