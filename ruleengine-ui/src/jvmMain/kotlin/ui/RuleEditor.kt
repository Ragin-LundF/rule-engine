package ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ruleengine.core.errors.Severity
import ruleengine.dsl.ast.rule.RuleAst
import ruleengine.dsl.parser.Parser
import ui.actions.ActionSchemaYamlBridge
import ui.actions.hasValidationIssues
import ui.builder.BuilderRulesController
import ui.builder.RuleAstToBuilderMapper
import ui.builder.model.BuilderRule
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.catalog.CatalogActionInfo
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.outline.InlineEditorHeader
import ui.components.feedback.ToastHost
import ui.diagrams.model.RuleSource
import ui.dock.DockController
import ui.editor.rules.RuleEditorState
import ui.editor.rules.model.StatusKind
import ui.editor.rules.parseRulesOrNull
import ui.editor.rules.sections.DiagnosticsSection
import ui.editor.rules.sections.DiscardAllFilesEditsDialog
import ui.editor.rules.sections.StatusBarSection
import ui.editor.rules.sections.TopBarSection
import ui.editor.rules.sections.showsInspectorToggle
import ui.editor.yaml.SyncModelAndYaml
import ui.manifest.ManifestYamlBridge
import ui.manifest.model.ManifestEditorState
import ui.project.ProjectWorkspace
import ui.project.dialog.ProjectDialogHost
import ui.project.manifest.manifestEntrySelection
import ui.project.manifest.toEditorState
import ui.schema.FieldSchemaYamlBridge
import ui.schema.hasValidationIssues
import ui.schema.model.FieldReadersModel
import ui.settings.SettingsController
import ui.settings.SettingsPersistence
import ui.settings.SettingsScreen
import ui.tester.RuleTestController
import ui.theme.ThemeController
import ui.theme.ThemePersistence
import ui.theme.dimens.PanelDimens
import ui.theme.dimens.ResponsiveDimens
import ui.theme.dimens.ShellDimens
import ui.theme.dimens.SurfaceDimens
import ui.workbench.AppAreaIconRail
import ui.workbench.RightPanelController
import ui.workbench.RightPanelPersistence
import ui.workbench.RuleWorkbenchScreen
import ui.workbench.RuleWorkbenchViewModel
import ui.workbench.WorkbenchRightPanel
import ui.workbench.areas.ActionsAreaContent
import ui.workbench.areas.ManifestAreaContent
import ui.workbench.areas.RulesAreaContent
import ui.workbench.areas.SamplesAreaContent
import ui.workbench.areas.SchemaAreaContent
import ui.workbench.areas.applyActionsYaml
import ui.workbench.areas.applySchemaYaml
import ui.workbench.builderCatalogActionsFrom
import ui.workbench.builderCatalogFieldsFrom
import ui.workbench.builderCatalogVariablesFrom
import ui.workbench.catalogActionsFrom
import ui.workbench.catalogFieldsFrom
import ui.workbench.catalogRulesFrom
import ui.workbench.diagram.ExpandedDiagramWindow
import ui.workbench.earlierVariablesFrom
import ui.workbench.fieldReadersFrom
import ui.workbench.history.WorkbenchNavigator
import ui.workbench.inspector.BuilderNodeInspector
import ui.workbench.inspectorSelectionFor
import ui.workbench.model.CanvasSelection
import ui.workbench.model.InspectorItem
import ui.workbench.model.RuleWorkbenchState
import ui.workbench.model.WorkbenchAction
import ui.workbench.model.mode.ActionMode
import ui.workbench.model.mode.AppArea
import ui.workbench.model.mode.RuleMode
import ui.workbench.model.mode.SchemaMode
import ui.workbench.readingRulesOf
import ui.workbench.rules.ruleTreeFilesFrom
import ui.workbench.rules.toViewMode
import ui.workbench.uiDiagnosticsFrom
import ui.workbench.workspace.RuleContextPanel
import ui.workbench.workspace.WorkspaceCrumbs
import ui.workbench.workspace.WorkspaceScopes
import java.nio.file.Path

// ── Main composable ───────────────────────────────────────────────────────────

// Down from 925 lines to ~209: the effects, the derivations, every area's content and both panels
// now live in their own files. What is left is the screen's wiring — the state it owns, the
// derivations that feed the slots, and one call filling those slots — and it does not compress
// further without hiding the layout behind indirection that makes it harder to read, not easier.
// `CyclomaticComplexMethod` was suppressed here too and is no longer needed.
@Composable
actual fun RuleEditor(
    closeController: AppCloseController,
    saveController: AppSaveController,
    historyController: AppHistoryController,
    launchWindowWidth: Dp?,
) {
    RuleEditorScreen(
        closeController = closeController,
        saveController = saveController,
        historyController = historyController,
        launchWindowWidth = launchWindowWidth,
    )
}

/**
 * [RuleEditor] with the Open Project dialog replaceable, so a flow test can open a project from disk the
 * way a user does, without a native dialog.
 */
@Suppress("LongMethod")
@Composable
internal fun RuleEditorScreen(
    closeController: AppCloseController,
    saveController: AppSaveController,
    historyController: AppHistoryController,
    launchWindowWidth: Dp?,
    chooseManifestToOpen: () -> Path? = { pickProjectManifestPath() },
) {
    val scope = rememberCoroutineScope()

    // Root workbench state (navigation, selection, panel tabs).
    val workbenchViewModel = remember {
        RuleWorkbenchViewModel(
            initialState = RuleWorkbenchState.Empty.copy(rightPanelTab = RightPanelPersistence.loadTab()),
        )
    }
    val workbenchState by workbenchViewModel.state.collectAsState()

    // Centralized state container for the editor content (text, parsed schema, diagnostics).
    // The panel's stored open state is applied here rather than in a LaunchedEffect: an effect runs
    // after the first composition, so a restored-open panel would render collapsed for one frame.
    val state = remember {
        RuleEditorState(scope = scope).also { editorState ->
            editorState.rightPanelExpanded.value = panelOpenAtLaunch(launchWindowWidth = launchWindowWidth)
        }
    }

    // Owns the project on disk: open, new, save, and linking shared schema/action files.
    val workspace = remember { ProjectWorkspace(state = state, chooseManifestToOpen = chooseManifestToOpen) }

    DisposableEffect(key1 = closeController, key2 = workspace) {
        closeController.onCloseRequested = workspace::requestClose
        onDispose { closeController.onCloseRequested = null }
    }

    // Guarded on `isDirty` so the shortcut does exactly what the toolbar button does — the button is
    // disabled when clean, and an unguarded save on a pristine project would open the native Save
    // dialog through `createScratchSession()`.
    DisposableEffect(key1 = saveController, key2 = workspace) {
        saveController.onSaveRequested = { if (workspace.isDirty) workspace.saveProject() }
        onDispose { saveController.onSaveRequested = null }
    }

    val closeApproved by workspace.closeRequested
    LaunchedEffect(key1 = closeApproved) {
        if (closeApproved) closeController.confirmClose()
    }

    // Keep the legacy editor view mode in sync with the workbench rule mode.
    LaunchedEffect(key1 = workbenchState.ruleMode) {
        state.viewMode.value = workbenchState.ruleMode.toViewMode()
    }

    // Opening a project is an explicit ProjectLoader call, not a side effect of the parsed manifest
    // changing: keying an effect on a data class meant re-opening an equal-but-different manifest
    // never fired, and the "only when nothing is selected" guard meant the second project of a
    // session silently kept the first one's rules.

    RuleEditorTextEffects(state = state)

    // ── Test panel state ──────────────────────────────────────────────────────
    // Created by remember with no keys, so the controller and its caret-visible run state live for
    // the whole window session exactly as the `remember { mutableStateOf(...) }` it replaces did.
    val testController = remember { RuleTestController(state = state, scope = scope) }
    val testInputState by testController.input
    // C-20 "stale": a result describes the entry it ran against, so any edit of the entry clears it.
    LaunchedEffect(
        state.selectedManifestEntry.value,
        state.ruleValue.value.text,
        state.schemaText.value,
        state.actionSchemaText.value,
        state.manifestText.value,
    ) {
        testController.entryChanged()
    }

    // ── Parsed rules of the open file, for the builder and the rule roster ─────
    val diagramRulesForWindow = remember(key1 = state.ruleValue.value.text) {
        runCatching { Parser(input = state.ruleValue.value.text).parseRules() }.getOrElse { emptyList() }
    }

    // ── Parsed rules for the expanded diagram window ───────────────────────────
    // The one buffer holds whatever the entry is showing — a single file or all of them — so
    // expanding a view cannot narrow or widen what it draws.
    val expandedDiagramRules = remember(key1 = state.ruleValue.value.text) {
        runCatching { Parser(input = state.ruleValue.value.text).parseRules() }.getOrElse { emptyList() }
    }

    // ── All builder rules derived from all parsed rule ASTs ──────────────────────
    val allBuilderRules = remember(key1 = diagramRulesForWindow) {
        if (diagramRulesForWindow.isEmpty()) {
            listOf(BuilderRule.None)
        } else {
            diagramRulesForWindow.map { ast -> RuleAstToBuilderMapper.map(ast) }
        }
    }

    // ── Builder rules: selection and one editor state per rule ────────────────
    // remember with no keys: the controller and its state map outlive every re-parse, which is what
    // keeps the rule list alive across tab switches.
    val builderRules = remember {
        BuilderRulesController(
            ruleText = { state.ruleValue.value.text },
            // TextFieldValue without a selection: the caret returns to offset 0 after a rename or an
            // add, exactly as it did before.
            onRuleTextChange = { text -> state.ruleValue.value = TextFieldValue(text = text) },
        )
    }
    val builderStateMap by builderRules.stateMap

    // Two effects, in this order, on purpose: Compose applies them in declaration order, and that
    // decides whether the active state below resolves against the old or the new map on the first
    // frame after a parse. Do not merge them.
    LaunchedEffect(key1 = allBuilderRules, key2 = state.selectedManifestEntry.value) {
        builderRules.syncSelection(
            rules = allBuilderRules,
            preferredId = state.selectedManifestEntry.value,
        )
    }

    // While nothing parses every keystroke counts: a rule changed after the first break must go read-only too.
    val unparsedText = state.ruleValue.value.text.takeIf { diagramRulesForWindow.isEmpty() }
    LaunchedEffect(key1 = allBuilderRules, key2 = unparsedText) {
        builderRules.rebuildStateMap(rules = allBuilderRules)
    }

    val activeBuilderEditorState = builderRules.activeState()

    // ── Catalog data derived from parsed schema/actions/rules ─────────────────
    // The remember keys stay here on purpose: they are what decides when each list goes stale, and
    // catalogRules deliberately does not key on the diagnostics it reads.
    val builderCatalogFields = remember(key1 = state.parsedSchema.value, key2 = state.activeScope) {
        builderCatalogFieldsFrom(schema = state.ruleSchema)
    }
    // Variables in scope depend on which rule is open, so this keys on the selected rule as well as
    // on the entry's text. Appended to the schema fields so every operand picker offers them without
    // a second catalog to thread through the tree.
    // The open buffer, not the saved file: a variable has to reach the operand picker as soon as its
    // row is added, not once the file is written.
    // The manifest and the working copy too: a file added to the entry counts at once.
    val entryRuleTexts = remember(
        state.selectedManifestEntry.value,
        state.ruleValue.value.text,
        state.parsedManifest.value,
        state.inMemoryRuleFiles.value,
    ) {
        state.ruleTextsForCurrentEntryWithOpenBuffer()
    }
    // Parsed once; null = does not parse, which the readers below must tell apart from "no rules".
    val entryParses = remember(key1 = entryRuleTexts) {
        entryRuleTexts.map { (path, text) -> path to parseRulesOrNull(text = text) }
    }
    val entryRuleFiles = remember(key1 = entryParses) {
        entryParses.map { (path, rules) -> RuleSource(relativePath = path, rules = rules.orEmpty()) }
    }
    val builderCatalogVariables = remember(key1 = entryRuleFiles, key2 = activeBuilderEditorState.ruleId) {
        builderCatalogVariablesFrom(
            files = entryRuleFiles,
            uptoRuleId = activeBuilderEditorState.ruleId.takeIf { it.isNotBlank() },
        )
    }
    val earlierVariables = remember(key1 = entryRuleFiles, key2 = activeBuilderEditorState.ruleId) {
        earlierVariablesFrom(
            files = entryRuleFiles,
            uptoRuleId = activeBuilderEditorState.ruleId.takeIf { it.isNotBlank() },
        )
    }
    // Who reads a field or emits an action is a fact about the whole entry, not the file on screen: a
    // count from the open file alone let a field read in another file be deleted.
    val lastGoodRules = remember(state.selectedManifestEntry.value, state.manifestBaseDir.value) {
        mutableMapOf<String, List<RuleAst>>()
    }
    val readingRules = remember(key1 = entryParses) {
        readingRulesOf(parses = entryParses, lastGood = lastGoodRules, savedText = state::savedRuleText)
    }
    val entryRules = readingRules.rules
    val fieldReaders = remember(key1 = readingRules, key2 = state.parsedSchema.value, key3 = state.activeScope) {
        // The document schema and scope, not `ruleSchema`: the Schema area names fields by document path.
        fieldReadersFrom(rules = entryRules, schema = state.parsedSchema.value, scope = state.activeScope)
    }
    val catalogFields = remember(
        key1 = state.parsedSchema.value,
        key2 = state.activeScope,
        key3 = entryRules,
    ) {
        catalogFieldsFrom(schema = state.parsedSchema.value, rules = entryRules, scope = state.activeScope)
    }
    val fieldReadersModel = remember(catalogFields, fieldReaders, readingRules.unparsableFile) {
        FieldReadersModel(
            byPath = catalogFields.associate { field -> field.id to emptyList<String>() } + fieldReaders,
            unparsableFile = readingRules.unparsableFile,
        )
    }
    // `withVariables` rather than list concatenation: a plain `+` yields a List and would drop the
    // bare-alias index the catalog carries.
    val builderFieldsAndVariables = remember(key1 = builderCatalogFields, key2 = builderCatalogVariables) {
        builderCatalogFields.withVariables(variables = builderCatalogVariables)
    }
    val catalogActions = remember(key1 = state.parsedActionSchema.value, key2 = entryRules) {
        catalogActionsFrom(actions = state.parsedActionSchema.value, rules = entryRules)
    }
    val builderCatalogActions = remember(key1 = state.parsedActionSchema.value) {
        builderCatalogActionsFrom(actions = state.parsedActionSchema.value)
    }
    val hasErrors = state.diagnosticsList.value.any { it.severity == Severity.ERROR }
    val uiDiagnostics = remember(key1 = state.diagnosticsList.value) {
        uiDiagnosticsFrom(diagnostics = state.diagnosticsList.value)
    }
    val catalogRules = remember(key1 = diagramRulesForWindow, key2 = hasErrors) {
        catalogRulesFrom(
            rules = diagramRulesForWindow,
            hasErrors = hasErrors,
            diagnosticsEmpty = state.diagnosticsList.value.isEmpty(),
            ruleTextNotBlank = state.ruleValue.value.text.isNotBlank(),
        )
    }

    // ── Rule tree for Builder mode: one file node per manifest rule file ─────
    val ruleTreeFiles = remember(
        key1 = state.selectedManifestEntry.value,
        key2 = state.ruleValue.value.text,
        key3 = state.diagnosticsList.value,
    ) {
        ruleTreeFilesFrom(
            parsedFiles = state.parsedRuleFilesForCurrentEntry(),
            fallbackRuleIds = builderStateMap.keys,
            currentFile = state.selectedManifestRuleFile.value,
            diagnostics = state.diagnosticsList.value,
        )
    }

    // ── What the Inspector describes ──────────────────────────────────────────
    // Derived here rather than dispatched from each click site. Every way of choosing a rule — the
    // rule tree, the table, the builder's own header, a rename, an added rule, a sample, a switch of
    // manifest file — lands in `BuilderRulesController.selectedId` and shows up as
    // `activeBuilderEditorState.ruleId`, so reading that one value cannot miss a path, and a new path
    // cannot forget to dispatch.
    // Keyed on the whole `TextFieldValue`, so a caret move invalidates it as surely as an edit does —
    // in code mode the caret *is* the selection.
    val inspectorSelection = remember(
        workbenchState.ruleMode,
        state.ruleValue.value,
        catalogRules,
        activeBuilderEditorState.ruleId,
        uiDiagnostics,
    ) {
        inspectorSelectionFor(
            ruleMode = workbenchState.ruleMode,
            ruleText = state.ruleValue.value.text,
            ruleIds = catalogRules.map { it.id },
            caret = state.ruleValue.value.selection.start,
            builderRuleId = activeBuilderEditorState.ruleId,
            diagnostics = uiDiagnostics,
        )
    }

    val showRefusal: (String) -> Unit = { message -> state.refuse(msg = message, kind = StatusKind.ERROR) }

    val navigator = remember {
        WorkbenchNavigator(
            state = state,
            workspace = workspace,
            builderRules = builderRules,
            viewModel = workbenchViewModel,
            canvasScroll = ScrollState(initial = 0),
            onSkipped = showRefusal,
        )
    }
    DisposableEffect(key1 = historyController, key2 = navigator) {
        historyController.onBack = navigator::back
        historyController.onForward = navigator::forward
        historyController.canBack = { navigator.canBack }
        onDispose {
            historyController.onBack = null
            historyController.onForward = null
            historyController.canBack = { false }
        }
    }

    // Guarded on the area, not fired unconditionally: a field or action selected in the Schema or
    // Actions area has to survive until the user comes back to the rules, and re-entering the Rules
    // area is what puts the rule back. Within the Rules area a rule change deliberately does replace
    // a selected condition — that condition belonged to the rule just left. While a location is being
    // restored, `settle` writes the selection instead.
    LaunchedEffect(key1 = inspectorSelection.ruleId, key2 = workbenchState.appArea) {
        if (workbenchState.appArea == AppArea.RULES && navigator.pending == null) {
            workbenchViewModel.dispatch(
                action = WorkbenchAction.SelectRule(ruleId = inspectorSelection.ruleId),
            )
        }
    }

    val rightPanel = remember {
        RightPanelController(
            expanded = state.rightPanelExpanded,
            width = state.rightPanelWidth,
            viewModel = workbenchViewModel,
        )
    }

    // One dock controller for every area: the height is shared, the open state is per surface, and both
    // are persisted. Held here rather than per area so switching area cannot reset either.
    val dock = remember {
        DockController(
            height = state.dockHeight,
            expanded = state.dockExpanded,
            tab = state.dockTab,
        )
    }

    // Kept composed for every area, not just the one that draws the editor: the Inspector can edit a
    // field or an action while another area is on screen, and an effect that is not composed cannot push
    // that edit to the YAML.
    SyncModelAndYaml(
        sync = state.schemaEditor,
        yaml = state.schemaText.value,
        textMode = workbenchState.schemaMode == SchemaMode.YAML,
        fromYaml = { yaml -> FieldSchemaYamlBridge.fromYaml(yaml = yaml) },
        toYaml = { editorState -> FieldSchemaYamlBridge.toYaml(state = editorState) },
        hasIssues = { editorState -> editorState.hasValidationIssues() },
        isReadOnly = { editorState -> editorState.isReadOnly },
        onYamlChange = { newYaml -> state.applySchemaYaml(yaml = newYaml) },
        parseError = "Invalid YAML: could not parse field schema",
    )
    SyncModelAndYaml(
        sync = state.actionEditor,
        yaml = state.actionSchemaText.value,
        textMode = workbenchState.actionMode == ActionMode.YAML,
        fromYaml = { yaml -> ActionSchemaYamlBridge.fromYaml(yaml = yaml) },
        toYaml = { editorState -> ActionSchemaYamlBridge.toYaml(state = editorState) },
        hasIssues = { editorState -> editorState.hasValidationIssues() },
        isReadOnly = { editorState -> editorState.isReadOnly },
        onYamlChange = { newYaml -> state.applyActionsYaml(yaml = newYaml) },
        parseError = "Invalid YAML: could not parse action schema",
    )

    val inRuleWorkspace = isRuleWorkspace(state = workbenchState)
    val selectItem: (InspectorItem) -> Unit = { item ->
        workbenchViewModel.dispatch(action = WorkbenchAction.SelectInspectorItem(item = item))
    }
    val applyBuilderDsl: (String) -> Unit = { newDsl ->
        builderRules.applyDsl(ruleId = activeBuilderEditorState.ruleId, newDsl = newDsl)?.let(showRefusal)
    }
    LaunchedEffect(key1 = navigator.pending, key2 = activeBuilderEditorState.ruleId, key3 = workbenchState.appArea) {
        navigator.settle(activeRuleId = activeBuilderEditorState.ruleId)
    }
    // A move held up by an unsaved-work question goes on, or is taken back, once the question is answered.
    LaunchedEffect(
        workspace.dialog.value,
        state.pendingRuleFileSwitch.value,
        state.selectedManifestEntry.value,
        state.selectedManifestRuleFile.value,
    ) {
        navigator.resumeGuarded()
    }

    ProjectDialogHost(workspace = workspace)
    DiscardAllFilesEditsDialog(state = state)

    RuleWorkbenchScreen(
        topBar = {
            TopBarSection(
                workspace = workspace,
                manifestName = state.parsedManifest.value?.name,
                canBack = navigator.canBack,
                canForward = navigator.canForward,
                onBack = navigator::back,
                onForward = navigator::forward,
                entrySelection = manifestEntrySelection(
                    session = workspace.session.value,
                    parsedManifest = state.parsedManifest.value,
                    selectedEntryId = state.selectedManifestEntry.value,
                ),
                onSelectEntry = navigator::selectEntry,
                onAddEntry = navigator::addEntry,
                inspectorOpen = rightPanel.isInspectorOpen,
                showInspectorToggle = showsInspectorToggle(
                    area = workbenchState.appArea,
                    ruleMode = workbenchState.ruleMode,
                ),
                onToggleInspector = rightPanel::toggleInspector,
            )
        },
        iconRail = {
            AppAreaIconRail(
                selectedArea = workbenchState.appArea,
                onAreaSelected = { area -> navigator.showArea(area = area) },
                modifier = Modifier.fillMaxHeight(),
            )
        },
        centerContent = {
            val canvasSelection = CanvasSelection.of(item = workbenchState.selectedInspectorItem)

            when (workbenchState.appArea) {
                AppArea.RULES -> RulesAreaContent(
                    state = state,
                    scope = scope,
                    ruleMode = workbenchState.ruleMode,
                    onRuleModeChange = { mode ->
                        workbenchViewModel.dispatch(action = WorkbenchAction.SelectRuleMode(mode = mode))
                    },
                    builderRules = builderRules,
                    builderEditorState = activeBuilderEditorState,
                    allBuilderRules = allBuilderRules,
                    catalogRules = catalogRules,
                    catalogActions = builderCatalogActions,
                    ruleTreeFiles = ruleTreeFiles,
                    // A gesture the Builder refuses — emptying a `when`, or promoting a row whose
                    // operator has no value-expression form — says why here rather than doing nothing.
                    onBuilderMessage = showRefusal,
                    // The canvas highlights whatever the Inspector is pointed at, and moves it. Both
                    // read the one selection the workbench already holds, so they cannot disagree.
                    selectedNodeId = canvasSelection.nodeId,
                    selectedStatementId = canvasSelection.statementId,
                    selectedSteps = canvasSelection.steps,
                    // The editor opens under the row now, so choosing a row no longer opens the Inspector.
                    onSelectNode = { nodeId, steps ->
                        selectItem(InspectorItem.Condition(conditionId = nodeId, steps = steps))
                    },
                    onSelectStatement = { branch, statementId ->
                        selectItem(InspectorItem.Statement(branch = branch, statementId = statementId))
                    },
                    testInputState = testInputState,
                    onTestInputStateChange = testController::update,
                    testController = testController,
                    hasErrors = hasErrors,
                    dock = dock,
                    selectedItem = workbenchState.selectedInspectorItem,
                    onSelectItem = selectItem,
                    inlineEditor = {
                        InlineBuilderEditor(
                            item = workbenchState.selectedInspectorItem,
                            builderState = activeBuilderEditorState,
                            builderFields = builderFieldsAndVariables,
                            builderActions = catalogActions,
                            onSelectItem = selectItem,
                            onDslChange = applyBuilderDsl,
                            onMessage = showRefusal,
                        )
                    },
                    navigator = navigator,
                    modifier = Modifier.fillMaxSize(),
                )

                AppArea.SCHEMA -> SchemaAreaContent(
                    state = state,
                    mode = workbenchState.schemaMode,
                    onModeChange = { mode ->
                        workbenchViewModel.dispatch(action = WorkbenchAction.SelectSchemaMode(mode = mode))
                    },
                    workspace = workspace,
                    expandedDiagramRules = expandedDiagramRules,
                    dock = dock,
                    selectedFieldId = canvasSelection.fieldId,
                    // The rules reading each dotted path, from the same walk as the Inspector's count, so
                    // the row's tag and the delete guard cannot disagree; every declared field has a key.
                    readBy = fieldReadersModel,
                    onMessage = showRefusal,
                    modifier = Modifier.fillMaxSize(),
                    onInspectField = { fieldId ->
                        workbenchViewModel.dispatch(
                            action = WorkbenchAction.SelectField(fieldId = fieldId),
                        )
                        rightPanel.showInspector()
                    },
                    onSelectCheck = { fieldId ->
                        navigator.select(item = InspectorItem.Field(id = fieldId))
                        rightPanel.showInspector()
                    },
                )

                AppArea.ACTIONS -> ActionsAreaContent(
                    state = state,
                    mode = workbenchState.actionMode,
                    onModeChange = { mode ->
                        workbenchViewModel.dispatch(action = WorkbenchAction.SelectActionMode(mode = mode))
                    },
                    workspace = workspace,
                    expandedDiagramRules = expandedDiagramRules,
                    dock = dock,
                    selectedActionName = canvasSelection.actionName,
                    emittedBy = catalogActions.associate { action -> action.name to action.usages },
                    unparsableFile = readingRules.unparsableFile,
                    onMessage = showRefusal,
                    modifier = Modifier.fillMaxSize(),
                    onInspectAction = { actionName ->
                        workbenchViewModel.dispatch(
                            action = WorkbenchAction.SelectAction(actionName = actionName),
                        )
                        rightPanel.showInspector()
                    },
                    onSelectCheck = { actionName ->
                        navigator.select(item = InspectorItem.Action(name = actionName))
                        rightPanel.showInspector()
                    },
                )

                AppArea.MANIFEST -> ManifestAreaContent(
                    state = state,
                    mode = workbenchState.manifestMode,
                    onModeChange = { mode ->
                        workbenchViewModel.dispatch(action = WorkbenchAction.SelectManifestMode(mode = mode))
                    },
                    workspace = workspace,
                    dock = dock,
                    // What the board reads, for the question only the manifest can answer: whether the
                    // order of these files leaves a `$variable` read with nothing before it to publish.
                    ruleTreeFiles = ruleTreeFiles,
                    allBuilderRules = allBuilderRules,
                    manifestSelected = workbenchState.selectedInspectorItem is InspectorItem.Manifest,
                    onSelectManifest = {
                        workbenchViewModel.dispatch(
                            action = WorkbenchAction.SelectInspectorItem(
                                item = InspectorItem.Manifest(name = state.manifestText.value),
                            ),
                        )
                        rightPanel.showInspector()
                    },
                    // The manifest's whole job is to point at the other three files, so its paths point
                    // back: clicking one is how you get to what it names.
                    onOpenSchema = { navigator.showArea(area = AppArea.SCHEMA) },
                    onOpenActions = { navigator.showArea(area = AppArea.ACTIONS) },
                    onOpenRuleFile = { path -> navigator.openRuleFile(relativePath = path) },
                    onOpenRule = { path, ruleId -> navigator.openRule(relativePath = path, ruleId = ruleId) },
                    modifier = Modifier.fillMaxSize(),
                    onSelectEntry = navigator::selectEntry,
                    onAddEntry = navigator::addEntry,
                )

                AppArea.SAMPLES -> SamplesAreaContent(
                    state = state,
                    workspace = workspace,
                    scope = scope,
                    onSampleApplied = {
                        workbenchViewModel.dispatch(
                            action = WorkbenchAction.SelectAppArea(area = AppArea.RULES),
                        )
                    },
                    onReturnToWorkspace = {
                        workbenchViewModel.dispatch(
                            action = WorkbenchAction.SelectAppArea(area = AppArea.RULES),
                        )
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                // Left inline: a pass-through to a screen that reads no editor state, so a file of
                // its own would hold nothing but this call.
                AppArea.SETTINGS -> SettingsScreen(
                    shortcut = SettingsController.autoCompleteShortcut,
                    onShortcutChange = { shortcut ->
                        SettingsController.setAutoCompleteShortcut(
                            shortcut = shortcut,
                            persist = SettingsPersistence::saveAutoCompleteShortcut,
                        )
                    },
                    isDark = ThemeController.isDark,
                    onToggleTheme = {
                        ThemeController.isDark = !ThemeController.isDark
                        ThemePersistence.saveIsDark(isDark = ThemeController.isDark)
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        },
        rightPanel = {
            RightPanelContent(
                contextColumn = inRuleWorkspace,
                contextPanel = {
                    RuleContextPanel(
                        ruleId = activeBuilderEditorState.ruleId,
                        testInput = testInputState,
                        onJsonChange = testController::inputChanged,
                        onRun = { testController.run(ruleText = state.ruleValue.value.text, explainRefusal = true) },
                        onLoadJson = { testController.loadInputJson() },
                        scope = WorkspaceScopes.of(
                            state = activeBuilderEditorState,
                            item = workbenchState.selectedInspectorItem,
                            catalog = builderFieldsAndVariables,
                            earlierVariables = earlierVariables,
                        ),
                        expanded = state.rightPanelExpanded.value,
                        onToggleExpanded = rightPanel::toggleExpanded,
                        runsWholeEntry = state.selectedManifestRuleFile.value == null,
                        refusal = testController.refusal.value,
                        onDismissRefusal = testController::dismissRefusal,
                        onViewTrace = {
                            workbenchViewModel.dispatch(action = WorkbenchAction.SelectRuleMode(mode = RuleMode.TEST))
                        },
                        onOpenSchema = { navigator.showArea(area = AppArea.SCHEMA) },
                        onOpenProducer = { variable ->
                            navigator.openRule(relativePath = variable.producerFile, ruleId = variable.producerRuleId)
                        },
                    )
                },
                workbenchPanel = {
                    WorkbenchRightPanel(
                        state = state,
                        tab = workbenchState.rightPanelTab,
                        onTabChange = rightPanel::selectTab,
                        selectedInspectorItem = workbenchState.selectedInspectorItem,
                        catalogFields = catalogFields,
                        catalogActions = catalogActions,
                        catalogRules = catalogRules,
                        fieldReaders = fieldReadersModel,
                        builderEditorState = activeBuilderEditorState,
                        ruleStates = builderStateMap,
                        builderFields = builderFieldsAndVariables,
                        // The Inspector edits, so it writes rule text the same way the canvas does.
                        onBuilderDslChange = { newDsl ->
                            builderRules.applyDsl(ruleId = activeBuilderEditorState.ruleId, newDsl = newDsl)
                                ?.let(showRefusal)
                        },
                        onBuilderMessage = showRefusal,
                        onSelectInspectorItem = { item ->
                            workbenchViewModel.dispatch(action = WorkbenchAction.SelectInspectorItem(item = item))
                        },
                        manifestState = manifestShownInInspector(workspace = workspace, state = state),
                        onManifestChange = { edited -> workspace.applyManifestEditorState(edited = edited) },
                        activeEntryId = workspace.session.value?.activeEntryId,
                        // The document schema, not `ruleSchema`: a scope names a field of the file as written.
                        schemaFieldTypes = state.parsedSchema.value?.fields
                            ?.map { (id, definition) -> id.value to definition.type.name.lowercase() }
                            ?.toMap(),
                        // Relativized by the workspace, because only it knows where the manifest lives.
                        chooseManifestPath = { kind -> workspace.choosePathForManifest(kind = kind) },
                        chooseManifestPathDisabledReason = workspace.chosenPathBlockedReason,
                        uiDiagnostics = inspectorSelection.diagnostics,
                        testInputState = testInputState,
                        onTestInputStateChange = testController::update,
                        testController = testController,
                        onToggleExpanded = rightPanel::toggleExpanded,
                        onOpenCode = {
                            workbenchViewModel.dispatch(action = WorkbenchAction.SelectRuleMode(mode = RuleMode.CODE))
                        },
                        onEditInVisual = navigator::openRuleInBuilder,
                        // The usage lists carry rule ids only, so the rule is looked for in the open buffer.
                        onOpenRule = { ruleId -> navigator.openRule(relativePath = null, ruleId = ruleId) },
                    )
                },
            )
        },
        bottomBar = {
            BottomBarContent(
                state = state,
                workspace = workspace,
                showDiagnostics = !inRuleWorkspace,
                area = workbenchState.appArea,
                // The buffer's own parse, the one the navigator lists, so the footer never counts differently.
                ruleCount = diagramRulesForWindow.size,
            )
        },
        rightPanelWidth = { window ->
            rightPanelWidthOf(state = state, contextColumn = inRuleWorkspace, window = window)
        },
        rightPanelMayOverlay = state.rightPanelExpanded.value,
        onRightPanelResize = rightPanelResizeOf(
            state = state,
            controller = rightPanel,
            contextColumn = inRuleWorkspace,
        ),
    )

    // Over the shell: RuleEditor sits in the window's Surface, a Box, so this layer stacks above the screen.
    Box(
        modifier = Modifier.fillMaxSize().padding(bottom = SurfaceDimens.TOAST_BOTTOM),
        contentAlignment = Alignment.BottomCenter,
    ) {
        ToastHost(state = state.toast)
    }

    // ── Expanded diagram window ───────────────────────────────────────────────
    // Opened by "Expand" in the diagram toolbar (DiagramToolsBar), which owns Expand and Restore.
    // Shares the same diagramRules state so it updates live while editing.
    if (state.showExpandedDiagram.value) {
        ExpandedDiagramWindow(
            state = state,
            rules = expandedDiagramRules,
            chosenRuleId = activeBuilderEditorState.ruleId.ifBlank { null },
            onOpenCondition = navigator::openCondition,
            onOpenRule = navigator::openRuleInBuilder,
        )
    }
}

/** The Visual tab of the Rules area is the rule workspace: navigator, workspace and context column. */
private fun isRuleWorkspace(state: RuleWorkbenchState): Boolean {
    return state.appArea == AppArea.RULES && (state.ruleMode == RuleMode.BUILDER || state.ruleMode == RuleMode.BOARD)
}

/** The editor that opens under the selected row of the outline, or nothing when no row is selected. */
@Composable
private fun InlineBuilderEditor(
    item: InspectorItem?,
    builderState: BuilderEditorState,
    builderFields: BuilderCatalog,
    builderActions: List<CatalogActionInfo>,
    onSelectItem: (InspectorItem) -> Unit,
    onDslChange: (String) -> Unit,
    onMessage: (String) -> Unit,
) {
    if (item == null) {
        return
    }
    WorkspaceCrumbs.editorTitle(state = builderState, item = item)?.let { title ->
        InlineEditorHeader(
            title = title,
            part = WorkspaceCrumbs.editorPart(state = builderState, item = item),
            onDone = { onSelectItem(InspectorItem.Rule(id = builderState.ruleId)) },
        )
    }
    BuilderNodeInspector(
        item = item,
        builderState = builderState,
        builderFields = builderFields,
        builderActions = builderActions,
        onSelectItem = onSelectItem,
        onDslChange = onDslChange,
        onMessage = onMessage,
    )
}

/** The context column in the rule workspace, the tabbed workbench panel everywhere else. */
@Composable
private fun RightPanelContent(
    contextColumn: Boolean,
    contextPanel: @Composable () -> Unit,
    workbenchPanel: @Composable () -> Unit,
) {
    if (contextColumn) {
        contextPanel()
    } else {
        workbenchPanel()
    }
}

/**
 * The diagnostics strip and the status bar. The rule workspace reports problems in one place — the context
 * bar's counter and the drawer's Checks tab — so it leaves out the strip that would list them a second time.
 */
@Composable
private fun BottomBarContent(
    state: RuleEditorState,
    workspace: ProjectWorkspace,
    showDiagnostics: Boolean,
    area: AppArea,
    ruleCount: Int,
) {
    if (showDiagnostics) {
        DiagnosticsSection(state = state)
    }
    StatusBarSection(state = state, workspace = workspace, area = area, ruleCount = ruleCount)
}

/**
 * The stored open state, but closed in a window narrower than 1140 dp (`panel = innerWidth >= 1140` in the
 * prototype). Not saved, so the next, wider launch opens it again; an unknown width keeps the stored state.
 */
private fun panelOpenAtLaunch(launchWindowWidth: Dp?): Boolean {
    val wideEnough = launchWindowWidth == null || launchWindowWidth >= ShellDimens.PANEL_OPEN_DEFAULT_MIN_WIDTH
    return RightPanelPersistence.loadExpanded() && wideEnough
}

/**
 * How wide the right panel is: the dragged width while open (`asideWidth` of the window until the user drags
 * it, D-8), the icon strip's width while closed — and in the rule workspace, the context column's
 * `asideWidth`, or nothing while it is hidden (D-7: no folded strip).
 */
private fun rightPanelWidthOf(state: RuleEditorState, contextColumn: Boolean, window: DpSize): Dp {
    return when {
        !state.rightPanelExpanded.value && contextColumn -> Dp(value = 0f)
        !state.rightPanelExpanded.value -> COLLAPSED_PANEL_WIDTH
        contextColumn -> ResponsiveDimens.asideWidth(window = window)
        else -> state.rightPanelWidth.value?.dp ?: ResponsiveDimens.asideWidth(window = window)
    }
}

/**
 * The shell's resize callback, or null when the panel should not be resizable.
 *
 * Null in the rule workspace, whose context column has a fixed width.
 *
 * Null while collapsed: a collapsed panel is an icon strip with one correct width, and a handle that
 * silently refuses to move is worse than no handle at all.
 *
 * Every new width goes through [RightPanelController.setWidth] rather than to the state, so the clamp that
 * keeps the width usable is applied in one place — see `RightPanelWidthTest`.
 */
private fun rightPanelResizeOf(
    state: RuleEditorState,
    controller: RightPanelController,
    contextColumn: Boolean,
): ((Dp) -> Unit)? {
    // The context column is fixed: only the workspace between the columns is elastic.
    if (!state.rightPanelExpanded.value || contextColumn) {
        return null
    }
    return { width -> controller.setWidth(value = width.value) }
}

/** The icon strip's width when the right panel is closed — wide enough for its vertical tab labels. */
private val COLLAPSED_PANEL_WIDTH = PanelDimens.COLLAPSED_PANEL_WIDTH

/** A sample has no session; its manifest is shown anyway, and a change to it is refused with the reason. */
private fun manifestShownInInspector(workspace: ProjectWorkspace, state: RuleEditorState): ManifestEditorState {
    workspace.session.value?.let { session -> return session.toEditorState() }
    return ManifestYamlBridge.fromYaml(yaml = state.manifestText.value).copy(isReadOnly = true)
}
