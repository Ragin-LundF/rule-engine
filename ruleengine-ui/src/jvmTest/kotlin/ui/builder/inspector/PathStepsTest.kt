package ui.builder.inspector

import androidx.compose.material.Surface
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import ruleengine.dsl.parser.Parser
import ui.AppTheme
import ui.builder.RuleAstToBuilderMapper
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.catalog.CatalogFieldInfo
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.selection.SelectionStep
import kotlin.test.Test

/** The selects inside a path step have an accessible name, as their visual label is a separate text. */
@OptIn(ExperimentalTestApi::class)
class PathStepsTest {

    private val fields = BuilderCatalog.of(
        fields = listOf(
            CatalogFieldInfo(
                id = "parcels",
                type = "collection",
                nestedFields = listOf(
                    CatalogFieldInfo(id = "weight", type = "decimal"),
                    CatalogFieldInfo(id = "damaged", type = "boolean"),
                ),
            ),
        ),
    )

    @Test
    fun `member, sort, keep and order selects are named`() = runDesktopComposeUiTest {
        val rule = """
            rule "r" {
              when
                count(take(sortBy(parcels[damaged == true], "weight", desc), 3)) > 0
              then
                flag "hit"
            }
        """.trimIndent()
        val state = BuilderEditorState.fromBuilderRule(
            rule = RuleAstToBuilderMapper.map(rule = Parser(input = rule).parseRules().single()),
        )
        setContent {
            AppTheme {
                Surface {
                    BuilderInspector(
                        state = state,
                        anchor = InspectorAnchor.Condition(conditionId = state.conditionNodes.single().id),
                        steps = listOf(SelectionStep.Left),
                        fields = fields,
                        actions = emptyList(),
                        onSelect = {},
                        onSelectNode = {},
                        onDslChange = {},
                        onMessage = {},
                    )
                }
            }
        }

        val labels = listOf("Segment 1", "Order by", "Sort direction", "Keep first or last", "Order of filter and keep")
        labels.forEach { label -> onNodeWithContentDescription(label = label).assertExists() }
    }
}
