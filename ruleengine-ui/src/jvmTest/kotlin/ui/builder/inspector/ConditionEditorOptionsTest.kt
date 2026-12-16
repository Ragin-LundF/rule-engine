package ui.builder.inspector

import androidx.compose.material.Surface
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import ui.AppTheme
import ui.builder.model.BuilderAction
import ui.builder.model.BuilderConditionNode
import ui.builder.model.BuilderOperand
import ui.builder.model.BuilderPathStep
import ui.builder.model.BuilderRule
import ui.builder.model.BuilderTerm
import ui.builder.model.LiteralKind
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.catalog.CatalogFieldInfo
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableConditionNode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** C-16's rows: named fields, the NOT and ignoreCase toggles, and "Remove condition" with its refusal. */
@OptIn(ExperimentalTestApi::class)
class ConditionEditorOptionsTest {

    private val fields = BuilderCatalog.of(
        fields = listOf(
            CatalogFieldInfo(id = "colour", type = "text"),
            CatalogFieldInfo(id = "weight", type = "decimal"),
        ),
    )

    @Test
    fun `NOT is a toggle that negates the row`() {
        val state = stateOf(conditions = listOf(plain(id = "c-1", field = "colour", operator = "equals")))
        val condition = (state.conditionNodes.single() as MutableConditionNode.Leaf).inner

        render(state = state, messages = mutableListOf()) {
            onNodeWithText(text = "NOT").assertIsOff().performClick()
            onNodeWithText(text = "✓ NOT").assertIsOn()
        }

        assertTrue(actual = condition.negated, message = "NOT did not negate the row")
    }

    @Test
    fun `the selects are named for assistive technology`() {
        val state = stateOf(conditions = listOf(plain(id = "c-1", field = "colour", operator = "equals")))

        render(state = state, messages = mutableListOf()) {
            onNodeWithContentDescription(label = "Left value").assertIsDisplayed()
            onNodeWithContentDescription(label = "Operator").assertIsDisplayed()
        }
    }

    @Test
    fun `in a narrow editor the operator select stays on the line of the left value`() {
        val state = stateOf(conditions = listOf(plain(id = "c-1", field = "weight", operator = ">")))

        render(state = state, messages = mutableListOf(), width = NARROW_WIDTH) {
            val left = onNodeWithContentDescription(label = "Left value").getUnclippedBoundsInRoot()
            val operator = onNodeWithContentDescription(label = "Operator").getUnclippedBoundsInRoot()
            assertEquals(expected = left.top, actual = operator.top, message = "the hint pushed the select down")
        }
    }

    @Test
    fun `in the side Inspector the fields stack and the options wrap`() {
        val state = stateOf(conditions = listOf(plain(id = "c-1", field = "weight", operator = ">")))

        render(state = state, messages = mutableListOf(), width = TIGHT_WIDTH) {
            val left = onNodeWithContentDescription(label = "Left value").getUnclippedBoundsInRoot()
            val operator = onNodeWithContentDescription(label = "Operator").getUnclippedBoundsInRoot()
            assertTrue(actual = operator.top >= left.bottom, message = "the operator is not below the left value")
            assertEquals(
                expected = left.right - left.left,
                actual = operator.right - operator.left,
                message = "stacked widths differ",
            )
            val options = onNodeWithText(text = "Expression options…").getUnclippedBoundsInRoot()
            assertTrue(actual = options.right <= TIGHT_WIDTH.dp, message = "Expression options… is cut off")
        }
    }

    @Test
    fun `a hint cut short shows in full on hover`() {
        val hint = "a hint far too long to fit into two lines of a field this narrow"

        runDesktopComposeUiTest(width = HINT_WIDTH, height = HEIGHT) {
            setContent {
                AppTheme {
                    Surface {
                        InspectorField(label = "Operator", hint = hint) {}
                    }
                }
            }
            onNodeWithText(text = hint).performMouseInput { moveTo(position = center) }
            mainClock.advanceTimeBy(milliseconds = TOOLTIP_WAIT_MS)
            waitForIdle()
            assertEquals(expected = 2, actual = onAllNodesWithText(text = hint).fetchSemanticsNodes().size)
        }
    }

    @Test
    fun `ignoreCase on a number is disabled and says why where it can be read`() {
        val state = stateOf(conditions = listOf(plain(id = "c-1", field = "weight", operator = ">")))

        render(state = state, messages = mutableListOf()) {
            onNodeWithContentDescription(label = "ignoreCase. Only meaningful on text", substring = true)
                .assertIsNotEnabled()
            onNodeWithText(text = "ignoreCase: Only meaningful on text", substring = true).assertIsDisplayed()
        }
    }

    @Test
    fun `a read ignoreCase on a number can still be cleared`() {
        val state = stateOf(conditions = listOf(plain(id = "c-1", field = "weight", operator = ">")))
        val condition = (state.conditionNodes.single() as MutableConditionNode.Leaf).inner
        condition.ignoreCase = true

        render(state = state, messages = mutableListOf()) {
            onNodeWithText(text = "✓ ignoreCase").assertIsEnabled().assertIsOn().performClick()
        }

        assertFalse(actual = condition.ignoreCase, message = "the read flag could not be cleared")
    }

    @Test
    fun `Remove condition removes the row it edits`() {
        val state = stateOf(
            conditions = listOf(
                plain(id = "c-1", field = "colour", operator = "equals"),
                plain(id = "c-2", field = "weight", operator = ">"),
            ),
        )
        val messages = mutableListOf<String>()

        render(state = state, messages = messages) {
            onNodeWithText(text = "Remove condition").performClick()
        }

        assertEquals(expected = listOf("c-2"), actual = state.conditionNodes.map { node -> node.id })
        assertTrue(actual = messages.isEmpty(), message = "removal was refused: $messages")
    }

    @Test
    fun `removing the last condition is refused with the reason`() {
        val state = stateOf(conditions = listOf(plain(id = "c-1", field = "colour", operator = "equals")))
        val messages = mutableListOf<String>()

        render(state = state, messages = messages) {
            onNodeWithText(text = "Remove condition").performClick()
        }

        assertEquals(expected = listOf("c-1"), actual = state.conditionNodes.map { node -> node.id })
        assertTrue(actual = messages.single().contains("at least one condition"), message = "$messages")
    }

    @Test
    fun `a comparison row is removed from its own editor, but never the last one`() {
        val state = stateOf(
            conditions = listOf(computed(id = "k-1"), plain(id = "c-2", field = "weight", operator = ">")),
        )
        val messages = mutableListOf<String>()

        render(state = state, messages = messages) {
            onNodeWithText(text = "Remove condition").performClick()
        }
        assertEquals(expected = listOf("c-2"), actual = state.conditionNodes.map { node -> node.id })

        val alone = stateOf(conditions = listOf(computed(id = "k-1")))
        render(state = alone, messages = messages) {
            onNodeWithText(text = "Remove condition").performClick()
        }
        assertEquals(expected = listOf("k-1"), actual = alone.conditionNodes.map { node -> node.id })
        assertTrue(actual = messages.single().contains("at least one condition"), message = "$messages")
    }

    @Test
    fun `a term's remove button is named after the term it removes`() {
        var written: BuilderOperand? = null
        val calc = BuilderOperand.Calc(
            terms = listOf(
                BuilderTerm(operator = "", operand = number(text = "1")),
                BuilderTerm(operator = "+", operand = number(text = "2")),
                BuilderTerm(operator = "+", operand = number(text = "3")),
            ),
        )

        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                AppTheme {
                    Surface {
                        OperandEditor(
                            operand = calc,
                            fields = fields,
                            write = { value -> written = value },
                            onEdited = {},
                            onDrill = {},
                            onDrillFilter = { _, _ -> },
                        )
                    }
                }
            }
            onNodeWithContentDescription(label = "Remove term 3").performClick()
        }

        assertEquals(expected = calc.copy(terms = calc.terms.take(n = 2)), actual = written)
    }

    /** The row's editor as the outline opens it: the whole row, no steps. */
    private fun render(
        state: BuilderEditorState,
        messages: MutableList<String>,
        width: Int = WIDTH,
        checks: ComposeUiTest.() -> Unit,
    ) {
        runDesktopComposeUiTest(width = width, height = HEIGHT) {
            setContent {
                AppTheme {
                    Surface {
                        BuilderInspector(
                            state = state,
                            anchor = InspectorAnchor.Condition(conditionId = state.conditionNodes.first().id),
                            steps = emptyList(),
                            fields = fields,
                            actions = emptyList(),
                            onSelect = {},
                            onSelectNode = {},
                            onDslChange = {},
                            onMessage = { message -> messages += message },
                        )
                    }
                }
            }
            checks()
        }
    }

    private fun stateOf(conditions: List<BuilderConditionNode>): BuilderEditorState {
        return BuilderEditorState.fromBuilderRule(
            rule = BuilderRule.Supported(
                id = "sort-parcel",
                conditionNodes = conditions,
                actions = listOf(BuilderAction(id = "act-1", name = "label", arguments = listOf("\"heavy\""))),
            ),
        )
    }

    private fun plain(id: String, field: String, operator: String): BuilderConditionNode {
        return BuilderConditionNode.Condition(nodeId = id, field = field, operator = operator, value = "1")
    }

    private fun computed(id: String): BuilderConditionNode {
        return BuilderConditionNode.Comparison(
            nodeId = id,
            left = BuilderOperand.FieldRef(path = listOf(BuilderPathStep(name = "weight"))),
            operator = ">",
            right = BuilderOperand.Calc(
                terms = listOf(
                    BuilderTerm(operator = "", operand = number(text = "2")),
                    BuilderTerm(operator = "*", operand = number(text = "3")),
                ),
            ),
        )
    }

    private fun number(text: String): BuilderOperand {
        return BuilderOperand.Literal(text = text, kind = LiteralKind.NUMBER)
    }

    private companion object {
        const val WIDTH = 900
        const val NARROW_WIDTH = 520
        const val TIGHT_WIDTH = 380
        const val HINT_WIDTH = 160
        const val TOOLTIP_WAIT_MS = 1_000L
        const val HEIGHT = 700
    }
}
