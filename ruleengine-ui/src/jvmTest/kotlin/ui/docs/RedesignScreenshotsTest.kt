package ui.docs

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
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
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ui.AppCloseController
import ui.AppTheme
import ui.Bg
import ui.RuleEditor
import ui.builder.FormulaParser
import ui.builder.code.CodeSupport
import ui.builder.code.LocalCodeSupport
import ui.builder.keyed.AddSourceDialog
import ui.builder.keyed.ExpressionShapes
import ui.builder.model.BuilderOperand
import ui.builder.model.BuilderRule
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.catalog.CatalogFieldInfo
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.outline.OutlineCanvas
import ui.dsl.annotateRule
import ui.editor.rules.RuleEditorState
import ui.editor.rules.sections.DiscardAllFilesEditsDialog
import ui.project.ProjectWorkspace
import ui.project.dialog.ProjectDialogHost
import ui.project.model.ProjectFileKind
import ui.project.model.dialog.ProjectDialog
import ui.project.model.dialog.ProjectSaveConfirmation
import ui.settings.InMemoryPreferencesFactory
import ui.theme.LocalWindowSize
import ui.theme.ThemeController
import ui.workbench.workspace.COMPLEX_RULE_NAME
import ui.workbench.workspace.COMPLEX_SAMPLE_NAME
import ui.workbench.workspace.WorkspaceLayout
import ui.workbench.workspace.loadSample
import ui.workbench.workspace.openComplexCondition
import ui.workbench.workspace.openDock
import ui.workbench.workspace.selectComplexRule
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Renders every redesign scenario at the three window sizes of the design (1280 × 720, 1536 × 864,
 * 1920 × 1080) in the dark and the light palette, to compare by eye with the prototype `index.html` opened
 * at the same window size (design-tokens.md §7). Nothing is asserted: font rendering differs per machine.
 *
 * Skipped unless asked for:
 *
 * ```
 * ./gradlew :ruleengine-ui:jvmTest -PredesignScreenshots=true --tests 'ui.docs.RedesignScreenshotsTest'
 * ```
 *
 * The images land in `ruleengine-ui/build/redesign-screens/<scenario>-<w>x<h>-<dark|light>.png`; the folder
 * is emptied first, so it never shows a scenario that no longer exists. Never in the repository: the README
 * screenshots are [DocScreenshotsTest]'s.
 *
 * A task that redesigns a surface adds a [Scenario] to [scenarios]. Each scenario starts in a fresh app with
 * the complex sample loaded (Rules area, Code mode) and only drives the app to its surface, so scenarios never
 * depend on each other.
 */
@OptIn(ExperimentalTestApi::class)
class RedesignScreenshotsTest {

    private val outputDir = File("build/redesign-screens")

    private val scenarios = listOf(
        Scenario(name = "rules-visual-condition-2-1") { openComplexCondition() },
        // C-24: the dock with its active line and mark, long lines wrapped.
        Scenario(name = "rules-dock-wrapped") {
            openComplexCondition()
            openDock()
            onNodeWithText(text = "Wrap off").performClick()
            waitForIdle()
        },
        // C-16: the inline editor of a whole row, the drawer hidden to show it — a plain field row (field select and
        // typed value), a variable compared with a number, and a computed comparison.
        Scenario(name = "rules-visual-condition-editor-field") {
            openConditionEditor(number = "3", ruleId = PLAIN_FIELD_RULE)
        },
        Scenario(name = "rules-visual-condition-editor-variable") { openConditionEditor(number = "1") },
        Scenario(name = "rules-visual-condition-editor-computed") { openConditionEditor(number = "2.1") },
        // C-12/C-13: a bare predicate row, a NOT row, and one row picked for grouping.
        Scenario(name = "rules-visual-condition-rows") {
            loadSample(name = BARE_PREDICATE_SAMPLE)
            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()
            onNode(
                matcher = hasText(text = BARE_PREDICATE_RULE) and
                    hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.NAVIGATOR_TAG)),
            ).performScrollTo().performClick()
            waitForIdle()
            onNodeWithContentDescription(label = "Select row 2 for grouping").performClick()
            waitForIdle()
        },
        // C-13 nested: row 2.1 selected with its editor, row 1 picked for grouping.
        Scenario(name = "rules-visual-condition-rows-nested") {
            openComplexCondition()
            onNodeWithContentDescription(label = "Select row 1 for grouping").performClick()
            waitForIdle()
        },
        // C-14: the complex rule's group rail, its header selected (bulk joins and ungroup showing).
        Scenario(name = "rules-visual-group-rail") {
            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()
            selectComplexRule()
            onNodeWithText(text = "Group 2", substring = true).performScrollTo()
            onNode(matcher = hasText(text = "of these", substring = true)).performClick()
            waitForIdle()
        },
        // C-14 on the Board: the same rail and header.
        Scenario(name = "rules-board-group-rail") {
            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()
            selectComplexRule()
            onNodeWithText(text = "Board").performClick()
            waitForIdle()
        },
        // C-15: the outcome sections, the first Then statement open in its inline editor.
        Scenario(name = "rules-visual-outcomes") {
            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()
            selectComplexRule()
            onNodeWithContentDescription(label = "Edit Then outcome 1").performScrollTo().performClick()
            waitForIdle()
            onNodeWithText(text = "Remove statement").performScrollTo()
            waitForIdle()
        },
        // C-15: a rule that stops and has no Else / Not exists — the stop row and the two empty sections.
        Scenario(name = "rules-visual-outcomes-empty") {
            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()
            onNode(
                matcher = hasText(text = STOP_RULE) and
                    hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.NAVIGATOR_TAG)),
            ).performScrollTo().performClick()
            waitForIdle()
            onNodeWithContentDescription(label = "Toggle dock").performClick()
            onNodeWithText(text = "+ Not exists").performScrollTo()
            waitForIdle()
        },
        // C-15 on the Board: the lanes of the complex rule, every lane as tall as the tallest.
        Scenario(name = "rules-board") {
            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()
            selectComplexRule()
            onNodeWithText(text = "Board").performClick()
            waitForIdle()
            onNodeWithContentDescription(label = "Toggle dock").performClick()
            onNodeWithText(text = "missing data goes to Else", substring = true).performScrollTo()
            waitForIdle()
        },
        // C-19: the grip's move menu (the keyboard path to the drag) on the first Then outcome.
        Scenario(name = "rules-board-move-menu") {
            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()
            selectComplexRule()
            onNodeWithText(text = "Board").performClick()
            waitForIdle()
            // By keyboard: focus scrolls the board to the grip, which a nested lane scroll keeps performScrollTo from.
            onNodeWithContentDescription(label = "Move decision", substring = true).requestFocus()
                .performKeyInput { pressKey(key = Key.Enter) }
            waitForIdle()
        },
        // C-19: one of the selected rule's variables lit along the ribbon, with the flow note under the hint row.
        Scenario(name = "rules-board-flow") {
            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()
            selectComplexRule()
            onNodeWithText(text = "Board").performClick()
            waitForIdle()
            onAllNodes(matcher = hasText(text = "$", substring = true) and isToggleable()).onFirst().performClick()
            waitForIdle()
        },
        Scenario(name = "rules-visual-inspector") {
            openComplexCondition()
            openInspector()
        },
        Scenario(name = "rules-visual-navigator-folded") {
            openRuleMode(mode = "Visual")
            onNodeWithContentDescription(label = "Collapse rule list").performClick()
            waitForIdle()
        },
        // A query that hides the selected rule, so the notice and its Clear search link show.
        Scenario(name = "rules-visual-navigator-search") {
            openRuleMode(mode = "Visual")
            onNodeWithContentDescription(label = "Find a rule").performTextInput(text = "price")
            waitForIdle()
        },
        Scenario(name = "rules-visual-rename-dialog") {
            openRuleMode(mode = "Visual")
            onNodeWithContentDescription(label = "Edit rule name and description").performClick()
            waitForIdle()
        },
        // C-20 with a result box and the earlier variables of the record's scope.
        Scenario(name = "rules-visual-context-result") {
            openRuleMode(mode = "Visual")
            selectComplexRule()
            openInspector()
            onNode(
                matcher = hasSetTextAction() and
                    hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.CONTEXT_TAG)),
            ).performTextReplacement(text = CONTEXT_RECORD)
            onNodeWithText(text = "Run entry").performClick()
            waitForIdle()
        },
        // C-17: a code-only part (an `and` inside a filter) selected, its code open under the row.
        Scenario(name = "rules-visual-code-only-part") {
            addCodeOnlyPart()
            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()
            selectComplexRule()
            onNodeWithContentDescription(label = CODE_ONLY_LABEL).performScrollTo().performClick()
            waitForIdle()
        },
        // T6.4: a filter with `and` opened from its path step: the drawer with its parts, joins and NOT toggles.
        Scenario(name = "rules-visual-compound-filter") {
            replaceInCode(old = PLAIN_FILTER, new = COMPOUND_FILTER)
            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()
            selectComplexRule()
            onAllNodes(matcher = hasText(text = "existingLoans") and inWorkspace(), useUnmergedTree = true)[0]
                .performScrollTo()
                .performClick()
            waitForIdle()
            onAllNodes(matcher = hasText(text = "[ $COMPOUND_PREDICATE ]") and inWorkspace(), useUnmergedTree = true)[0]
                .performScrollTo()
                .performClick()
            waitForIdle()
        },
        // C-18: no sample rule locks (every rule that parses opens), so the view is drawn on its own.
        Scenario(name = "rules-visual-locked-rule", overlay = { LockedRule() }) {},
        // C-21: a ratio of keyed sums, one source with its own missing policy, source 2 selected with its editor.
        Scenario(name = "rules-visual-keyed-sum") { openKeyedSumSource(expression = KEYED_RATIO) },
        // T6.6: the same source with a filter of hundreds of characters: path, row and trail wrap between tokens.
        Scenario(name = "rules-visual-long-path") { openKeyedSumSource(expression = LONG_PATH_RATIO) },
        // C-21 join variant: one join used twice, its input 2 selected with its editor, the left-only predicate.
        Scenario(name = "rules-visual-join") {
            openKeyedSumSource(expression = JOIN_RATIO, select = "Edit input 2 · refunded")
        },
        // The same join unselected: the input grid and the steps panel with the shared filter and the left-only part.
        Scenario(name = "rules-visual-join-steps") { openKeyedSumSource(expression = JOIN_RATIO, select = null) },
        // C-22 over the app: no bundled sample has a keyed sum with fields left to add, so the dialog is drawn on
        // its own over a synthetic monthly sum, with one candidate that reads like a total.
        Scenario(name = "rules-visual-add-source", overlay = { AddSource() }) {},
        Scenario(name = "rules-code") { openRuleMode(mode = "Code") },
        Scenario(name = "rules-test") { openRuleMode(mode = "Test") },
        // C-25 after a run: outputs, the seven filters with counts, and the first rule's flow open.
        Scenario(name = "rules-test-run") {
            openRuleMode(mode = "Test")
            runTestRecord()
        },
        Scenario(name = "rules-table") { openRuleMode(mode = "Table") },
        Scenario(name = "rules-diagram") { openRuleMode(mode = "Diagram") },
        // C-31: the outcome map, and the field flow with one field isolated.
        Scenario(name = "rules-diagram-outcomes") {
            openRuleMode(mode = "Diagram")
            onNodeWithText(text = "Outcome map").performClick()
            waitForIdle()
        },
        Scenario(name = "rules-diagram-fields-isolated") {
            openRuleMode(mode = "Diagram")
            onNodeWithText(text = "Field flow").performClick()
            onNodeWithContentDescription(label = "Field creditScore, ", substring = true)
                .performScrollTo()
                .performClick()
            waitForIdle()
        },
        Scenario(name = "schema") { openArea(label = "Schema") },
        Scenario(name = "actions") { openArea(label = "Actions") },
        Scenario(name = "manifest") { openArea(label = "Manifest") },
        Scenario(name = "manifest-inspector") {
            openArea(label = "Manifest")
            openInspector()
        },
        Scenario(name = "samples") { openArea(label = "Samples") },
        Scenario(name = "settings") { openArea(label = "Settings") },
        // The real dialog composables over the loaded app; reaching them by driving needs a project on disk.
        Scenario(name = "save-conflict-dialog", overlay = { SaveConflictDialog() }) {},
        Scenario(name = "discard-prompt", overlay = { DiscardPrompt() }) {},
        Scenario(name = "toast") { refuseFieldRemoval() },
    )

    @Test
    fun renderRedesignScreenshots() {
        if (!System.getProperty("redesignScreenshots").toBoolean()) return

        outputDir.deleteRecursively()
        outputDir.mkdirs()
        val wasDark = ThemeController.isDark
        try {
            WINDOW_SIZES.forEach { size ->
                scenarios.forEach { scenario -> render(scenario = scenario, size = size) }
            }
        } finally {
            // The controller is a global: leave it as the rest of the test run expects it.
            ThemeController.isDark = wasDark
        }
    }

    private fun render(scenario: Scenario, size: DpSize) {
        val width = size.width.value.toInt()
        val height = size.height.value.toInt()
        // Every scenario starts like a first launch: an Inspector opened by one must not show in the next.
        InMemoryPreferencesFactory.resetUserRoot()
        runDesktopComposeUiTest(width = width, height = height) {
            // Shown only once the app is driven: a modal dialog would block the driving.
            val overlayShown = mutableStateOf(value = false)
            ThemeController.isDark = true
            setContent {
                CompositionLocalProvider(LocalWindowSize provides size) {
                    AppTheme {
                        Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                            RuleEditor(closeController = AppCloseController())
                        }
                        if (overlayShown.value) scenario.overlay()
                    }
                }
            }
            loadSample(name = COMPLEX_SAMPLE_NAME)
            scenario.open(this)
            overlayShown.value = true

            listOf(true, false).forEach { dark ->
                ThemeController.isDark = dark
                waitForIdle()
                val theme = if (dark) "dark" else "light"
                capture(fileName = "${scenario.name}-${width}x$height-$theme.png")
            }
        }
    }

    private fun DesktopComposeUiTest.openRuleMode(mode: String) {
        onNodeWithContentDescription(label = "Visual").performClick()
        waitForIdle()
        selectComplexRule()
        onNodeWithContentDescription(label = mode).performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.runTestRecord() {
        onNodeWithContentDescription(label = "Input JSON").performTextInput(text = TEST_RECORD)
        waitForIdle()
        onNodeWithText(text = "Run test").performClick()
        waitUntil(timeoutMillis = 15_000L) { onAllNodesWithText(text = "All 17").fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        onAllNodesWithText(text = "Matched").onFirst().performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.openArea(label: String) {
        onNodeWithText(text = label).performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.openInspector() {
        onNodeWithText(text = "Inspector").performClick()
        waitForIdle()
    }

    /** A refused gesture: `product` is read by the sample's rules, so its removal is refused with a toast. */
    private fun DesktopComposeUiTest.refuseFieldRemoval() {
        openArea(label = "Schema")
        onAllNodesWithText(text = "product").onFirst().performClick()
        waitForIdle()
        onAllNodesWithText(text = "×").onFirst().performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.capture(fileName: String) {
        // The window's root: with a dialog open there is a second root, its layer, which the capture includes.
        val image = onAllNodes(matcher = isRoot()).onFirst().captureToImage().toAwtImage()
        ImageIO.write(image, "png", File(outputDir, fileName))
    }

    @Composable
    private fun SaveConflictDialog() {
        val scope = rememberCoroutineScope()
        val workspace = remember {
            ProjectWorkspace(state = RuleEditorState(scope = scope)).also { workspace ->
                workspace.dialog.value = ProjectDialog.DiskConflict(
                    request = ProjectSaveConfirmation.DiskConflict(
                        kind = ProjectFileKind.RULE,
                        relativePath = "rules/main.rule",
                    ),
                )
            }
        }
        ProjectDialogHost(workspace = workspace)
    }

    /** Turns a filter of the complex rule into one with a nested list inside, which the Builder keeps as code. */
    private fun DesktopComposeUiTest.addCodeOnlyPart() {
        replaceInCode(old = PLAIN_FILTER, new = CODE_ONLY_FILTER)
    }

    /** Replaces [old] with [new] in the Code editor holding [old]. */
    /** The sample's keyed sum replaced by [expression] in Code, then the part named [select] selected in Visual. */
    private fun DesktopComposeUiTest.openKeyedSumSource(
        expression: String,
        select: String? = "Edit source 2 · refundsByMonth",
    ) {
        loadSample(name = BARE_PREDICATE_SAMPLE)
        val editor = onNode(matcher = hasSetTextAction() and hasText(text = KEYED_SUM, substring = true))
        val text = editor.fetchSemanticsNode().config[SemanticsProperties.EditableText].text
        editor.performTextReplacement(text = text.replace(oldValue = KEYED_SUM, newValue = expression))
        waitForIdle()
        onNodeWithContentDescription(label = "Visual").performClick()
        waitForIdle()
        onNode(
            matcher = hasText(text = KEYED_SUM_RULE) and
                hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.NAVIGATOR_TAG)),
        ).performScrollTo().performClick()
        waitForIdle()
        select ?: return
        onNodeWithContentDescription(label = select, substring = true)
            .performScrollTo()
            .performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.replaceInCode(old: String, new: String) {
        val editor = onNode(matcher = hasSetTextAction() and hasText(text = old, substring = true))
        val text = editor.fetchSemanticsNode().config[SemanticsProperties.EditableText].text
        editor.performTextReplacement(text = text.replace(oldValue = old, newValue = new))
        waitForIdle()
    }

    private fun inWorkspace(): SemanticsMatcher {
        return hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.WORKSPACE_TAG))
    }

    @Composable
    private fun LockedRule() {
        val state = remember {
            BuilderEditorState.fromBuilderRule(
                rule = BuilderRule.Unsupported(
                    id = "locked-example",
                    reason = "Uses a clause the Builder does not know yet.",
                    reads = emptyList(),
                    writes = emptyList(),
                    ownResolvedReads = emptyList(),
                ),
            )
        }
        val support = CodeSupport(
            highlight = { text -> annotateRule(text = text, schema = null, actions = null) },
            readOperand = FormulaParser::readOperand,
            readConditionValue = FormulaParser::readConditionValue,
            readActionArgument = FormulaParser::readActionArgument,
            ruleBlock = { LOCKED_BLOCK },
            openCode = {},
        )
        Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
            CompositionLocalProvider(LocalCodeSupport provides support) {
                OutlineCanvas(
                    state = state,
                    catalogActions = emptyList(),
                    selectedNodeId = null,
                    selectedStatementId = null,
                    selectedSteps = null,
                    onSelectNode = { _, _ -> },
                    onSelectStatement = { _, _ -> },
                    onDslChange = {},
                    onMessage = {},
                )
            }
        }
    }

    @Composable
    private fun AddSource() {
        val view = remember {
            val sum = FormulaParser.readOperand(text = ADD_SOURCE_SUM).getOrThrow()
            ExpressionShapes.keyedSums(left = sum, right = BuilderOperand.Literal(text = "0")).single()
        }
        val fields = remember {
            val months = listOf(
                CatalogFieldInfo(id = "monthKey", type = "text"),
                CatalogFieldInfo(id = "net", type = "decimal"),
            )
            val channels = listOf("web", "store", "phone", "kiosk", "partner", "totalSales").map { name ->
                CatalogFieldInfo(
                    id = name,
                    type = "object",
                    nestedFields = listOf(CatalogFieldInfo(id = "byMonth", type = "collection", nestedFields = months)),
                )
            }
            val sales = CatalogFieldInfo(id = "sales", type = "object", nestedFields = channels)
            BuilderCatalog(
                fields = listOf(
                    CatalogFieldInfo(
                        id = "ledger",
                        type = "object",
                        nestedFields = listOf(CatalogFieldInfo(id = "closedMonths", type = "string_set"), sales),
                    ),
                ),
            )
        }
        AddSourceDialog(view = view, fields = fields, onAdd = {}, onDismiss = {})
    }

    @Composable
    private fun DiscardPrompt() {
        val scope = rememberCoroutineScope()
        val state = remember {
            RuleEditorState(scope = scope).also { state -> state.pendingRuleFileSwitch.value = "rules/main.rule" }
        }
        DiscardAllFilesEditsDialog(state = state)
    }

    /** Row [number] of [ruleId] in the complex sample opened as a whole row, the drawer folded so the editor shows. */
    private fun DesktopComposeUiTest.openConditionEditor(number: String, ruleId: String = COMPLEX_RULE_NAME) {
        onNodeWithContentDescription(label = "Visual").performClick()
        waitForIdle()
        onNode(
            matcher = hasText(text = ruleId) and
                hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.NAVIGATOR_TAG)),
        ).performScrollTo().performClick()
        waitForIdle()
        onNodeWithContentDescription(label = "Toggle dock").performClick()
        onNodeWithContentDescription(label = "Edit condition $number").performScrollTo().performClick()
        waitForIdle()
    }

    /**
     * One surface to render: [open] drives the app from the loaded sample to it; [overlay] is drawn above the
     * app, for surfaces such as dialogs that the app only shows in states a test cannot drive to.
     */
    private class Scenario(
        val name: String,
        val overlay: @Composable () -> Unit = {},
        val open: DesktopComposeUiTest.() -> Unit,
    )

    private companion object {
        /** A clean Loan Decisioning application: two rules match, one is partial, the rest do not. */
        const val TEST_RECORD =
            """{"product":"personal","requestedAmount":10000,"requestedTermMonths":36,""" +
                """"requestedMonthlyPayment":300,"monthlyNetIncome":4000,"employmentType":"employed",""" +
                """"employmentMonths":24,"creditScore":720,"dependents":1,"flags":[],""" +
                """"applicationDate":"2026-01-01","propertyValue":0,"existingLoans":[]}"""

        val WINDOW_SIZES = listOf(
            DpSize(width = 1_280.dp, height = 720.dp),
            DpSize(width = 1_536.dp, height = 864.dp),
            DpSize(width = 1_920.dp, height = 1_080.dp),
        )

        /** A rule of the complex sample whose third row is a plain field condition (`employmentType equals …`). */
        const val PLAIN_FIELD_RULE = "price-prime"

        /** A sample rule that ends in `stop` and has neither `else` nor `not_exists`. */
        const val STOP_RULE = "arrears-on-existing-commitment"

        /** A filter of the complex rule; the same with a nested list inside (a code-only part), and with `and`. */
        const val PLAIN_FILTER = "existingLoans[inArrears == false]"
        const val CODE_ONLY_FILTER = """existingLoans[lender in [["a"], "b"]]"""
        const val CODE_ONLY_LABEL = "code only: Uses a nested list inside a filter, which the Builder cannot edit yet."
        const val COMPOUND_PREDICATE = "inArrears == false and (remainingBalance > 0 or not lender == \"quickcash\")"
        const val COMPOUND_FILTER = "existingLoans[$COMPOUND_PREDICATE]"

        val LOCKED_BLOCK = """
            rule "locked-example" {
              when
                total > 100 # a comment stays
              then
                flag "large"
            }
        """.trimIndent()

        /** The sample with bare predicates (`every(…)`, `not any(…)`) in one rule. */
        const val BARE_PREDICATE_SAMPLE = "Subscription Billing (per account)"
        const val BARE_PREDICATE_RULE = "line-item-sanity"

        /** The sample's keyed sum, and a ratio over it in which one source reads its collection `orEmpty`. */
        const val KEYED_SUM_RULE = "negative-month"
        const val ADD_SOURCE_SUM = "sumByKey(\"monthKey\", " +
            "ledger.sales.web.byMonth[monthKey in ledger.closedMonths].net, " +
            "orEmpty(ledger.sales.store.byMonth)[monthKey in ledger.closedMonths].net, " +
            "ledger.sales.phone.byMonth[monthKey in ledger.closedMonths].net)"
        const val KEYED_SUM = "min(sumByKey(\"month\", salesByMonth.amount, refundsByMonth.amount)) < 0"
        const val KEYED_RATIO = "abs(sum(payments.amount)) / sum(sumByKey(\"month\", salesByMonth.amount, " +
            "orEmpty(refundsByMonth).amount)) < 0.18"

        /** The share of months in which refunds outran sales, over one join used twice. */
        const val JOIN = "joinByKey(\"month\", sold: salesByMonth.amount, refunded: refundsByMonth.amount)"
        const val JOIN_RATIO =
            """count($JOIN[month != "m1" and refunded > sold]) <= count($JOIN[month != "m1"]) * 0.5"""

        /** [KEYED_RATIO] with a refunds filter that leaves out two years of months one by one. */
        val LONG_PATH_RATIO = "abs(sum(payments.amount)) / sum(sumByKey(\"month\", salesByMonth.amount, " +
            "orEmpty(refundsByMonth)[" +
            (1..24).joinToString(separator = " and ") { n -> "month != \"m$n\"" } +
            "].amount)) < 0.18"

        /** A stretched applicant with two payday loans: the complex rule refers it. */
        val CONTEXT_RECORD = """
            {
              "monthlyNetIncome": 2000,
              "requestedMonthlyPayment": 500,
              "existingLoans": [
                { "lender": "payday-direct", "monthlyPayment": 200, "remainingBalance": 900, "inArrears": false },
                { "lender": "quickcash", "monthlyPayment": 200, "remainingBalance": 800, "inArrears": false }
              ]
            }
        """.trimIndent()
    }
}
