package ui.schema.canvas

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ruleengine.core.domain.dto.field.FieldType
import ui.AppTheme
import ui.Bg
import ui.schema.model.EditableField
import ui.schema.model.SchemaEditorState
import ui.schema.model.SchemaFoldModel
import ui.theme.LocalWindowSize
import ui.workbench.workspace.runLoanSample
import kotlin.test.Test
import kotlin.test.assertEquals

/** T-628: the Schema canvas folds a structure's members, keeps the fold, and unfolds for a jump inside. */
@OptIn(ExperimentalTestApi::class)
class SchemaFoldFlowTest {

    @Test
    fun `a folded structure hides its members, keeps its count and unfolds again`() {
        runLoanSample {
            openArea(label = "Schema")
            assertMemberRows(expected = 1, why = "an unfolded collection shows its members")

            onNodeWithContentDescription(label = EXPANDED).performScrollTo().performClick()
            waitForIdle()

            assertMemberRows(expected = 0, why = "a folded collection hides its members")
            onNodeWithText(text = "4 members").assertExists()
            onNodeWithContentDescription(label = COLLAPSED).assertExists()

            onNodeWithContentDescription(label = COLLAPSED).requestFocus()
                .performKeyInput { pressKey(key = Key.Enter) }
            waitForIdle()

            assertMemberRows(expected = 1, why = "Enter on the folded caption unfolds it")
            onNodeWithContentDescription(label = EXPANDED).assertExists()
        }
    }

    @Test
    fun `a fold survives another selection and a trip to another area`() {
        runLoanSample {
            openArea(label = "Schema")
            onNodeWithContentDescription(label = EXPANDED).performScrollTo().performClick()
            waitForIdle()

            onAllNodesWithText(text = "product").onFirst().performScrollTo().performClick()
            waitForIdle()
            assertMemberRows(expected = 0, why = "selecting another field unfolded the collection")

            openArea(label = "Rules")
            openArea(label = "Schema")
            assertMemberRows(expected = 0, why = "leaving the area unfolded the collection")
            onNodeWithContentDescription(label = COLLAPSED).assertExists()
        }
    }

    @Test
    fun `a jump to a member of a folded structure unfolds it`() {
        runLoanSample {
            openArea(label = "Schema")
            onAllNodesWithText(text = "existingLoans").onFirst().performScrollTo().performClick()
            waitForIdle()
            onNodeWithContentDescription(label = EXPANDED).performScrollTo().performClick()
            waitForIdle()
            assertMemberRows(expected = 1, why = "only the Inspector's member chip is left")

            // The Inspector of the collection lists its members; one is a jump into the folded rail.
            onNodeWithText(text = MEMBER).performScrollTo().performClick()
            waitForIdle()

            onNodeWithContentDescription(label = EXPANDED).assertExists()
            assertEquals(
                expected = 0,
                actual = onAllNodesWithContentDescription(label = COLLAPSED).fetchSemanticsNodes().size,
                message = "the jump left the collection folded",
            )
        }
    }

    @Test
    fun `a fold over the selected member stays folded, also after leaving the area`() {
        runLoanSample {
            openArea(label = "Schema")
            onNodeWithText(text = MEMBER).performScrollTo().performClick()
            waitForIdle()
            onNodeWithContentDescription(label = EXPANDED).performScrollTo().performClick()
            waitForIdle()
            onNodeWithContentDescription(label = COLLAPSED).assertExists()

            openArea(label = "Rules")
            openArea(label = "Schema")
            onNodeWithContentDescription(label = "Code").performClick()
            waitForIdle()
            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()

            onNodeWithContentDescription(label = COLLAPSED).assertExists()
        }
    }

    @Test
    fun `selecting a field two folds deep unfolds both`() {
        var fold by mutableStateOf(value = SchemaFoldModel())
        var selected by mutableStateOf<String?>(value = null)
        runDesktopComposeUiTest {
            setContent {
                CompositionLocalProvider(LocalWindowSize provides DpSize(width = 1_536.dp, height = 864.dp)) {
                    AppTheme {
                        Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                            SchemaCanvas(
                                state = SchemaEditorState(fields = listOf(nestedOrders())),
                                onStateChange = {},
                                fold = fold,
                                onFoldChange = { changed -> fold = changed },
                                selectedPath = selected,
                            )
                        }
                    }
                }
            }
            onNodeWithContentDescription(label = "orders.lines, 2 members, expanded").performClick()
            onNodeWithContentDescription(label = "orders, 2 members, expanded").performClick()
            waitForIdle()
            assertEquals(expected = 0, actual = onAllNodesWithText(text = "sku").fetchSemanticsNodes().size)

            selected = "orders.lines.sku"
            waitForIdle()

            onNodeWithText(text = "sku").assertExists()
            onNodeWithContentDescription(label = "orders, 2 members, expanded").assertExists()
            onNodeWithContentDescription(label = "orders.lines, 2 members, expanded").assertExists()
        }
    }

    /** A collection whose member is a collection: `orders.lines.sku` sits under two folds. */
    private fun nestedOrders(): EditableField {
        val lines = EditableField(
            path = "lines",
            type = FieldType.COLLECTION,
            fields = listOf(EditableField(path = "sku"), EditableField(path = "qty", type = FieldType.INTEGER)),
        )
        return EditableField(
            path = "orders",
            type = FieldType.COLLECTION,
            fields = listOf(EditableField(path = "id"), lines),
        )
    }

    private fun DesktopComposeUiTest.openArea(label: String) {
        onNode(matcher = hasText(text = label) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))
            .performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.assertMemberRows(expected: Int, why: String) {
        assertEquals(
            expected = expected,
            actual = onAllNodesWithText(text = MEMBER).fetchSemanticsNodes().size,
            message = why,
        )
    }

    private companion object {
        /** A member of the sample's one collection, `existingLoans`; nothing else is spelled this way. */
        const val MEMBER = "remainingBalance"
        const val EXPANDED = "existingLoans, 4 members, expanded"
        const val COLLAPSED = "existingLoans, 4 members, collapsed"
    }
}
