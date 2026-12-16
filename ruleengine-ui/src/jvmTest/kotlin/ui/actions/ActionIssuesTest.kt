package ui.actions

import ui.actions.model.EditableAction
import ui.schema.IssueLevel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ActionIssuesTest {

    @Test
    fun `two arguments are an error that names the one-argument limit`() {
        val action = EditableAction(name = "audit", argTypes = listOf("string", "integer"))

        val issues = ActionIssues.ofAction(action = action)

        assertEquals(
            expected = listOf(IssueLevel.ERROR),
            actual = issues.map { issue -> issue.level },
        )
        assertEquals(
            expected = "2 arguments, but the rule language allows at most 1 per action, " +
                "so this action cannot be used.",
            actual = issues.single().message,
        )
    }

    @Test
    fun `one argument is no issue`() {
        val action = EditableAction(name = "label", argTypes = listOf("string"))

        assertTrue(actual = ActionIssues.ofAction(action = action).isEmpty())
    }
}
