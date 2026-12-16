package ui.builder.keyed

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import ui.builder.code.SHOW_IN_CODE_MISSING
import ui.editor.rules.sections.BACK
import ui.theme.BrandColors
import ui.theme.dimens.DockDimens
import ui.workbench.workspace.WorkspaceLayout
import ui.workbench.workspace.openDock
import ui.workbench.workspace.runOpenedProject
import ui.workbench.workspace.selectRule
import ui.workbench.workspace.showMode
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * C-21 through the real editor on a synthetic project (no shipped sample has a ratio of keyed sums): the
 * `ledger` schema of the corpus and one rule in the generator's layout, so a Builder edit can only change what
 * it edits.
 */
@OptIn(ExperimentalTestApi::class)
class KeyedSumFlowTest {

    private lateinit var root: Path
    private val ruleFile: Path get() = root.resolve("rules").resolve("lean.rule")

    @BeforeTest
    fun writeProject() {
        root = Files.createTempDirectory("keyed-sum-project")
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
    fun `changing the limit writes only that literal to disk`() {
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openLeanRule()
            onNodeWithContentDescription(label = "Comparison, condition 1").performClick()
            waitForIdle()

            val limit = onNode(matcher = hasSetTextAction() and hasText(text = "0.18"))
            limit.performTextReplacement(text = "0.12")
            onNode(matcher = isFocused()).performKeyInput { pressKey(key = Key.Enter) }
            waitForIdle()
            onNodeWithText(text = "Save").performClick()
            waitForIdle()

            assertEquals(
                expected = RULE.replace(oldValue = "< 0.18", newValue = "< 0.12"),
                actual = Files.readString(ruleFile),
            )
        }
    }

    @Test
    fun `a selected source is marked by range, edited alone and shown in Code`() {
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openLeanRule()
            selectSource(number = 2, name = "store")
            onNodeWithText(text = "Source 2 · store").assertExists()
            assertEquals(expected = listOf(STORE), actual = markedInDock())

            onNodeWithContentDescription(label = "Collection").performScrollTo().performClick()
            waitForIdle()
            onNode(matcher = hasText(text = "kiosk") and hasAnyAncestor(matcher = isPopup())).performClick()
            waitForIdle()

            val kiosk = STORE.replace(oldValue = ".store.", newValue = ".kiosk.")
            onNodeWithText(text = "Source 2 · kiosk").assertExists()
            assertEquals(expected = listOf(kiosk), actual = markedInDock())
            assertEquals(expected = RULE.replace(oldValue = STORE, newValue = kiosk), actual = ruleText())

            onNodeWithText(text = "Show in Code →").performScrollTo().performClick()
            waitForIdle()
            onNodeWithContentDescription(label = "Code").assertIsSelected()
            assertEquals(expected = kiosk, actual = selectedCode())

            onNodeWithContentDescription(label = BACK).performClick()
            waitForIdle()
            onNodeWithContentDescription(label = "Visual").assertIsSelected()
            onNodeWithText(text = "Source 2 · kiosk").assertExists()
        }
    }

    @Test
    fun `Esc leaves the source and two identical sources are two places`() {
        Files.writeString(ruleFile, RULE.replace(oldValue = PHONE, newValue = STORE))
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openLeanRule()
            val text = ruleText()
            val second = text.indexOf(string = STORE)
            val third = text.indexOf(string = STORE, startIndex = second + 1)

            selectSource(number = 3, name = "store")
            assertEquals(expected = listOf(third until third + STORE.length), actual = markedRanges())

            onNodeWithText(text = "Source 3 · store").performKeyInput { pressKey(key = Key.Escape) }
            waitForIdle()
            onAllNodesWithText(text = "Source 3 · store").assertCountEquals(expectedSize = 0)
            onNodeWithText(text = "Sources").assertExists()
        }
    }

    @Test
    fun `copy full path and copy expression copy exactly what the file writes`() {
        val copied = mutableListOf<String>()
        runOpenedProject(manifest = root.resolve("manifest.yaml"), copyText = { text -> copied.add(text) }) {
            openLeanRule()
            selectSource(number = 3, name = "phone")
            onNodeWithText(text = "Copy full path").performScrollTo().performClick()
            onNodeWithText(text = "Copy expression").performScrollTo().performClick()
            waitForIdle()
        }
        assertEquals(expected = listOf(PHONE, ROW), actual = copied)
    }

    @Test
    fun `changing a source's filter and its orEmpty rewrite only that source`() {
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openLeanRule()
            selectSource(number = 3, name = "phone")
            onNodeWithContentDescription(label = "Filter").performScrollTo().performClick()
            waitForIdle()
            onNode(matcher = hasText(text = CLOSED) and hasAnyAncestor(matcher = isPopup())).performClick()
            waitForIdle()
            val closedPhone = PHONE.replace(oldValue = "auditedMonths", newValue = "closedMonths")
            assertEquals(expected = RULE.replace(oldValue = PHONE, newValue = closedPhone), actual = ruleText())

            selectSource(number = 2, name = "store")
            onNodeWithText(text = OR_EMPTY_TOGGLE, substring = true).performScrollTo().performClick()
            waitForIdle()
            val guarded = "orEmpty(ledger.sales.store.byMonth)[monthKey in ledger.closedMonths].net"
            val both = RULE.replace(oldValue = PHONE, newValue = closedPhone)
            assertEquals(expected = both.replace(oldValue = STORE, newValue = guarded), actual = ruleText())

            onNodeWithText(text = OR_EMPTY_TOGGLE, substring = true).performScrollTo().performClick()
            waitForIdle()
            assertEquals(expected = both, actual = ruleText())
        }
    }

    @Test
    fun `the shared filter stays visible when one source writes its own`() {
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openLeanRule()
            onNodeWithText(text = "monthKey in ledger.closedMonths · except source 3").assertExists()
            onNodeWithText(text = "Filters differ").assertExists()
            val phone = "Edit source 3 · phone · monthKey in ledger.auditedMonths"
            onNodeWithContentDescription(label = phone).assertExists()
        }
    }

    @Test
    fun `optional sources show it in the shared steps and in the orEmpty box`() {
        val optional = RULE
            .replace(oldValue = "\"monthKey\", ledger", newValue = "\"monthKey\", optional ledger")
            .replace(oldValue = STORE, newValue = "optional $STORE")
            .replace(oldValue = PHONE, newValue = "optional $PHONE")
        Files.writeString(ruleFile, optional)
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openLeanRule()
            onNodeWithText(text = "optional · a missing source counts as empty").assertExists()
            selectSource(number = 2, name = "store")
            val toggle = "Treat a missing collection as empty · optional"
            onNode(matcher = hasText(text = toggle, substring = true) and isToggleable())
                .performScrollTo()
                .assertIsOn()
        }
    }

    @Test
    fun `ignoreCase on a keyed row is shown on its summary`() {
        Files.writeString(ruleFile, RULE.replace(oldValue = "< 0.18", newValue = "< 0.18 ignoreCase"))
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openLeanRule()
            onNodeWithText(text = "ignoreCase").assertExists()
        }
    }

    @Test
    fun `a hand-wrapped row with a comment is marked, shown in Code and copied as written`() {
        Files.writeString(ruleFile, RULE.replace(oldValue = ROW, newValue = WRAPPED_ROW))
        val copied = mutableListOf<String>()
        runOpenedProject(manifest = root.resolve("manifest.yaml"), copyText = { text -> copied.add(text) }) {
            openLeanRule()
            selectSource(number = 2, name = "store")
            assertEquals(expected = listOf(STORE), actual = markedInDock())

            onNodeWithText(text = "Copy expression").performScrollTo().performClick()
            onNodeWithText(text = "Show in Code →").performScrollTo().performClick()
            waitForIdle()
            onNodeWithContentDescription(label = "Code").assertIsSelected()
            assertEquals(expected = STORE, actual = selectedCode())
        }
        assertEquals(expected = listOf(WRAPPED_ROW), actual = copied)
    }

    @Test
    fun `Show in Code refuses with a message when the row is not where the file writes it`() {
        // Parentheses the generator does not write: the row's tokens are nowhere in the file.
        val wrapped = "($ROW)".replace(oldValue = " < 0.18)", newValue = ") < 0.18")
        Files.writeString(ruleFile, RULE.replace(oldValue = ROW, newValue = wrapped))
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openLeanRule()
            selectSource(number = 2, name = "store")
            onNodeWithText(text = "Show in Code →").performScrollTo().performClick()
            waitForIdle()
            onAllNodesWithText(text = SHOW_IN_CODE_MISSING).onFirst().assertExists()
            onNodeWithContentDescription(label = "Visual").assertIsSelected()
        }
    }

    @Test
    fun `at compact height a long expression caps the dock`() {
        runOpenedProject(manifest = root.resolve("manifest.yaml"), height = COMPACT_HEIGHT) {
            openLeanRule()
            openDock()
            val dock = dockNode().boundsInWindow.height / density.density
            val cap = COMPACT_HEIGHT * DockDimens.PREVIEW_MAX_FRACTION_SHORT
            assertTrue(actual = dock <= cap, message = "dock $dock dp, cap $cap dp")
        }
    }

    @Test
    fun `adding, removing and undoing a source goes 2, 3, 2, 3 and clears the last result`() {
        Files.writeString(ruleFile, RULE.replace(oldValue = ROW, newValue = sumRow(sources = "$WEB, $GUARDED")))
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openLeanRule()
            // Store adds only `orEmpty`: the filter is still shared, and no "Filters differ" tag claims otherwise.
            onNodeWithText(text = "Filters differ").assertDoesNotExist()
            onNodeWithText(text = CLOSED).assertExists()
            runEntry()
            result().assertExists()

            onNodeWithText(text = "Add source").performScrollTo().performClick()
            waitForIdle()
            onNodeWithContentDescription(label = "Add ledger.sales.web").assertDoesNotExist()
            onNodeWithContentDescription(label = "Find a field").performTextInput(text = "kio")
            waitForIdle()
            onNodeWithContentDescription(label = "Add ledger.sales.store").assertDoesNotExist()
            onNodeWithContentDescription(label = "Add ledger.sales.kiosk").performClick()
            waitForIdle()
            onNodeWithText(text = "2 → 3 in sum").assertExists()
            onNodeWithText(text = "Add 1 source").performClick()
            waitForIdle()

            val three = RULE.replace(oldValue = ROW, newValue = sumRow(sources = "$WEB, $GUARDED, $KIOSK"))
            assertEquals(expected = three, actual = ruleText())
            onNodeWithText(text = "Source 3 · kiosk").assertExists()
            result().assertDoesNotExist()

            onNodeWithContentDescription(label = "Remove store from sum").performScrollTo().performClick()
            waitForIdle()
            assertEquals(
                expected = RULE.replace(oldValue = ROW, newValue = sumRow(sources = "$WEB, $KIOSK")),
                actual = ruleText(),
            )
            onNodeWithText(text = "Removed store from this sum").assertExists()
            onNodeWithContentDescription(label = "Remove web from sum").assertIsNotEnabled()
            onNodeWithText(text = SourceEdits.TOO_FEW).assertExists()

            onNodeWithText(text = "Undo").performClick()
            waitForIdle()
            assertEquals(expected = three, actual = ruleText())
            onNodeWithText(text = "Source 2 · store").assertExists()
            onAllNodesWithText(text = "Removed store from this sum").assertCountEquals(expectedSize = 0)
        }
    }

    @Test
    fun `a removal before the selected source keeps it selected, now and in the history`() {
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openLeanRule()
            selectSource(number = 3, name = "phone")
            // A recorded jump away from source 3, then back to Visual by its tab, which records nothing.
            onNodeWithText(text = "Show in Code →").performScrollTo().performClick()
            waitForIdle()
            showMode(mode = "Visual")

            onNodeWithContentDescription(label = "Remove web from sum").performScrollTo().performClick()
            waitForIdle()
            onNodeWithText(text = "Source 2 · phone").assertExists()

            onNodeWithContentDescription(label = BACK).performClick()
            waitForIdle()
            onNodeWithText(text = "Source 2 · phone").assertExists()
        }
    }

    @Test
    fun `the dialog starts new sources with the shared filter, and the missing policy is a choice`() {
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openLeanRule()
            onNodeWithText(text = "Add source").performScrollTo().performClick()
            waitForIdle()
            onNodeWithText(text = "Settings for new sources").assertExists()
            onNodeWithText(text = CLOSED).assertExists()
            onNodeWithContentDescription(label = "Find a field").performTextInput(text = "nothing-like-this")
            waitForIdle()
            onNodeWithText(text = "No matching fields. Try another name.").assertExists()
            onNodeWithContentDescription(label = "Find a field").performTextReplacement(text = "partner")
            onNodeWithContentDescription(label = "Add ledger.sales.partner").performClick()
            onNodeWithText(text = "Treat missing collections as empty", substring = true).performClick()
            onNodeWithText(text = "Add 1 source").performClick()
            waitForIdle()

            val partner = "orEmpty(ledger.sales.partner.byMonth)[monthKey in ledger.closedMonths].net"
            val four = RULE.replace(oldValue = "$PHONE))", newValue = "$PHONE, $partner))")
            assertEquals(expected = four, actual = ruleText())
        }
    }

    @Test
    fun `two sources reading the same collection warn of double counting`() {
        Files.writeString(ruleFile, RULE.replace(oldValue = PHONE, newValue = STORE))
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            openLeanRule()
            onNodeWithText(text = "Sources 2 and 3 read the same collection", substring = true).assertExists()
        }
    }

    private fun DesktopComposeUiTest.openLeanRule() {
        showMode(mode = "Visual")
        selectRule(rule = RULE_ID)
    }

    /** [ROW] with [sources] in its sum. */
    private fun sumRow(sources: String): String {
        return "$ADS / sum(sumByKey(\"monthKey\", $sources)) < 0.18"
    }

    private fun DesktopComposeUiTest.runEntry() {
        onNodeWithText(text = "Inspector").performClick()
        waitForIdle()
        onNode(
            matcher = hasSetTextAction() and
                hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.CONTEXT_TAG)),
        ).performTextReplacement(text = "{}")
        onNode(matcher = hasText(text = "Run entry") or hasText(text = "Run file")).performScrollTo().performClick()
        waitForIdle()
    }

    /** The bold line of the context column's result box: "<status> · id". */
    private fun DesktopComposeUiTest.result(): SemanticsNodeInteraction {
        return onNode(
            matcher = hasText(text = " · $RULE_ID", substring = true) and
                hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.CONTEXT_TAG)),
        )
    }

    private fun DesktopComposeUiTest.selectSource(number: Int, name: String) {
        onNodeWithContentDescription(label = "Edit source $number · $name", substring = true)
            .performScrollTo()
            .performClick()
        waitForIdle()
    }

    /** The rule text the editor holds: what Save writes. */
    private fun DesktopComposeUiTest.ruleText(): String {
        return dockNode().config[SemanticsProperties.Text].joinToString(separator = "") { part -> part.text }
    }

    /** The texts of the dock's `mark` spans. */
    private fun DesktopComposeUiTest.markedInDock(): List<String> {
        val text = ruleText()
        return markedRanges().map { range -> text.substring(range = range) }
    }

    private fun DesktopComposeUiTest.markedRanges(): List<IntRange> {
        val text = dockNode().config[SemanticsProperties.Text].single()
        return text.spanStyles
            .filter { span -> span.item.background == BrandColors.MARK_BG }
            .map { span -> span.start until span.end }
    }

    private fun DesktopComposeUiTest.dockNode() = onNode(
        matcher = hasText(text = "rule \"$RULE_ID\"", substring = true) and !hasSetTextAction(),
    ).fetchSemanticsNode()

    private fun DesktopComposeUiTest.selectedCode(): String {
        val editor = onNode(matcher = hasSetTextAction() and hasText(text = "rule \"$RULE_ID\"", substring = true))
            .fetchSemanticsNode()
        val text = editor.config[SemanticsProperties.EditableText].text
        val selection = editor.config[SemanticsProperties.TextSelectionRange]
        return text.substring(startIndex = selection.start, endIndex = selection.end)
    }

    private companion object {
        const val RULE_ID = "lean-months"
        const val STORE = "ledger.sales.store.byMonth[monthKey in ledger.closedMonths].net"
        const val PHONE = "ledger.sales.phone.byMonth[monthKey in ledger.auditedMonths].net"
        const val MANIFEST = """
            name: lean
            entries:
              - id: lean
                schema: schema.yaml
                actions: actions.yaml
                rules:
                  - rules/lean.rule

        """.trimIndent()
        const val CLOSED = "monthKey in ledger.closedMonths"
        const val OR_EMPTY_TOGGLE = "Treat a missing collection as empty · orEmpty"
        const val COMPACT_HEIGHT = 720
        const val ADS = "abs(sum(orEmpty(ledger.costs.ads.byMonth)[monthKey in ledger.closedMonths].net))"
        const val WEB = "ledger.sales.web.byMonth[monthKey in ledger.closedMonths].net"
        const val ROW = "$ADS / sum(sumByKey(\"monthKey\", $WEB, $STORE, $PHONE)) < 0.18"
        const val GUARDED = "orEmpty(ledger.sales.store.byMonth)[monthKey in ledger.closedMonths].net"
        const val KIOSK = "ledger.sales.kiosk.byMonth[monthKey in ledger.closedMonths].net"
        const val WRAPPED_ROW = """
            $ADS
                  / sum(sumByKey("monthKey",
                      $WEB,
                      $STORE, # the shop
                      $PHONE))
                  < 0.18
        """.trimIndent()
        val RULE = """
            |rule "$RULE_ID" {
            |  description "Ad costs stay a small share of the sales."
            |  when
            |    $ROW
            |  then
            |    label "lean"
            |}
            |
        """.trimMargin()
    }
}
