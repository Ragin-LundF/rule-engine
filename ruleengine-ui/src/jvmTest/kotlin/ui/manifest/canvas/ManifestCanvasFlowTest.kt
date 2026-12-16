package ui.manifest.canvas

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import ui.workbench.workspace.runLoanSample
import ui.workbench.workspace.runOpenedProject
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** T9.2: the manifest canvas and inspector on the real editor. */
@OptIn(ExperimentalTestApi::class)
class ManifestCanvasFlowTest {

    private lateinit var root: Path

    @BeforeTest
    fun writeProject() {
        root = Files.createTempDirectory("manifest-project")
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
                      - $PUBLISHER
                      - $READER

            """.trimIndent(),
        )
        Files.writeString(
            root.resolve(PUBLISHER),
            """
                rule "publish" {
                  when
                    gross > 1
                  then
                    set total = gross
                }

            """.trimIndent(),
        )
        Files.writeString(
            root.resolve(READER),
            $$"""
                rule "read" {
                  when
                    $total > 5
                  then
                    mark "a"
                }

            """.trimIndent(),
        )
    }

    @AfterTest
    fun deleteProject() {
        root.toFile().deleteRecursively()
    }

    @Test
    fun `moving the publishing file later makes its reader warn, and moving it back clears it`() {
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openManifest()
            onNodeWithContentDescription(label = "Move $PUBLISHER earlier").assertIsNotEnabled()
            onNodeWithContentDescription(label = "Move $READER later").assertIsNotEnabled()
            assertEquals(expected = false, actual = unresolvedReadShown())

            onNodeWithContentDescription(label = "Move $PUBLISHER later").assertIsEnabled().performClick()
            waitForIdle()
            assertEquals(expected = true, actual = unresolvedReadShown())

            onNodeWithContentDescription(label = "Move $PUBLISHER earlier").assertIsEnabled().performClick()
            waitForIdle()
            assertEquals(expected = false, actual = unresolvedReadShown())
        }
    }

    @Test
    fun `an unsaved sample says in the inspector why a file cannot be picked`() {
        runLoanSample {
            openManifest()
            onNode(matcher = hasText(text = "loan-decisioning") and selectedKeyDefined).performClick()
            waitForIdle()
            assertTrue(
                actual = onAllNodesWithText(text = RELATIVE_PICK_REASON).fetchSemanticsNodes().isNotEmpty(),
                message = "the reason a path cannot be picked was not shown",
            )
        }
    }

    @Test
    fun `the inspector of an unsaved sample is read-only, so its fields cannot be edited`() {
        runLoanSample {
            openManifest()
            onNode(matcher = hasText(text = "loan-decisioning") and selectedKeyDefined).performClick()
            waitForIdle()
            assertTrue(
                actual = onAllNodes(matcher = hasSetTextAction() and hasText(text = "loan-decisioning"))
                    .fetchSemanticsNodes().isEmpty(),
                message = "the name field is still editable",
            )
            assertTrue(
                actual = onAllNodesWithText(text = "save the project first", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty(),
                message = "the reason was not shown",
            )
        }
    }

    @Test
    fun `an unsaved sample lists the rules of each file`() {
        runLoanSample {
            openManifest()
            assertTrue(
                actual = onAllNodesWithText(text = "price-prime").fetchSemanticsNodes().isNotEmpty(),
                message = "the sample's rule rows are missing",
            )
        }
    }

    @Test
    fun `a rule file path opens that file in the rules editor`() {
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openManifest()
            onNodeWithText(text = "$READER →").performClick()
            waitForIdle()
            assertTrue(
                actual = onAllNodesWithText(text = "Loaded b.rule", substring = true)
                    .fetchSemanticsNodes().isNotEmpty(),
                message = "the file was not opened",
            )
        }
    }

    @Test
    fun `a rule id opens that rule`() {
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openManifest()
            onNodeWithText(text = "read").performClick()
            waitForIdle()
            assertTrue(
                actual = onAllNodesWithText(text = "Loaded b.rule", substring = true)
                    .fetchSemanticsNodes().isNotEmpty(),
                message = "the rule's file was not opened",
            )
        }
    }

    @Test
    fun `a rule file that does not parse says so instead of listing rules`() {
        Files.writeString(root.resolve(READER), "rule \"broken\" {")
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openManifest()
            onNodeWithText(text = "does not parse").assertExists()
        }
    }

    private fun DesktopComposeUiTest.openManifest() {
        onNode(matcher = hasText(text = "Manifest") and selectedKeyDefined).performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.unresolvedReadShown(): Boolean {
        return onAllNodesWithText(text = "before any file publishes it", substring = true)
            .fetchSemanticsNodes().isNotEmpty()
    }

    private val selectedKeyDefined = SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)

    private companion object {
        const val PUBLISHER = "rules/a.rule"
        const val READER = "rules/b.rule"
        const val RELATIVE_PICK_REASON =
            "Save the project first — a path in the manifest is relative to the manifest file."
    }
}
