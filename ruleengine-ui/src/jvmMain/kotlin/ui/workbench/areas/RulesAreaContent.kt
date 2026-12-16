package ui.workbench.areas

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import ruleengine.core.domain.dto.RuleBranch
import ui.AccentRed
import ui.TextSecondary
import ui.builder.BuilderRulesController
import ui.builder.BuilderToRuleDsl
import ui.builder.code.LocalCodeSupport
import ui.builder.code.RowTokenRanges
import ui.builder.code.rememberCodeSupport
import ui.builder.keyed.ExpressionShapes
import ui.builder.model.BuilderRule
import ui.builder.model.catalog.CatalogActionInfo
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.selection.SelectionStep
import ui.builder.selection.SelectionResolver
import ui.copyToClipboard
import ui.diagrams.TraceDiagram
import ui.dock.CanvasDockScaffold
import ui.dock.DockController
import ui.dock.DockHighlight
import ui.dock.DockHighlightKind
import ui.dock.EditorDock
import ui.dock.countBadge
import ui.dock.fileDockTab
import ui.dock.model.DockSurface
import ui.dock.model.DockTab
import ui.dsl.annotateRule
import ui.editor.rules.RuleEditorState
import ui.findRuleBlockRange
import ui.tester.RuleTestController
import ui.tester.TestCenterPanel
import ui.tester.model.TestInputState
import ui.theme.LocalWindowSize
import ui.theme.dimens.PanelDimens
import ui.theme.dimens.ResponsiveDimens
import ui.workbench.CenterEditorPanel
import ui.workbench.RuleWorkspaceSlots
import ui.workbench.history.WorkbenchNavigator
import ui.workbench.model.InspectorItem
import ui.workbench.model.catalog.CatalogRule
import ui.workbench.model.catalog.RuleTreeFile
import ui.workbench.model.history.AreaView
import ui.workbench.model.mode.RuleMode
import ui.workbench.rules.declaredFor
import ui.workbench.rules.declaredOutcomes
import ui.workbench.workspace.ContextBar
import ui.workbench.workspace.WorkspaceCrumbs

/**
 * The Rules area: the centre editor in whichever mode is active, and the Test panel it hosts.
 *
 * [builderEditorState] is passed in rather than read from [builderRules] here on purpose — the
 * screen reads it during *its* composition, un-`remember`ed, and moving that read down would change
 * which composable recomposes when the map changes. Same reason for [allRuleIds].
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun RulesAreaContent(
    state: RuleEditorState,
    scope: CoroutineScope,
    ruleMode: RuleMode,
    onRuleModeChange: (RuleMode) -> Unit,
    builderRules: BuilderRulesController,
    builderEditorState: BuilderEditorState,
    allBuilderRules: List<BuilderRule>,
    catalogRules: List<CatalogRule>,
    catalogActions: List<CatalogActionInfo>,
    ruleTreeFiles: List<RuleTreeFile>,
    onBuilderMessage: (String) -> Unit,
    selectedNodeId: String?,
    selectedStatementId: String?,
    selectedSteps: List<SelectionStep>?,
    onSelectNode: (String, List<SelectionStep>) -> Unit,
    onSelectStatement: (RuleBranch, String) -> Unit,
    testInputState: TestInputState,
    onTestInputStateChange: (TestInputState) -> Unit,
    testController: RuleTestController,
    hasErrors: Boolean,
    dock: DockController,
    /** The one selection, as the workbench holds it; the context bar's trail and `Esc` walk it. */
    selectedItem: InspectorItem?,
    onSelectItem: (InspectorItem) -> Unit,
    /** The editor for [selectedItem], opened under its row. */
    inlineEditor: @Composable () -> Unit,
    /** Every jump to another rule or file goes through it, so Back can return. */
    navigator: WorkbenchNavigator,
    modifier: Modifier = Modifier,
) {
    val workspace = rulesWorkspace(
        state = state,
        builderEditorState = builderEditorState,
        ruleTreeFiles = ruleTreeFiles,
        selectedNodeId = selectedNodeId,
        selectedItem = selectedItem,
        onSelectItem = onSelectItem,
        ruleMode = ruleMode,
        onRuleModeChange = onRuleModeChange,
        dock = dock,
        inlineEditor = inlineEditor,
        canvasScroll = navigator.canvasScroll,
    )

    val codeSupport = rememberCodeSupport(
        state = state,
        onOpenCode = { onRuleModeChange(RuleMode.CODE) },
        onShowCode = { navigator.navigate(to = navigator.current().copy(view = AreaView.Rules(mode = RuleMode.CODE))) },
        onRemapSteps = navigator::remapSteps,
    )
    Box(modifier = modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalCodeSupport provides codeSupport) {
            RulesCenter(
                state = state,
                scope = scope,
                ruleMode = ruleMode,
                onRuleModeChange = onRuleModeChange,
                builderRules = builderRules,
                builderEditorState = builderEditorState,
                allBuilderRules = allBuilderRules,
                catalogRules = catalogRules,
                catalogActions = catalogActions,
                ruleTreeFiles = ruleTreeFiles,
                onBuilderMessage = onBuilderMessage,
                selectedNodeId = selectedNodeId,
                selectedStatementId = selectedStatementId,
                selectedSteps = selectedSteps,
                // The board is an overview: choosing something on it opens it where it is edited, under its
                // row in the outline. That is the one editing surface, so there is nothing to edit it with
                // on the board itself.
                onSelectNode = { nodeId, steps ->
                    onSelectNode(nodeId, steps)
                    if (ruleMode == RuleMode.BOARD) onRuleModeChange(RuleMode.BUILDER)
                },
                onSelectStatement = { branch, statementId ->
                    onSelectStatement(branch, statementId)
                    if (ruleMode == RuleMode.BOARD) onRuleModeChange(RuleMode.BUILDER)
                },
                testInputState = testInputState,
                onTestInputStateChange = onTestInputStateChange,
                testController = testController,
                hasErrors = hasErrors,
                workspace = workspace,
                navigator = navigator,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** The pieces the Rules area's Visual tab is built from; see [RuleWorkspaceSlots]. */
@Suppress("LongParameterList")
private fun rulesWorkspace(
    state: RuleEditorState,
    builderEditorState: BuilderEditorState,
    ruleTreeFiles: List<RuleTreeFile>,
    selectedNodeId: String?,
    selectedItem: InspectorItem?,
    onSelectItem: (InspectorItem) -> Unit,
    ruleMode: RuleMode,
    onRuleModeChange: (RuleMode) -> Unit,
    dock: DockController,
    inlineEditor: @Composable () -> Unit,
    canvasScroll: ScrollState,
): RuleWorkspaceSlots {
    // The Visual tab is built from these: the bar above the canvas, the editor under the row, and the
    // drawer under the canvas. The drawer belongs to the two visual canvases only — Code mode *is* the
    // text, so previewing it there would be the same panel twice, and the diagram, test and table modes
    // have no file of their own.
    return RuleWorkspaceSlots(
        contextBar = {
            RulesContextBar(
                state = state,
                builderEditorState = builderEditorState,
                ruleTreeFiles = ruleTreeFiles,
                selectedItem = selectedItem,
                onSelectItem = onSelectItem,
                ruleMode = ruleMode,
                onRuleModeChange = onRuleModeChange,
            )
        },
        inlineEditor = inlineEditor,
        canvasFrame = { canvas ->
            RulesDockFrame(
                fileName = trailFileName(
                    showAllRules = true,
                    ruleTreeFiles = ruleTreeFiles,
                    ruleId = builderEditorState.ruleId,
                    selectedFile = state.selectedManifestRuleFile.value,
                ),
                state = state,
                builderEditorState = builderEditorState,
                selectedNodeId = selectedNodeId,
                selectedSteps = (selectedItem as? InspectorItem.Condition)?.steps.orEmpty(),
                dock = dock,
                canvas = canvas,
            )
        },
        onEscape = {
            WorkspaceCrumbs.upOneLevel(state = builderEditorState, item = selectedItem)?.let(onSelectItem)
        },
        canvasScroll = canvasScroll,
    )
}

/** The trail, wired to the one selection. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun RulesContextBar(
    state: RuleEditorState,
    builderEditorState: BuilderEditorState,
    ruleTreeFiles: List<RuleTreeFile>,
    selectedItem: InspectorItem?,
    onSelectItem: (InspectorItem) -> Unit,
    ruleMode: RuleMode,
    onRuleModeChange: (RuleMode) -> Unit,
) {
    val ruleId = builderEditorState.ruleId
    val ordinal = ruleTreeFiles.flatMap { file -> file.rules }
        .indexOfFirst { rule -> rule.id == ruleId }
        .takeIf { index -> index >= 0 }
        ?.plus(other = 1)
    ContextBar(
        crumbs = WorkspaceCrumbs.of(
            fileName = trailFileName(
                showAllRules = state.showAllRules.value,
                ruleTreeFiles = ruleTreeFiles,
                ruleId = ruleId,
                selectedFile = state.selectedManifestRuleFile.value,
            ),
            ruleOrdinal = ordinal,
            state = builderEditorState,
            item = selectedItem,
        ),
        canGoUp = WorkspaceCrumbs.upOneLevel(state = builderEditorState, item = selectedItem) != null,
        ruleMode = ruleMode,
        onCrumb = onSelectItem,
        onRuleModeChange = onRuleModeChange,
    )
}

/**
 * The file the trail names first: only with "All files", because otherwise the binding chip already names
 * it (C-10 starts at the rule), and with "All files" nothing else says which file the open rule is in (R3).
 */
internal fun trailFileName(
    showAllRules: Boolean,
    ruleTreeFiles: List<RuleTreeFile>,
    ruleId: String,
    selectedFile: String?,
): String? {
    if (!showAllRules) return null
    val path = ruleTreeFiles.firstOrNull { file -> file.rules.any { rule -> rule.id == ruleId } }?.relativePath
        ?: selectedFile
    return path?.substringAfterLast(delimiter = '/')
}

/** The canvas with the drawer under it — rule text and checks — inside the workspace column. */
@Suppress("FunctionNaming")
@Composable
private fun RulesDockFrame(
    fileName: String?,
    state: RuleEditorState,
    builderEditorState: BuilderEditorState,
    selectedNodeId: String?,
    selectedSteps: List<SelectionStep>,
    dock: DockController,
    canvas: @Composable () -> Unit,
) {
    val windowIsShort = ResponsiveDimens.isShort(window = LocalWindowSize.current)
    val expanded = dock.isExpanded(surface = DockSurface.RULES, windowIsShort = windowIsShort)
    CanvasDockScaffold(
        expanded = expanded,
        dockHeight = dock.heightDp.dp,
        onDockResize = if (expanded) {
            { delta: Dp, available: Dp ->
                dock.setHeight(value = dock.heightDp + delta.value, ceiling = available.value)
            }
        } else {
            null
        },
        onDockResetHeight = { dock.resetHeight() },
        longExpression = ExpressionShapes.hasKeyedSum(nodes = builderEditorState.conditionNodes),
        dock = {
            RulesDock(
                fileName = fileName,
                state = state,
                builderEditorState = builderEditorState,
                selectedNodeId = selectedNodeId,
                selectedSteps = selectedSteps,
                dock = dock,
                expanded = expanded,
            )
        },
        canvas = canvas,
    )
}

/** The Rules dock, wired to the one controller. */
@Suppress("FunctionNaming")
@Composable
private fun RulesDock(
    fileName: String?,
    state: RuleEditorState,
    builderEditorState: BuilderEditorState,
    selectedNodeId: String?,
    selectedSteps: List<SelectionStep>,
    dock: DockController,
    expanded: Boolean,
) {
    EditorDock(
        tabs = ruleDockTabs(
            state = state,
            builderEditorState = builderEditorState,
            selectedNodeId = selectedNodeId,
            selectedSteps = selectedSteps,
        ),
        selectedTabId = dock.selectedTab(surface = DockSurface.RULES),
        onSelectTab = { tabId -> dock.selectTab(surface = DockSurface.RULES, tabId = tabId) },
        expanded = expanded,
        onToggleExpanded = { dock.setExpanded(surface = DockSurface.RULES, value = !expanded) },
        fileName = fileName,
        onCopy = { copyToClipboard(text = state.ruleValue.value.text) },
    )
}

/**
 * The Rules dock: the whole rule file, and what is wrong with it.
 *
 * The *file*, not the generated rule. The generated text was what the old dock showed, and it answered
 * "what will this rule become" while leaving "and where does it sit" unanswered — so the rule the
 * author was editing appeared to be the only thing in the file. Here the file is the text and the open
 * rule is a highlight inside it, which answers both.
 */
@Suppress("FunctionNaming")
@Composable
private fun ruleDockTabs(
    state: RuleEditorState,
    builderEditorState: BuilderEditorState,
    selectedNodeId: String?,
    selectedSteps: List<SelectionStep>,
): List<DockTab> {
    val fullText = state.ruleValue.value.text
    val ruleId = builderEditorState.ruleId

    // The open rule as context, and the selected row as focus inside it. `RowTokenRanges` matches lexer tokens
    // within the block only: an identical row in a neighbouring rule cannot light up alongside it, and a row
    // the author wrapped over several lines or commented in between is still found.
    val block = if (ruleId.isBlank()) null else findRuleBlockRange(fullText = fullText, ruleId = ruleId)
    val node = selectedNodeId?.let { id ->
        SelectionResolver.findNode(nodes = builderEditorState.conditionNodes, id = id)
    }
    val rowText = node?.let { row -> BuilderToRuleDsl.renderRow(node = row) }
    // The drilled-in part by its token range in the row: of two identical sources only the selected one is marked.
    val partInRow = (node as? MutableConditionNode.ComparisonLeaf)?.let { row ->
        BuilderToRuleDsl.rangeInRow(comparison = row.inner, steps = selectedSteps)
    }
    val highlights = buildList {
        block?.let { range -> add(element = DockHighlight(range = range, kind = DockHighlightKind.CONTEXT)) }
        if (block != null && rowText != null) {
            RowTokenRanges.rowRanges(fullText = fullText, block = block, rowText = rowText).forEach { range ->
                add(element = DockHighlight(range = range, kind = DockHighlightKind.FOCUS))
            }
            partInRow?.let { part ->
                RowTokenRanges.partRanges(fullText = fullText, block = block, rowText = rowText, rangeInRow = part)
                    .forEach { range ->
                        add(element = DockHighlight(range = range, kind = DockHighlightKind.OCCURRENCE))
                    }
            }
        }
    }

    // The open file's problems, not this rule's: a diagnostic carries a file and a line but no rule id,
    // and the Builder does not know where in the file its rule starts. Showing the file's is honest and
    // still useful; claiming per-rule precision would not be.
    val problems = state.diagnosticsList.value.map { diagnostic ->
        val where = diagnostic.line?.let { line -> "line $line: " }.orEmpty()
        where + diagnostic.message
    }

    val schema = state.ruleSchema
    val actions = state.parsedActionSchema.value
    val diagnostics = state.diagnosticsList.value

    return listOf(
        fileDockTab(
            title = "Preview",
            text = fullText,
            annotate = { text ->
                annotateRule(text = text, schema = schema, actions = actions, diagnostics = diagnostics)
            },
            highlights = highlights,
        ),
        DockTab(
            id = CHECKS_TAB_ID,
            title = "Checks",
            badge = countBadge(count = problems.size),
        ) {
            DockProblemList(problems = problems)
        },
    )
}

@Suppress("FunctionNaming")
@Composable
private fun DockProblemList(problems: List<String>) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(state = rememberScrollState())
            .padding(horizontal = PanelDimens.SPACE_12, vertical = PanelDimens.SPACE_8),
        verticalArrangement = Arrangement.spacedBy(space = PanelDimens.SPACE_6),
    ) {
        if (problems.isEmpty()) {
            Text(text = "No problems in this file.", style = MaterialTheme.typography.caption, color = TextSecondary)
        }
        problems.forEach { problem ->
            Text(text = problem, style = MaterialTheme.typography.caption, color = AccentRed)
        }
    }
}

/** The centre panel; the workspace slots reach the Visual tab through it. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun RulesCenter(
    state: RuleEditorState,
    scope: CoroutineScope,
    ruleMode: RuleMode,
    onRuleModeChange: (RuleMode) -> Unit,
    builderRules: BuilderRulesController,
    builderEditorState: BuilderEditorState,
    allBuilderRules: List<BuilderRule>,
    catalogRules: List<CatalogRule>,
    catalogActions: List<CatalogActionInfo>,
    ruleTreeFiles: List<RuleTreeFile>,
    onBuilderMessage: (String) -> Unit,
    selectedNodeId: String?,
    selectedStatementId: String?,
    selectedSteps: List<SelectionStep>?,
    onSelectNode: (String, List<SelectionStep>) -> Unit,
    onSelectStatement: (RuleBranch, String) -> Unit,
    testInputState: TestInputState,
    onTestInputStateChange: (TestInputState) -> Unit,
    testController: RuleTestController,
    hasErrors: Boolean,
    workspace: RuleWorkspaceSlots,
    navigator: WorkbenchNavigator,
    modifier: Modifier = Modifier,
) {
    CenterEditorPanel(
        state = state,
        scope = scope,
        ruleMode = ruleMode,
        onRuleModeChange = onRuleModeChange,
        builderEditorState = builderEditorState,
        allBuilderRules = allBuilderRules,
        catalogRules = catalogRules,
        onRuleSelected = navigator::openRuleInBuilder,
        onRenameRule = { oldId, newId, description ->
            builderRules.rename(oldId = oldId, newId = newId, description = description)
        },
        onAddRule = { builderRules.add() },
        catalogActions = catalogActions,
        onBuilderDslChange = { newDsl ->
            builderRules.applyDsl(ruleId = builderEditorState.ruleId, newDsl = newDsl)?.let(onBuilderMessage)
        },
        onBuilderMessage = onBuilderMessage,
        selectedNodeId = selectedNodeId,
        selectedStatementId = selectedStatementId,
        selectedSteps = selectedSteps,
        onSelectNode = onSelectNode,
        onSelectStatement = onSelectStatement,
        ruleTreeFiles = ruleTreeFiles,
        onTreeRuleSelected = navigator::openRule,
        onShowArea = navigator::showArea,
        onOpenRuleFile = navigator::openRuleFile,
        onOpenCondition = navigator::openCondition,
        onOpenRule = navigator::openRuleInBuilder,
        testContent = {
            RulesTestContent(
                state = state,
                testInputState = testInputState,
                onTestInputStateChange = onTestInputStateChange,
                testController = testController,
                catalogRules = catalogRules,
                hasErrors = hasErrors,
                openRuleId = builderEditorState.ruleId,
                onOpenRule = navigator::openRuleInBuilder,
            )
        },
        workspace = workspace,
        modifier = modifier,
    )
}

/**
 * The Test tab inside the Rules area.
 *
 * [runReason] and [TestCenterPanel.runEnabled] are derived from the same three facts in the same
 * order, so the button's disabled state and its tooltip can never disagree.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun RulesTestContent(
    state: RuleEditorState,
    testInputState: TestInputState,
    onTestInputStateChange: (TestInputState) -> Unit,
    testController: RuleTestController,
    catalogRules: List<CatalogRule>,
    hasErrors: Boolean,
    openRuleId: String,
    onOpenRule: (String) -> Unit,
) {
    TestCenterPanel(
        state = testInputState,
        onStateChange = onTestInputStateChange,
        openRuleId = openRuleId,
        onOpenRule = onOpenRule,
        onRunTest = {
            // The buffer the Builder and the code editor edit, so a run always tests what is on
            // screen rather than a copy taken when the files were loaded.
            testController.run(ruleText = state.ruleValue.value.text)
        },
        onLoadJson = { testController.loadInputJson() },
        ruleIds = catalogRules.map { it.id },
        ruleSelectionEnabled = !state.showAllRules.value,
        runEnabled = state.parsedSchema.value != null &&
                state.ruleValue.value.text.isNotBlank() &&
                !hasErrors,
        runReason = when {
            state.parsedSchema.value == null -> "Load a field schema first"
            !state.showAllRules.value && state.ruleValue.value.text.isBlank() -> "Enter at least one rule"
            hasErrors -> "Fix rule validation errors before running"
            else -> null
        },
        traceContent = { results ->
            val ruleText = state.ruleValue.value.text
            TraceDiagram(
                results = results,
                declared = remember(ruleText, results) {
                    declaredFor(results = results, declared = declaredOutcomes(ruleText = ruleText))
                },
                onOpenRule = onOpenRule,
            )
        },
    )
}

/** The Checks tab's id. */
private const val CHECKS_TAB_ID = "checks"
