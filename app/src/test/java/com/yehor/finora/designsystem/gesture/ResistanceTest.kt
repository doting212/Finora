package com.yehor.finora.designsystem.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResistanceTest {
    private val limit = 100f

    @Test
    fun `no drag stays at rest`() = assertEquals(0f, rubberBand(0f, limit), 0f)
    @Test
    fun `follows almost 1 to RUBBER_BAND at the start`() =
        assertEquals(RUBBER_BAND, rubberBand(1f, limit), 0.01f)

    @Test
    fun `never reaches the limit`() = assertTrue(rubberBand(1_000_000f, limit) < limit)
    @Test
    fun `keeps the sign of the drag`() =
        assertEquals(-rubberBand(40f, limit), rubberBand(-40f, limit), 0f)

    @Test
    fun `resists more the further it goes`() =
        assertTrue(
            rubberBand(200f, limit) - rubberBand(100f, limit) < rubberBand(
                100f,
                limit
            ) - rubberBand(0f, limit)
        )

    @Test
    fun `no limit means no movement`() = assertEquals(0f, rubberBand(50f, 0f), 0f)

    @Test
    fun `inverse undoes the band`() {
        for (x in listOf(-300f, -20f, 0f, 5f, 80f, 400f)) {
            assertEquals(x, rubberBandInverse(rubberBand(x, limit), limit), 0.01f)
        }
    }

    @Test
    fun `inverse stays finite at the limit`() =
        assertTrue(rubberBandInverse(limit, limit).isFinite())

    @Test
    fun `slope matches the band's change`() {
        val x = 60f
        val numeric = (rubberBand(x + 0.01f, limit) - rubberBand(x - 0.01f, limit)) / 0.02f
        assertEquals(numeric, rubberBandSlope(x, limit), 0.001f)
    }
}
