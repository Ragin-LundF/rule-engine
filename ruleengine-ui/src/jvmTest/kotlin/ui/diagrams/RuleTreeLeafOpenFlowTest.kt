package ui.diagrams

import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import ui.builder.outline.INLINE_EDITOR_TAG
import ui.workbench.workspace.runOpenedProject
import ui.workbench.workspace.showMode
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue

/** A click on a leaf of a rule tree opens that very row, also among rows written alike. */
@OptIn(ExperimentalTestApi::class)
class RuleTreeLeafOpenFlowTest {

    private lateinit var root: Path

    @BeforeTest
    fun writeProject() {
        root = Files.createTempDirectory("tree-project")
        Files.createDirectories(root.resolve("rules"))
        listOf("schema.yaml", "actions.yaml").forEach { name ->
            Files.writeString(root.resolve(name), requireNotNull(javaClass.getResource("/corpus/$name")).readText())
        }
        Files.writeString(
            root.resolve("manifest.yaml"),
            """
                name: t
                entries:
                  - id: t
                    schema: schema.yaml
                    actions: actions.yaml
                    rules:
                      - rules/a.rule

            """.trimIndent(),
        )
        Files.writeString(root.resolve("rules/a.rule"), RULES)
    }

    @AfterTest
    fun deleteProject() {
        root.toFile().deleteRecursively()
    }

    @Test
    fun `a leaf inside a group opens its own row`() {
        openDiagram {
            onNodeWithContentDescription(label = "Edit condition itemCount < 1").performScrollTo().performClick()
            waitForIdle()

            val editor = onNodeWithTag(testTag = INLINE_EDITOR_TAG).getBoundsInRoot().top.value
            val tops = onAllNodesWithText(text = "itemCount").fetchSemanticsNodes().map { it.boundsInRoot.top }
            val (first, second) = tops
            assertTrue(actual = editor > second, message = "the editor did not open under the second itemCount row")
            assertTrue(actual = second > first)
        }
    }

    @Test
    fun `of two identical rows the second one opens under the second row`() {
        val (first, second) = editorTopWhenOpening(rowIndex = 0) to editorTopWhenOpening(rowIndex = 1)

        assertTrue(actual = second > first, message = "the editor opened under the same row for both leaves")
    }

    private fun editorTopWhenOpening(rowIndex: Int): Float {
        var top = 0f
        openDiagram {
            val leaves = onAllNodesWithContentDescription(label = "Edit condition gross > 100")
            leaves[rowIndex].performScrollTo().performClick()
            waitForIdle()
            top = onNodeWithTag(testTag = INLINE_EDITOR_TAG).getBoundsInRoot().top.value
        }
        return top
    }

    private fun openDiagram(block: DesktopComposeUiTest.() -> Unit) {
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            showMode(mode = "Diagram")
            block()
        }
    }

    private companion object {
        val RULES = """
            |rule "group-rule" {
            |  when
            |    gross > 1
            |    and (itemCount > 3 or itemCount < 1)
            |  then
            |    mark "a"
            |}
            |
            |rule "twin-rule" {
            |  when
            |    gross > 100
            |    and gross > 100
            |  then
            |    mark "a"
            |}
            |
        """.trimMargin()
    }
}
