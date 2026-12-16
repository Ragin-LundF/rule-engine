package ui.builder.keyed.join

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import ui.builder.code.SHOW_IN_CODE_MISSING
import ui.workbench.workspace.codeTextOf
import ui.workbench.workspace.runOpenedProject
import ui.workbench.workspace.selectRule
import ui.workbench.workspace.showMode
import ui.workbench.workspace.typeInCode
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The C-21 join view through the real editor on a synthetic project (no shipped sample has a join): the
 * `ledger` schema of the corpus and one rule using one join twice, in the generator's layout, so a Builder edit
 * can only change what it edits.
 */
@OptIn(ExperimentalTestApi::class)
class JoinFlowTest {

    private lateinit var root: Path
    private val ruleFile: Path get() = root.resolve("rules").resolve("months.rule")

    @BeforeTest
    fun writeProject() {
        root = Files.createTempDirectory("join-project")
        Files.createDirectories(root.resolve("rules"))
        listOf("schema.yaml", "actions.yaml").forEach { name ->
            val text = requireNotNull(javaClass.getResource("/corpus/$name")).readText()
            Files.writeString(root.resolve(name), text)
        }
        Files.writeString(root.resolve("manifest.yaml"), MANIFEST)
        Files.writeString(ruleFile, RULE)
    }

    @AfterTest
    fun deleteProject() {
        root.toFile().deleteRecursively()
    }

    @Test
    fun `changing an input's collection changes both copies and nothing else on disk`() {
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openRule()
            selectInput(number = 2, alias = "counter")
            onNodeWithText(text = "Updates counter in all 2 uses of this join.").assertExists()

            onNodeWithContentDescription(label = "Collection of input 2").performScrollTo().performClick()
            waitForIdle()
            onNode(matcher = hasText(text = "kiosk") and hasAnyAncestor(matcher = isPopup())).performClick()
            waitForIdle()
            save()

            assertEquals(expected = RULE.replace(oldValue = ".store.", newValue = ".kiosk."), actual = savedRule())
        }
    }

    @Test
    fun `renaming an input renames every read of it in both copies`() {
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openRule()
            selectInput(number = 2, alias = "counter")

            onNodeWithContentDescription(label = "Name of input 2").performTextReplacement(text = "shop")
            onNode(matcher = isFocused()).performKeyInput { pressKey(key = Key.Enter) }
            waitForIdle()
            onNodeWithText(text = "Input 2 · shop").assertExists()
            save()

            assertEquals(
                expected = RULE.replace(oldValue = "counter", newValue = "shop"),
                actual = savedRule(),
            )
        }
    }

    @Test
    fun `a rename the DSL rejects is refused with the reason in the toast`() {
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openRule()
            selectInput(number = 2, alias = "counter")

            onNodeWithContentDescription(label = "Name of input 2").performTextReplacement(text = "online")
            onNode(matcher = isFocused()).performKeyInput { pressKey(key = Key.Enter) }
            waitForIdle()

            // The toast and the status bar both say it.
            onAllNodesWithText(text = "Another input is already named online.", substring = true)
                .onFirst()
                .assertExists()
            save()
            assertEquals(expected = RULE, actual = savedRule())
        }
    }

    @Test
    fun `an input is added to both copies, and removed again, while two inputs cannot lose one`() {
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openRule()
            onNodeWithContentDescription(label = "Remove input online").assertIsNotEnabled()
            onNodeWithText(text = JoinRewrites.TOO_FEW).assertExists()

            onNodeWithText(text = "Add input").performScrollTo().performClick()
            waitForIdle()
            onNodeWithText(text = "Input 3 · input3").assertExists()
            save()
            val added = JOIN.replace(oldValue = ")", newValue = ", input3: ledger.sales.store.byMonth.net)")
            assertEquals(expected = RULE.replace(oldValue = JOIN, newValue = added), actual = savedRule())

            onNodeWithContentDescription(label = "Remove input input3").performScrollTo().performClick()
            waitForIdle()
            save()
            assertEquals(expected = RULE, actual = savedRule())
        }
    }

    @Test
    fun `the left-only predicate's operator changes the left copy only`() {
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openRule()
            onNodeWithText(text = "Left only").assertExists()

            onNodeWithContentDescription(label = "Operator of online > counter").performScrollTo().performClick()
            waitForIdle()
            onNode(matcher = hasText(text = ">=") and hasAnyAncestor(matcher = isPopup())).performClick()
            waitForIdle()
            save()

            assertEquals(
                expected = RULE.replace(oldValue = "online > counter", newValue = "online >= counter"),
                actual = savedRule(),
            )
        }
    }

    @Test
    fun `an input changed in Code in both copies shows its new path in Visual`() {
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            showMode(mode = "Code")
            typeInCode(rule = RULE_ID, old = ".store.", new = ".kiosk.")
            typeInCode(rule = RULE_ID, old = ".store.", new = ".kiosk.")
            assertEquals(
                expected = RULE.replace(oldValue = ".store.", newValue = ".kiosk.").trimEnd(),
                actual = codeTextOf(rule = RULE_ID).trimEnd(),
            )

            showMode(mode = "Visual")
            onNodeWithContentDescription(label = "Edit input 2 · counter · ledger.sales.kiosk.byMonth.net")
                .assertExists()
            onNodeWithText(text = "used 2 times").assertExists()
        }
    }

    @Test
    fun `a set value's join is edited in the statement's join view, every read of a renamed input with it`() {
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openRule()
            onNodeWithContentDescription(label = "Edit Then outcome 1").performScrollTo().performClick()
            waitForIdle()
            onNodeWithContentDescription(label = "Remove input site").assertIsNotEnabled()
            selectInput(number = 1, alias = "site")

            onNodeWithContentDescription(label = "Name of input 1").performTextReplacement(text = "shop")
            onNode(matcher = isFocused()).performKeyInput { pressKey(key = Key.Enter) }
            waitForIdle()
            save()

            assertEquals(
                expected = RULE.replace(oldValue = "site:", newValue = "shop:")
                    .replace(oldValue = ").site)", newValue = ").shop)"),
                actual = savedRule(),
            )
        }
    }

    @Test
    fun `Show in Code from a set value's join input selects that input`() {
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openRule()
            onNodeWithContentDescription(label = "Edit Then outcome 1").performScrollTo().performClick()
            waitForIdle()
            selectInput(number = 2, alias = "call")

            onNodeWithText(text = "Show in Code →").performScrollTo().performClick()
            waitForIdle()

            onNodeWithContentDescription(label = "Code").assertIsSelected()
            assertEquals(expected = "call: ledger.sales.phone.byMonth.net", actual = selectedCode())
        }
    }

    @Test
    fun `Show in Code from a set value refuses with a message when the file does not write it so`() {
        Files.writeString(ruleFile, RULE.replace(oldValue = "sum($SET_JOIN.site)", newValue = "(sum($SET_JOIN.site))"))
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openRule()
            onNodeWithContentDescription(label = "Edit Then outcome 1").performScrollTo().performClick()
            waitForIdle()
            selectInput(number = 2, alias = "call")

            onNodeWithText(text = "Show in Code →").performScrollTo().performClick()
            waitForIdle()

            onAllNodesWithText(text = SHOW_IN_CODE_MISSING).onFirst().assertExists()
            onNodeWithContentDescription(label = "Visual").assertIsSelected()
        }
    }

    @Test
    fun `a row with a keyed sum and a join opens the join from its view and edits only that text`() {
        Files.writeString(ruleFile, RULE.replace(oldValue = ROW, newValue = MIXED_ROW))
        val copied = mutableListOf<String>()
        runOpenedProject(manifest = root.resolve("manifest.yaml"), copyText = { text -> copied.add(text) }) {
            openRule()
            onNodeWithContentDescription(label = "Edit source 1", substring = true).assertExists()
            selectInput(number = 1, alias = "online")
            onNodeWithText(text = "Copy full path").performScrollTo().performClick()

            onNodeWithContentDescription(label = "Name of input 1").performTextReplacement(text = "shop")
            onNode(matcher = isFocused()).performKeyInput { pressKey(key = Key.Enter) }
            waitForIdle()
            onNodeWithText(text = "Input 1 · shop").assertExists()
            save()

            val renamed = MIXED_ROW.replace(oldValue = "online:", newValue = "shop:")
            assertEquals(expected = RULE.replace(oldValue = ROW, newValue = renamed), actual = savedRule())
        }
        assertEquals(expected = listOf("ledger.sales.web.byMonth.net"), actual = copied)
    }

    private fun DesktopComposeUiTest.selectedCode(): String {
        val editor = onNode(matcher = hasSetTextAction() and hasText(text = "rule \"$RULE_ID\"", substring = true))
            .fetchSemanticsNode()
        val text = editor.config[SemanticsProperties.EditableText].text
        val selection = editor.config[SemanticsProperties.TextSelectionRange]
        return text.substring(startIndex = selection.start, endIndex = selection.end)
    }

    private fun DesktopComposeUiTest.openRule() {
        showMode(mode = "Visual")
        selectRule(rule = RULE_ID)
    }

    private fun DesktopComposeUiTest.selectInput(number: Int, alias: String) {
        onNodeWithContentDescription(label = "Edit input $number · $alias", substring = true)
            .performScrollTo()
            .performClick()
        waitForIdle()
        onNodeWithText(text = "Input $number · $alias").assertExists()
    }

    private fun DesktopComposeUiTest.save() {
        onNodeWithText(text = "Save").performClick()
        waitForIdle()
    }

    private fun savedRule(): String {
        return Files.readString(ruleFile)
    }

    private companion object {
        const val RULE_ID = "web-months"
        const val JOIN =
            """joinByKey("monthKey", online: ledger.sales.web.byMonth.net, counter: ledger.sales.store.byMonth.net)"""
        const val MANIFEST = """
            name: months
            entries:
              - id: months
                schema: schema.yaml
                actions: actions.yaml
                rules:
                  - rules/months.rule

        """.trimIndent()
        const val CLOSED = "monthKey in ledger.closedMonths"
        const val ROW = "count($JOIN[$CLOSED and online > counter]) <= count($JOIN[$CLOSED]) * 0.5"
        const val SET_JOIN =
            """joinByKey("monthKey", site: ledger.sales.web.byMonth.net, call: ledger.sales.phone.byMonth.net)"""
        const val MIXED_ROW = "sum(sumByKey(\"monthKey\", ledger.sales.web.byMonth[$CLOSED].net, " +
            "ledger.sales.store.byMonth[$CLOSED].net)) > count($JOIN[$CLOSED])"
        val RULE = """
            |rule "$RULE_ID" {
            |  when
            |    $ROW
            |  then
            |    set webNet = sum($SET_JOIN.site)
            |    label "web-ahead"
            |}
            |
        """.trimMargin()
    }
}
