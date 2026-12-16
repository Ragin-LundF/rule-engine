package ui.builder.components.row

import ui.builder.model.mutable.MutableConditionNode
import kotlin.test.Test
import kotlin.test.assertEquals

/** The group header's meaning follows the parser: AND binds tighter than OR. */
class GroupMeaningTest {

    private fun groupOf(vararg joins: String, negated: Boolean = false): MutableConditionNode.Group {
        val first = MutableConditionNode.Group(id = "c1")
        val rest = joins.mapIndexed { index, join ->
            MutableConditionNode.Group(id = "c${index + 2}", joinToPrevious = join)
        }
        return MutableConditionNode.Group(id = "g", nodes = listOf(first) + rest, negated = negated)
    }

    private fun meaningOf(vararg joins: String, negated: Boolean = false, number: String = "2"): String {
        return groupMeaning(group = groupOf(joins = joins, negated = negated), number = number)
    }

    @Test
    fun `an empty group and a one-row group read as all of these`() {
        val empty = MutableConditionNode.Group(id = "g")

        assertEquals(expected = "All of these", actual = groupMeaning(group = empty, number = "2"))
        assertEquals(expected = "All of these", actual = meaningOf())
    }

    @Test
    fun `uniform joins read as any or all, a blank join counts as AND like the generator`() {
        assertEquals(expected = "Any of these", actual = meaningOf("or", "or"))
        assertEquals(expected = "All of these", actual = meaningOf("and", ""))
        assertEquals(expected = "2.1 OR (2.2 AND 2.3)", actual = meaningOf("or", ""))
    }

    @Test
    fun `a mixed group brackets each AND run, in either order`() {
        assertEquals(expected = "2.1 OR (2.2 AND 2.3)", actual = meaningOf("or", "and"))
        assertEquals(expected = "(2.1 AND 2.2) OR 2.3", actual = meaningOf("and", "or"))
    }

    @Test
    fun `a negated nested mixed group keeps its full row numbers behind the NOT prefix`() {
        assertEquals(
            expected = "NOT · (3.1.1 AND 3.1.2) OR 3.1.3",
            actual = meaningOf("and", "or", negated = true, number = "3.1"),
        )
        assertEquals(expected = "NOT · Any of these", actual = meaningOf("or", negated = true))
    }

    @Test
    fun `setting all joins changes every join but the first and reports the edit`() {
        val group = groupOf("and", "or", "")
        var edits = 0

        setAllJoins(group = group, join = "or", onEdited = { edits++ })

        assertEquals(expected = listOf("", "or", "or", "or"), actual = group.nodes.map { node -> node.joinToPrevious })
        assertEquals(expected = 1, actual = edits)
    }
}
