package ui.workbench

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material.Divider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.text.input.TextFieldValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import ruleengine.core.domain.dto.RuleBranch
import ui.BgElevated
import ui.BorderColor
import ui.builder.board.BoardCanvas
import ui.builder.model.BuilderRule
import ui.builder.model.catalog.CatalogActionInfo
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.selection.SelectionStep
import ui.builder.outline.OutlineCanvas
import ui.components.ModeTabs
import ui.components.header.AreaHeader
import ui.components.header.CompactName
import ui.components.header.model.ActionEmphasis
import ui.components.header.model.BarDensity
import ui.components.header.model.BindingMenuItem
import ui.components.header.model.BindingSpec
import ui.components.header.model.HeaderAction
import ui.components.icons.WorkbenchIcons
import ui.copyToClipboard
import ui.editor.rules.RuleEditorState
import ui.editor.rules.RuleValidationRunner
import ui.editor.rules.inheritedVariablesForOpenBuffer
import ui.editor.rules.model.RuleValidationOutcome
import ui.editor.rules.model.StatusKind
import ui.editor.rules.model.ViewMode
import ui.editor.rules.sections.MainEditorContentSection
import ui.editor.rules.validateOpenEntry
import ui.pickRuleFile
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.workbench.export.RuleOverviewExport
import ui.workbench.export.exportRuleOverview
import ui.workbench.model.catalog.CatalogRule
import ui.workbench.model.catalog.RuleTreeFile
import ui.workbench.model.history.RowAnchor
import ui.workbench.model.mode.AppArea
import ui.workbench.model.mode.RuleMode
import ui.workbench.model.mode.displayName
import ui.workbench.model.mode.icon
import ui.workbench.rules.RuleTablePanel
import ui.workbench.rules.tableFiles
import ui.workbench.rules.toViewMode
import ui.workbench.workspace.RuleNavigator
import ui.workbench.workspace.RuleWorkspaceColumn
import ui.workbench.workspace.canvasPadding

/**
 * Which rule file the Rules area is bound to, as the binding chip every area now has.
 *
 * This was an unlabelled `☰` button in the action row — the same job as the Schema and Actions areas'
 * full-width linked-file bar, in a control that named neither the file nor itself. The menu it opens is
 * the one it always opened, including "All files" under the same condition: it is only meaningful where
 * the view can show more than one file at once, and only when the entry has more than one.
 */
private fun ruleFileBinding(
    ruleFiles: List<String>,
    selectedFile: String?,
    showAllRules: Boolean,
    offersAllFiles: Boolean,
): BindingSpec? {
    if (ruleFiles.isEmpty()) return null

    val items = buildList {
        if (offersAllFiles) {
            add(
                element = BindingMenuItem(
                    id = ALL_RULE_FILES,
                    label = "All files",
                    selected = showAllRules,
                    sectionTitle = "Rule files",
                ),
            )
        }
        ruleFiles.forEachIndexed { index, relativePath ->
            add(
                element = BindingMenuItem(
                    id = relativePath,
                    label = CompactName.distinct(path = relativePath, siblings = ruleFiles),
                    selected = !showAllRules && relativePath == selectedFile,
                    separatorBefore = offersAllFiles && index == 0,
                    sectionTitle = if (offersAllFiles || index > 0) null else "Rule files",
                ),
            )
        }
    }

    // "All files" is no path, but reads as its own tooltip and has no basename to shorten.
    val path = when {
        showAllRules -> "All files"
        else -> selectedFile ?: ruleFiles.first()
    }

    return BindingSpec(path = path, siblings = ruleFiles, items = items)
}

/** The chip's id for "every rule file of this entry at once"; anything else is a relative path. */
private const val ALL_RULE_FILES = "*all*"

/** Center panel that dispatches to the correct mode view based on [ruleMode]. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
fun CenterEditorPanel(
    state: RuleEditorState,
    scope: CoroutineScope,
    ruleMode: RuleMode,
    onRuleModeChange: (RuleMode) -> Unit,
    builderEditorState: BuilderEditorState = BuilderEditorState.fromBuilderRule(BuilderRule.None),
    allBuilderRules: List<BuilderRule> = emptyList(),
    catalogRules: List<CatalogRule> = emptyList(),
    onRuleSelected: (String) -> Unit = {},
    onAddRule: () -> Unit = {},
    onRenameRule: (oldId: String, newId: String, description: String) -> String? = { _, _, _ -> null },
    catalogActions: List<CatalogActionInfo> = emptyList(),
    onBuilderDslChange: (String) -> Unit = {},
    /** Where a refused builder gesture explains itself; reaches the status bar. */
    onBuilderMessage: (String) -> Unit = {},
    /** What the canvas highlights, and what the Inspector is pointed at. */
    selectedNodeId: String? = null,
    selectedStatementId: String? = null,
    selectedSteps: List<SelectionStep>? = null,
    onSelectNode: (String, List<SelectionStep>) -> Unit = { _, _ -> },
    onSelectStatement: (RuleBranch, String) -> Unit = { _, _ -> },
    testContent: @Composable () -> Unit = {},
    ruleTreeFiles: List<RuleTreeFile> = emptyList(),
    onTreeRuleSelected: (relativePath: String, ruleId: String) -> Unit = { _, _ -> },
    /** The navigator's links to other areas (file order, samples); recorded in the location history. */
    onShowArea: (AppArea) -> Unit,
    /** The workspace pieces the Visual tab is built from; see [BuilderModeContent]. */
    workspace: RuleWorkspaceSlots,
    modifier: Modifier = Modifier,
    /** The binding chip's choice: a rule file, or null for all files of the entry. */
    onOpenRuleFile: (relativePath: String?) -> Unit,
    /** A leaf of the rule trees: opens that condition's editor. */
    onOpenCondition: ((ruleId: String, anchor: RowAnchor) -> Unit)? = null,
    /** A rule of the outcome map or field flow: opens it in the Builder. */
    onOpenRule: ((ruleId: String) -> Unit)? = null,
) {
    val viewMode = ruleMode.toViewMode()
    val diagramGraphicsLayer = rememberGraphicsLayer()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(color = BgElevated),
    ) {
        RulesAreaHeader(
            state = state,
            scope = scope,
            ruleMode = ruleMode,
            onRuleModeChange = onRuleModeChange,
            onOpenRuleFile = onOpenRuleFile,
        )

        // The Visual workspace is flush (its columns and canvas carry their own padding); other modes keep theirs.
        val visual = viewMode == ViewMode.BUILDER || viewMode == ViewMode.BOARD
        // Visual draws the trail inside its workspace column, right of the navigator, where `Esc` is handled.
        if (!visual) {
            workspace.contextBar()
            Divider(color = BorderColor)
        }
        val modePadding = if (visual) Modifier else Modifier.padding(all = CanvasDimens.CANVAS_PADDING_COMPACT)
        Box(modifier = Modifier.weight(weight = 1f).then(other = modePadding)) {
            CenterModeContent(
                viewMode = viewMode,
                state = state,
                builderEditorState = builderEditorState,
                allBuilderRules = allBuilderRules,
                catalogRules = catalogRules,
                catalogActions = catalogActions,
                ruleTreeFiles = ruleTreeFiles,
                diagramGraphicsLayer = diagramGraphicsLayer,
                onRuleModeChange = onRuleModeChange,
                onRuleSelected = onRuleSelected,
                onAddRule = onAddRule,
                onRenameRule = onRenameRule,
                onBuilderDslChange = onBuilderDslChange,
                onBuilderMessage = onBuilderMessage,
                selectedNodeId = selectedNodeId,
                selectedStatementId = selectedStatementId,
                selectedSteps = selectedSteps,
                onSelectNode = onSelectNode,
                onSelectStatement = onSelectStatement,
                onTreeRuleSelected = onTreeRuleSelected,
                onShowArea = onShowArea,
                onOpenRuleFile = onOpenRuleFile,
                onOpenCondition = onOpenCondition,
                onOpenRule = onOpenRule,
                testContent = testContent,
                workspace = workspace,
            )
        }
    }
}

/**
 * Dispatches to the view for [viewMode].
 *
 * Split out of [CenterEditorPanel] so that function is only the frame — header, divider, body — and the
 * `when` that has to grow a branch for every new view lives on its own. `BUILDER` and `BOARD` share a
 * branch: they are two canvases over one rule, not two views of the panel.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun CenterModeContent(
    viewMode: ViewMode,
    state: RuleEditorState,
    builderEditorState: BuilderEditorState,
    allBuilderRules: List<BuilderRule>,
    catalogRules: List<CatalogRule>,
    catalogActions: List<CatalogActionInfo>,
    ruleTreeFiles: List<RuleTreeFile>,
    diagramGraphicsLayer: GraphicsLayer,
    onRuleModeChange: (RuleMode) -> Unit,
    onRuleSelected: (String) -> Unit,
    onAddRule: () -> Unit,
    onRenameRule: (oldId: String, newId: String, description: String) -> String?,
    onBuilderDslChange: (String) -> Unit,
    onBuilderMessage: (String) -> Unit,
    selectedNodeId: String?,
    selectedStatementId: String?,
    selectedSteps: List<SelectionStep>?,
    onSelectNode: (String, List<SelectionStep>) -> Unit,
    onSelectStatement: (RuleBranch, String) -> Unit,
    onTreeRuleSelected: (relativePath: String, ruleId: String) -> Unit,
    onShowArea: (AppArea) -> Unit,
    onOpenRuleFile: (relativePath: String?) -> Unit,
    onOpenCondition: ((ruleId: String, anchor: RowAnchor) -> Unit)?,
    onOpenRule: ((ruleId: String) -> Unit)?,
    testContent: @Composable () -> Unit,
    workspace: RuleWorkspaceSlots,
) {
            when (viewMode) {
                ViewMode.BUILDER, ViewMode.BOARD -> BuilderModeContent(
                    boardActive = viewMode == ViewMode.BOARD,
                    state = state,
                    builderEditorState = builderEditorState,
                    catalogActions = catalogActions,
                    ruleTreeFiles = ruleTreeFiles,
                    allBuilderRules = allBuilderRules,
                    onAddRule = onAddRule,
                    onRenameRule = onRenameRule,
                    onBuilderDslChange = onBuilderDslChange,
                    onBuilderMessage = onBuilderMessage,
                    selectedNodeId = selectedNodeId,
                    selectedStatementId = selectedStatementId,
                    selectedSteps = selectedSteps,
                    onSelectNode = onSelectNode,
                    onSelectStatement = onSelectStatement,
                    onTreeRuleSelected = onTreeRuleSelected,
                    onShowArea = onShowArea,
                    workspace = workspace,
                )

                ViewMode.CODE,
                ViewMode.DIAGRAM,
                -> Column(modifier = Modifier.fillMaxSize()) {
                    MainEditorContentSection(
                        state = state,
                        diagramGraphicsLayer = diagramGraphicsLayer,
                        isDiagram = viewMode == ViewMode.DIAGRAM,
                        chosenRuleId = builderEditorState.ruleId.ifBlank { null },
                        onOpenCondition = onOpenCondition,
                        onOpenRule = onOpenRule,
                    )
                }

                ViewMode.TEST -> testContent()
                ViewMode.TABLE -> TableModeContent(
                    state = state,
                    catalogRules = catalogRules,
                    selectedRuleId = builderEditorState.ruleId,
                    onRuleSelected = onRuleSelected,
                    onRuleModeChange = onRuleModeChange,
                    onOpenRuleFile = onOpenRuleFile,
                )
            }
}

/** Table mode: every rule of the entry at a glance, with a click through to the Builder. */
@Suppress("FunctionNaming")
@Composable
private fun TableModeContent(
    state: RuleEditorState,
    catalogRules: List<CatalogRule>,
    selectedRuleId: String,
    onRuleSelected: (String) -> Unit,
    onRuleModeChange: (RuleMode) -> Unit,
    onOpenRuleFile: (String?) -> Unit,
) {
    // The whole entry, not the open buffer: the same texts the Builder's operand pickers read.
    val files = remember(
        state.selectedManifestEntry.value,
        state.ruleValue.value.text,
        state.parsedManifest.value,
        state.inMemoryRuleFiles.value,
        state.showAllRules.value,
    ) {
        state.tableFiles()
    }
    RuleTablePanel(
        entryName = state.selectedManifestEntry.value.orEmpty(),
        files = files,
        catalogRules = catalogRules,
        selectedRuleId = selectedRuleId,
        onRuleClick = { ruleId ->
            onRuleSelected(ruleId)
            onRuleModeChange(RuleMode.BUILDER)
        },
        onShowInCode = { file ->
            file?.let(onOpenRuleFile)
            onRuleModeChange(RuleMode.CODE)
        },
        modifier = Modifier.fillMaxSize(),
    )
}

/**
 * The Visual tab: navigator, then the workspace — the context bar, the canvas, and the drawer under it.
 *
 * The navigator has a fixed width and the workspace takes the rest; the context column is the shell's
 * right panel. Only the workspace is elastic, and it clips — see `RuleWorkspaceColumn` and
 * `WorkspaceLayout` for why that is the whole of the no-overlap guarantee.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun BuilderModeContent(
    boardActive: Boolean,
    state: RuleEditorState,
    builderEditorState: BuilderEditorState,
    catalogActions: List<CatalogActionInfo>,
    ruleTreeFiles: List<RuleTreeFile>,
    allBuilderRules: List<BuilderRule>,
    onAddRule: () -> Unit,
    onRenameRule: (oldId: String, newId: String, description: String) -> String?,
    onBuilderDslChange: (String) -> Unit,
    onBuilderMessage: (String) -> Unit,
    selectedNodeId: String?,
    selectedStatementId: String?,
    selectedSteps: List<SelectionStep>?,
    onSelectNode: (String, List<SelectionStep>) -> Unit,
    onSelectStatement: (RuleBranch, String) -> Unit,
    onTreeRuleSelected: (relativePath: String, ruleId: String) -> Unit,
    onShowArea: (AppArea) -> Unit,
    workspace: RuleWorkspaceSlots,
) {
    Row(modifier = Modifier.fillMaxSize()) {
        NavigatorColumn(state = state) { collapseFocus ->
            RuleNavigator(
                files = ruleTreeFiles,
                rules = allBuilderRules,
                selectedRuleId = builderEditorState.ruleId,
                onRuleSelected = onTreeRuleSelected,
                onAddRule = onAddRule,
                onCollapse = { foldRuleTree(state = state, expanded = false) },
                onShowArea = onShowArea,
                collapseFocus = collapseFocus,
            )
        }
        RuleWorkspaceColumn(
            contextBar = workspace.contextBar,
            selectionKey = selectedNodeId ?: selectedStatementId,
            onEscape = workspace.onEscape,
            modifier = Modifier.weight(weight = 1f).fillMaxHeight(),
        ) {
            workspace.canvasFrame {
                if (boardActive) {
                    BoardWithScrollbar(
                        state = state,
                        builderEditorState = builderEditorState,
                        catalogActions = catalogActions,
                        ruleTreeFiles = ruleTreeFiles,
                        allBuilderRules = allBuilderRules,
                        selectedNodeId = selectedNodeId,
                        selectedStatementId = selectedStatementId,
                        onSelectNode = { nodeId -> onSelectNode(nodeId, emptyList()) },
                        onSelectStatement = onSelectStatement,
                        onSelectRule = onTreeRuleSelected,
                        onDslChange = onBuilderDslChange,
                        onMessage = onBuilderMessage,
                        onRenameRule = onRenameRule,
                    )
                } else {
                    OutlineCanvas(
                        state = builderEditorState,
                        catalogActions = catalogActions,
                        selectedNodeId = selectedNodeId,
                        selectedStatementId = selectedStatementId,
                        selectedSteps = selectedSteps,
                        onSelectNode = onSelectNode,
                        onSelectStatement = onSelectStatement,
                        onDslChange = onBuilderDslChange,
                        onMessage = onBuilderMessage,
                        onRenameRule = onRenameRule,
                        ruleIds = rememberOpenRuleIds(state = state),
                        inlineEditor = workspace.inlineEditor,
                        modifier = Modifier.fillMaxSize(),
                        scrollState = workspace.canvasScroll,
                        contentPadding = canvasPadding(rule = builderEditorState),
                    )
                }
            }
        }
    }
}

/**
 * The navigator and the 1 dp line after it, or nothing while folded: the area bar's `☰ Rules` brings it back.
 * After an unfold, keyboard focus lands on its collapse button.
 */
@Suppress("FunctionNaming")
@Composable
private fun NavigatorColumn(state: RuleEditorState, navigator: @Composable (FocusRequester) -> Unit) {
    if (!state.ruleTreeExpanded.value) return
    val collapseFocus = remember { FocusRequester() }
    FocusAfterFold(state = state, expanded = true, target = collapseFocus)
    navigator(collapseFocus)
    Divider(
        color = BorderColor,
        modifier = Modifier.width(width = ControlDimens.BORDER).fillMaxHeight(),
    )
}

/** Folds or unfolds the navigator; focus then follows to the control that undoes it ([FocusAfterFold]). */
private fun foldRuleTree(state: RuleEditorState, expanded: Boolean) {
    state.ruleTreeExpanded.value = expanded
    state.ruleTreeFocusPending.value = true
}

/**
 * Moves focus to [target] once a fold to [expanded] is pending: the button that had focus is gone with the
 * column or bar item it sat in, and focus would otherwise drop to nowhere.
 */
@Composable
private fun FocusAfterFold(state: RuleEditorState, expanded: Boolean, target: FocusRequester) {
    val due = state.ruleTreeFocusPending.value && state.ruleTreeExpanded.value == expanded
    LaunchedEffect(due) {
        if (!due) return@LaunchedEffect
        // The area bar lays its items out in a subcomposition, after this effect starts: try for a few frames.
        var focused = false
        var frames = 0
        while (!focused && frames < FOCUS_FRAMES) {
            withFrameNanos { }
            // Throws while the target is not attached yet; that frame simply did not count.
            focused = runCatching { target.requestFocus() }.getOrDefault(defaultValue = false)
            frames++
        }
        state.ruleTreeFocusPending.value = false
    }
}

private const val FOCUS_FRAMES = 3

/** [openRuleIds], parsed again only when the entry, the open file or the text changes. */
@Composable
private fun rememberOpenRuleIds(state: RuleEditorState): List<String> {
    val entry = state.selectedManifestEntry.value
    return remember(entry, state.selectedManifestRuleFile.value, state.ruleValue.value.text) {
        state.openRuleIds()
    }
}

/**
 * Every rule id of the entry in run order, read from the open text rather than the working copy: a rename or
 * an added rule must count at once, not after the next save or file switch.
 */
internal fun RuleEditorState.openRuleIds(): List<String> {
    return parsedRuleFilesForCurrentEntryWithOpenBuffer().flatMap { file -> file.rules.map { rule -> rule.id } }
}

/** The Board with the desktop scroll bar at its right edge: the board scrolls as one, and says so. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun BoardWithScrollbar(
    state: RuleEditorState,
    builderEditorState: BuilderEditorState,
    catalogActions: List<CatalogActionInfo>,
    ruleTreeFiles: List<RuleTreeFile>,
    allBuilderRules: List<BuilderRule>,
    selectedNodeId: String?,
    selectedStatementId: String?,
    onSelectNode: (String) -> Unit,
    onSelectStatement: (RuleBranch, String) -> Unit,
    onSelectRule: (relativePath: String, ruleId: String) -> Unit,
    onDslChange: (String) -> Unit,
    onMessage: (String) -> Unit,
    onRenameRule: (oldId: String, newId: String, description: String) -> String?,
) {
    val scroll = rememberScrollState()
    Box(modifier = Modifier.fillMaxSize()) {
        BoardCanvas(
            state = builderEditorState,
            catalogActions = catalogActions,
            files = ruleTreeFiles,
            rules = allBuilderRules,
            selectedNodeId = selectedNodeId,
            selectedStatementId = selectedStatementId,
            onSelectNode = onSelectNode,
            onSelectStatement = onSelectStatement,
            onSelectRule = onSelectRule,
            onDslChange = onDslChange,
            onMessage = onMessage,
            modifier = Modifier.fillMaxSize(),
            contentPadding = canvasPadding(rule = builderEditorState),
            onRenameRule = onRenameRule,
            ruleIds = rememberOpenRuleIds(state = state),
            scroll = scroll,
        )
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(scrollState = scroll),
            modifier = Modifier.align(alignment = Alignment.CenterEnd).fillMaxHeight(),
        )
    }
}

/**
 * The area header for the Rules area — the same header the other three areas have.
 *
 * What it replaces: a "Rule Editor" title over a bordered icon toggle, with a *second* row of buttons
 * underneath it. The second row existed because the tabs and the actions competed for one line and the
 * actions absorbed every shortfall, until the last button's label wrapped one letter per line. The
 * shared header ranks the actions instead — the primary verb keeps its label at any width, the
 * secondary ones fall back to their icons, and the rare ones were never on the bar.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun RulesAreaHeader(
    state: RuleEditorState,
    scope: CoroutineScope,
    ruleMode: RuleMode,
    onRuleModeChange: (RuleMode) -> Unit,
    onOpenRuleFile: (String?) -> Unit,
) {
    val viewMode = ruleMode.toViewMode()
    var ruleValue by state.ruleValue
    val entryRuleFiles = entryRuleFiles(state = state)
    val navigatorToggleFocus = remember { FocusRequester() }
    FocusAfterFold(state = state, expanded = false, target = navigatorToggleFocus)

    AreaHeader(
        title = "Rules",
        binding = ruleFileBinding(
            ruleFiles = entryRuleFiles,
            selectedFile = state.selectedManifestRuleFile.value,
            showAllRules = state.showAllRules.value,
            // "All files" is only meaningful where the view can show more than one at once, and only
            // when the entry actually has more than one — unchanged from the `☰` menu this replaces.
            offersAllFiles = entryRuleFiles.size >= 2 &&
                (viewMode == ViewMode.DIAGRAM || viewMode == ViewMode.TEST),
        ),
        onBindingItem = { id -> onOpenRuleFile(id.takeUnless { it == ALL_RULE_FILES }) },
        tabs = { density ->
            ModeTabs(
                modes = RULE_TABS,
                // The board has no tab of its own: it is the Visual tab drawn the other way, so that is
                // the tab that has to look selected while it is showing.
                current = if (ruleMode == RuleMode.BOARD) RuleMode.BUILDER else ruleMode,
                label = { mode -> mode.displayName },
                onSelect = onRuleModeChange,
                icon = { mode -> mode.icon },
                // Five tabs is the widest strip in the app, so it degrades in two steps rather than
                // one: the glyphs go first and the words only after them, because "Diagram" teaches
                // and "⬡" does not.
                showIcons = density == BarDensity.FULL,
                showLabels = density != BarDensity.MINIMAL,
            )
        },
        actions = rulesActions(state = state, viewMode = viewMode),
        onAction = { id ->
            runRulesAction(
                id = id,
                state = state,
                scope = scope,
                ruleValue = ruleValue,
                onRuleValueChange = { value -> ruleValue = value },
            )
        },
        // Only the Visual tab draws the navigator, so only there does folding it leave something to unfold.
        onShowNavigator = { foldRuleTree(state = state, expanded = true) }.takeIf {
            !state.ruleTreeExpanded.value && (viewMode == ViewMode.BUILDER || viewMode == ViewMode.BOARD)
        },
        navigatorToggleFocus = navigatorToggleFocus,
        // Five tabs need a good 300 dp more than a two-tab header before they can hold every label; the file
        // name gives way first. RulesAreaBarLayoutTest checks both thresholds with `☰ Rules` and a long name.
        fullWidth = CanvasDimens.RULES_BAR_FULL_MIN_WIDTH,
        compactWidth = CanvasDimens.RULES_BAR_COMPACT_MIN_WIDTH,
    )
}

/** The tabs the Rules area offers, in order. [RuleMode.BOARD] is deliberately not one of them. */
private val RULE_TABS: List<RuleMode> = listOf(
    RuleMode.BUILDER,
    RuleMode.CODE,
    RuleMode.DIAGRAM,
    RuleMode.TEST,
    RuleMode.TABLE,
)

/** The rule files of the entry being edited, which is what the chip's menu lists. */
private fun entryRuleFiles(state: RuleEditorState): List<String> {
    return state.parsedManifest.value
        ?.entries
        ?.find { entry -> entry.id == state.selectedManifestEntry.value }
        ?.rules
        .orEmpty()
}

/** The action ids the Rules header reports. */
private const val ACTION_LOAD = "load"
private const val ACTION_COPY = "copy"
private const val ACTION_VALIDATE = "validate"
private const val ACTION_EXPORT_PREFIX = "export-overview:"

/**
 * What each mode offers, ranked.
 *
 * `Validate` is the primary verb wherever a rule is being written — the Builder generates the same DSL
 * the code view holds, so "is this valid" is the same question in both. It carries the check icon and says
 * what it checks in its tooltip. The rest have no icon, so they keep their words and move into the `•••`
 * menu when the bar is short.
 */
private fun rulesActions(state: RuleEditorState, viewMode: ViewMode): List<HeaderAction> {
    return when (viewMode) {
        ViewMode.BUILDER, ViewMode.BOARD -> exportOverviewActions(state = state) + validateAction()

        ViewMode.CODE -> listOf(
            HeaderAction(id = ACTION_LOAD, label = "Load rule…"),
            HeaderAction(id = ACTION_COPY, label = "Copy rule"),
        ) + exportOverviewActions(state = state) + validateAction()

        ViewMode.DIAGRAM, ViewMode.TEST, ViewMode.TABLE -> emptyList()
    }
}

private fun validateAction(): List<HeaderAction> {
    return listOf(
        HeaderAction(
            id = ACTION_VALIDATE,
            label = "Validate",
            icon = WorkbenchIcons.Check,
            tooltip = "Validate entire entry",
            emphasis = ActionEmphasis.PRIMARY,
        ),
    )
}

/**
 * One overflow entry per format.
 *
 * Disabled rather than dropped when no entry is selected: the action exists for every project, and an
 * entry that vanishes from a menu reads as a feature that is missing rather than one not applicable.
 */
private fun exportOverviewActions(state: RuleEditorState): List<HeaderAction> {
    val hasEntry = state.selectedManifestEntry.value != null
    return RuleOverviewExport.Format.entries.map { format ->
        HeaderAction(
            id = ACTION_EXPORT_PREFIX + format.name,
            label = "Export overview — ${format.label}",
            emphasis = ActionEmphasis.OVERFLOW,
            enabled = hasEntry,
        )
    }
}

/** Runs what the header reported. Every branch is the behaviour the old button had. */
@Suppress("LongParameterList")
private fun runRulesAction(
    id: String,
    state: RuleEditorState,
    scope: CoroutineScope,
    ruleValue: TextFieldValue,
    onRuleValueChange: (TextFieldValue) -> Unit,
) {
    when {
        id == ACTION_LOAD -> scope.launch { loadRuleFile(state = state, onRuleValueChange = onRuleValueChange) }
        id == ACTION_COPY -> copyRule(state = state, ruleValue = ruleValue)
        id == ACTION_VALIDATE -> scope.launch { state.validateNow(ruleText = state.ruleValue.value.text) }
        id.startsWith(prefix = ACTION_EXPORT_PREFIX) -> {
            val format = RuleOverviewExport.Format.valueOf(id.removePrefix(prefix = ACTION_EXPORT_PREFIX))
            scope.launch { exportRuleOverview(state = state, format = format) }
        }
    }
}

/**
 * Loads a rule file into the buffer.
 *
 * There is deliberately no "Save rule" beside it: rule files are written by Save Project along with the
 * manifest that indexes them. A separate write also went behind the project's back, leaving it convinced
 * the file had been changed by someone else the next time it saved.
 */
private suspend fun loadRuleFile(state: RuleEditorState, onRuleValueChange: (TextFieldValue) -> Unit) {
    val content = pickRuleFile()
    if (content != null) {
        onRuleValueChange(TextFieldValue(text = content))
        state.setStatus(msg = "Rule loaded", kind = StatusKind.SUCCESS)
    } else {
        state.setStatus(msg = "Load cancelled", kind = StatusKind.IDLE)
    }
}

private fun copyRule(state: RuleEditorState, ruleValue: TextFieldValue) {
    if (ruleValue.text.isNotBlank()) {
        copyToClipboard(ruleValue.text)
        state.setStatus(msg = "Rule copied to clipboard", kind = StatusKind.SUCCESS)
    } else {
        state.refuse(msg = "Nothing to copy", kind = StatusKind.IDLE)
    }
}

/**
 * The Validate button's work: parse, validate, and report.
 *
 * Unlike the debounced pass in the editor, an explicit click reports a parse failure — someone who
 * pressed Validate is asking, so silence would read as "it is fine".
 */
private fun RuleEditorState.validateNow(ruleText: String) {
    val schema = ruleSchema
    if (schema == null) {
        refuse(msg = "No schema loaded", kind = StatusKind.ERROR)
        return
    }
    if (ruleText.isBlank()) {
        refuse(msg = "Rule is empty", kind = StatusKind.IDLE)
        return
    }

    // The whole entry when a project is open, so the click reports what the engine would at load time —
    // including the files the editor is not showing. One open file falls back to validating just that.
    val outcome = validateOpenEntry() ?: RuleValidationRunner.run(
        ruleText = ruleText,
        schema = schema,
        actions = parsedActionSchema.value,
        inheritedVariables = inheritedVariablesForOpenBuffer(),
    )

    when (outcome) {
        is RuleValidationOutcome.Completed -> if (outcome.isValid) {
            setStatus(msg = "Validation passed", kind = StatusKind.SUCCESS)
            diagnosticsText.value = "No issues found"
            diagnosticsList.value = emptyList()
        } else {
            setStatus(msg = "${outcome.diagnostics.size} issue(s) found", kind = StatusKind.ERROR)
            diagnosticsList.value = outcome.diagnostics
            diagnosticsText.value = outcome.diagnostics.joinToString(separator = "\n") { d ->
                "[${d.severity}] ${d.message}${d.suggestion?.let { " → $it" } ?: ""}"
            }
        }

        is RuleValidationOutcome.Threw -> {
            setStatus(msg = "Parse error: ${outcome.cause.message}", kind = StatusKind.ERROR)
            diagnosticsText.value = outcome.cause.toString()
            diagnosticsList.value = RuleValidationRunner.parseProblems(cause = outcome.cause)
        }
    }
}
