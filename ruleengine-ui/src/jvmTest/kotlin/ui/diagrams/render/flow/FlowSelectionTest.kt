package ui.diagrams.render.flow

import kotlin.test.Test
import kotlin.test.assertEquals

class FlowSelectionTest {

    @Test
    fun `fields opened from a selected cluster carry the selection and stay lit`() {
        val selection = FlowSelection(
            selected = "cluster:a",
            lit = setOf("field:a", "field:b", "rule:r"),
            onSelect = {},
            alsoSelected = setOf("field:a", "field:b"),
        )

        assertEquals(expected = true, actual = selection.isSelected(id = "field:a"))
        assertEquals(expected = false, actual = selection.isSelected(id = "rule:r"))
        assertEquals(expected = false, actual = selection.isDimmed(id = "field:b"))
    }
}
