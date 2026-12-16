package ui.diagrams.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DiagramZoomStateTest {
    @Test
    fun `zoom in stops at 170 percent without drifting`() {
        val state = DiagramZoomState()

        repeat(times = 20) { state.zoomIn() }

        assertEquals(expected = "170%", actual = state.percentLabel)
        assertFalse(actual = state.canZoomIn)
        assertTrue(actual = state.canZoomOut)
    }

    @Test
    fun `zoom out stops at 70 percent and reset returns to 100`() {
        val state = DiagramZoomState()

        repeat(times = 20) { state.zoomOut() }
        assertEquals(expected = "70%", actual = state.percentLabel)
        assertFalse(actual = state.canZoomOut)

        state.reset()
        assertEquals(expected = "100%", actual = state.percentLabel)
        assertEquals(expected = 1f, actual = state.zoom)
    }
}
