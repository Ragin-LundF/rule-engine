package ui.schema.canvas

import ui.schema.model.FieldReadersModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SchemaCanvasGuardsTest {

    @Test
    fun `a structure whose member a rule reads is refused, naming the rule once`() {
        val readBy = FieldReadersModel(
            byPath = mapOf(
                "owner" to emptyList(),
                "owner.age" to listOf("check-age"),
                "owner.city" to listOf("check-age"),
            ),
        )

        assertEquals(
            expected = "Not removed: owner is read by rule check-age. " +
                "Change those rules first, or the entry stops compiling.",
            actual = SchemaCanvasGuards.blockedRemoval(path = "owner", readBy = readBy),
        )
    }

    @Test
    fun `a field that only shares a name prefix with a read field may go`() {
        val readBy = FieldReadersModel(byPath = mapOf("ownerAge" to listOf("check-age"), "owner" to emptyList()))

        assertNull(actual = SchemaCanvasGuards.blockedRemoval(path = "owner", readBy = readBy))
    }

    @Test
    fun `beyond three readers the rest are counted`() {
        val readBy = FieldReadersModel(byPath = mapOf("zorbleCount" to listOf("r1", "r2", "r3", "r4", "r5")))

        assertEquals(
            expected = "Not removed: zorbleCount is read by rules r1, r2, r3 and 2 more. " +
                "Change those rules first, or the entry stops compiling.",
            actual = SchemaCanvasGuards.blockedRemoval(path = "zorbleCount", readBy = readBy),
        )
    }

    @Test
    fun `while a rule file does not parse every removal is refused`() {
        val readBy = FieldReadersModel(unparsableFile = "rules/a.rule")

        assertEquals(
            expected = "Fix the rule text first: rules/a.rule does not parse.",
            actual = SchemaCanvasGuards.blockedRemoval(path = "zorbleCount", readBy = readBy),
        )
    }
}
