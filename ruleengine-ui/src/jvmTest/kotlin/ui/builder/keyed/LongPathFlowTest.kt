package ui.builder.keyed

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.height
import org.jetbrains.skiko.hostOs
import ui.workbench.workspace.runOpenedProject
import ui.workbench.workspace.selectRule
import ui.workbench.workspace.showMode
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * R7 "Keep every character reachable" in the real editor: a keyed sum whose last source carries a filter of
 * forty parts. Its full path wraps inside the Inspector, and every copy gives back exactly what the file writes.
 */
@OptIn(ExperimentalTestApi::class)
class LongPathFlowTest {

    private lateinit var root: Path

    @BeforeTest
    fun writeProject() {
        root = Files.createTempDirectory("long-path-project")
        Files.createDirectories(root.resolve("rules"))
        listOf("schema.yaml", "actions.yaml").forEach { name ->
            val text = requireNotNull(javaClass.getResource("/corpus/$name")).readText()
            Files.writeString(root.resolve(name), text)
        }
        Files.writeString(root.resolve("manifest.yaml"), MANIFEST)
        Files.writeString(root.resolve("rules").resolve("long.rule"), RULE)
    }

    @AfterTest
    fun deleteProject() {
        root.toFile().deleteRecursively()
    }

    @Test
    fun `a wrapped path of 1000 characters stays inside the window and copies exactly`() {
        val copied = mutableListOf<String>()
        runOpenedProject(manifest = root.resolve("manifest.yaml"), copyText = { text -> copied.add(text) }) {
            openLongSource()
            // One accessible text, exactly the path: no break hints in it.
            val path = onNodeWithText(text = LONG_SOURCE).performScrollTo()
            val bounds = path.getBoundsInRoot()
            val window = onRoot().getBoundsInRoot()
            assertTrue(actual = bounds.right <= window.right, message = "the path runs out of the window: $bounds")
            val title = onNodeWithText(text = "Source 3 · phone").getBoundsInRoot()
            assertTrue(actual = bounds.height > title.height * 4, message = "not wrapped: $bounds")

            path.performMouseInput {
                moveTo(position = Offset(x = 1f, y = 1f))
                press()
                moveTo(position = Offset(x = width - 1f, y = height - 1f))
                release()
            }
            path.performKeyInput {
                withKeyDown(key = if (hostOs.isMacOS) Key.MetaLeft else Key.CtrlLeft) { pressKey(key = Key.C) }
            }
            waitForIdle()
            assertEquals(expected = setOf(LONG_SOURCE), actual = copied.toSet())

            copied.clear()
            onNodeWithText(text = "Copy expression").performScrollTo().performClick()
            waitForIdle()
        }
        assertTrue(actual = ROW.length > 1000)
        assertEquals(expected = listOf(ROW), actual = copied)
        assertFalse(actual = copied.single().contains(char = '\u200B'))
    }

    private fun DesktopComposeUiTest.openLongSource() {
        showMode(mode = "Visual")
        selectRule(rule = RULE_ID)
        onNodeWithContentDescription(label = "Edit source 3 · phone", substring = true)
            .performScrollTo()
            .performClick()
        waitForIdle()
    }

    private companion object {
        const val RULE_ID = "long-months"
        const val MANIFEST = """
            name: long
            entries:
              - id: long
                schema: schema.yaml
                actions: actions.yaml
                rules:
                  - rules/long.rule

        """.trimIndent()
        const val WEB = "ledger.sales.web.byMonth[monthKey in ledger.closedMonths].net"
        const val STORE = "ledger.sales.store.byMonth[monthKey in ledger.closedMonths].net"
        val LONG_SOURCE = "ledger.sales.phone.byMonth[" +
            (1..40).joinToString(separator = " and ") { n -> "monthKey != \"m$n\"" } + "].net"
        val ROW = "sum(sumByKey(\"monthKey\", $WEB, $STORE, $LONG_SOURCE)) > 0"
        val RULE = """
            |rule "$RULE_ID" {
            |  when
            |    $ROW
            |  then
            |    label "long"
            |}
            |
        """.trimMargin()
    }
}
