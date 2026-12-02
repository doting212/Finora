package com.yehor.finora.ui.analytics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TrendCardDataTest {
    private fun window(startDay: Int, days: Int): ChartWindow {
        val start = LocalDate.of(2026, 1, 1).plusDays(startDay.toLong())
        return ChartWindow(start, start.plusDays(days - 1L))
    }

    @Test fun `first data is always shown`() = assertTrue(keepsTrend(null, window(0, 30), window(40, 7)))

    @Test fun `the window's own data is shown`() = assertTrue(keepsTrend(window(0, 30), window(10, 30), window(10, 30)))

    @Test fun `a pan that outruns the loads still takes same-length data`() =
        assertTrue(keepsTrend(window(0, 30), window(5, 30), window(12, 30)))

    @Test fun `a pinch waits for data of its own length`() =
        assertFalse(keepsTrend(window(0, 30), window(0, 30), window(3, 20)))
}
