package ui.manifest.canvas

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Divider
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import ui.AccentOrange
import ui.BorderColor
import ui.PrimaryBlue
import ui.PrimaryGlow
import ui.TextPrimary
import ui.TextSecondary
import ui.components.CanvasHeading
import ui.components.Cap
import ui.components.InfoChip
import ui.components.PanelCard
import ui.components.SecondaryButton
import ui.components.StatusBadge
import ui.components.TinyButton
import ui.components.header.model.BadgeTone
import ui.manifest.RuleFileFlow
import ui.manifest.model.EditableManifestEntry
import ui.manifest.model.ManifestEditorState
import ui.manifest.model.ManifestRuleFileModel
import ui.manifest.model.withRuleMoved
import ui.manifest.scopeIssue
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.workbench.model.catalog.CatalogRuleStatus

/**
 * The manifest (C-33): the project, then per entry its two schema files and its rule files in run order.
 *
 * The file paths of the schema and the actions are **links**: the manifest is the one file whose whole job
 * is to point at the other three, so pointing back is what it should do. The rule files carry their
 * variable flow and `Move earlier` / `Move later`, because the order is what decides whether a `$variable`
 * a rule reads is set before it runs.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
fun ManifestCanvas(
    state: ManifestEditorState,
    modifier: Modifier = Modifier,
    onStateChange: (ManifestEditorState) -> Unit = {},
    /** The entry the project saves against, marked here. */
    activeEntryId: String? = null,
    selected: Boolean = false,
    onSelectManifest: () -> Unit = {},
    onSelectEntry: (String) -> Unit = {},
    /** Opens the Schema or Actions area — the paths are navigation. */
    onOpenSchema: () -> Unit = {},
    onOpenActions: () -> Unit = {},
    /**
     * Whether the editor currently holds the file that path names.
     *
     * "Loaded", not "on disk": the editor knows its working copy and the sample it was given, and a
     * verdict about the filesystem is one it cannot make for a project that has never been saved.
     */
    exists: (String) -> Boolean = { true },
    /**
     * What each rule file publishes and reads, by manifest-relative path.
     *
     * Empty when the rules have not been parsed. A read with no earlier producer is drawn in the warning
     * tone — the entry's one genuine warning, and the reason these rows are reorderable at all.
     */
    variableFlow: List<RuleFileFlow> = emptyList(),
    /** The rules of each rule file of the active entry, in manifest order, as the rows under the file path. */
    ruleFiles: List<ManifestRuleFileModel> = emptyList(),
    onOpenRuleFile: (relativePath: String) -> Unit = {},
    onOpenRule: (relativePath: String, ruleId: String) -> Unit = { _, _ -> },
    /**
     * Each top-level field of the loaded schema and its type, lowercased.
     *
     * The whole map, not just the collections: `scopeIssue` distinguishes "not a field at all" from
     * "is text, not a collection", and it can only tell them apart if it can see the non-collections.
     * Null means no schema is loaded, which is no verdict rather than a complaint.
     */
    fieldTypes: Map<String, String>? = null,
) {
    val activeEntry = state.entries.firstOrNull { entry -> entry.id == activeEntryId }
        ?: state.entries.firstOrNull()

    Column(modifier = modifier.fillMaxSize().verticalScroll(state = rememberScrollState())) {
        Column(
            modifier = Modifier.widthIn(max = CanvasDimens.CONTENT_MAX_WIDTH).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(space = ControlDimens.COL_GAP),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(color = if (selected) PrimaryGlow else Color.Transparent)
                    .clickable(role = Role.Button, onClick = onSelectManifest)
                    .semantics { this.selected = selected },
            ) {
                CanvasHeading(
                    title = state.name.ifBlank { "(unnamed project)" },
                    summary = summaryOf(entry = activeEntry),
                )
            }
            state.entries.forEachIndexed { index, entry ->
                EntrySection(
                    entry = entry,
                    ordinal = index + 1,
                    isActive = entry === activeEntry,
                    editable = !state.isReadOnly,
                    fieldTypes = fieldTypes,
                    onSelect = { onSelectEntry(entry.id) },
                    onOpenSchema = onOpenSchema,
                    onOpenActions = onOpenActions,
                    exists = exists,
                    // Only the active entry's. The loaded rules are that entry's rules, and a sibling can
                    // list the same files in another order — which is precisely what changes the answer.
                    variableFlow = if (entry === activeEntry) variableFlow else emptyList(),
                    ruleFiles = if (entry === activeEntry) ruleFiles else emptyList(),
                    onOpenRuleFile = onOpenRuleFile,
                    onOpenRule = onOpenRule,
                    onEntryChange = { updated ->
                        val entries = state.entries.mapIndexed { at, kept -> if (at == index) updated else kept }
                        onStateChange(state.copy(entries = entries))
                    },
                )
            }
            if (state.entries.isEmpty()) {
                Text(
                    text = "(no entries — nothing says what to run)",
                    style = WorkbenchType.small,
                    color = AccentOrange,
                )
            }
        }
    }
}

private fun summaryOf(entry: EditableManifestEntry?): String {
    entry ?: return "No entry defined."
    val scope = if (entry.scope.isBlank()) "Once per document" else "Once per ${entry.scope}"
    return "Active entry · ${entry.id.ifBlank { "(no id)" }} · $scope"
}

@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun EntrySection(
    entry: EditableManifestEntry,
    ordinal: Int,
    isActive: Boolean,
    editable: Boolean,
    fieldTypes: Map<String, String>?,
    onSelect: () -> Unit,
    onOpenSchema: () -> Unit,
    onOpenActions: () -> Unit,
    exists: (String) -> Boolean,
    variableFlow: List<RuleFileFlow>,
    ruleFiles: List<ManifestRuleFileModel>,
    onOpenRuleFile: (String) -> Unit,
    onOpenRule: (String, String) -> Unit,
    onEntryChange: (EditableManifestEntry) -> Unit,
) {
    EntryHeader(entry = entry, ordinal = ordinal, isActive = isActive, onSelect = onSelect)
    PanelCard(modifier = Modifier.fillMaxWidth(), accent = PrimaryBlue) {
        Column(verticalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP)) {
            FileLinkRow(label = "Schema", path = entry.schemaPath, exists = exists, onOpen = onOpenSchema)
            FileLinkRow(label = "Actions", path = entry.actionsPath, exists = exists, onOpen = onOpenActions)
            ScopeRow(entry = entry, fieldTypes = fieldTypes)

            Text(text = "File order", style = WorkbenchType.h2, color = TextPrimary)
            Text(
                text = "Each file can use variables set by earlier files. Moving a file changes evaluation.",
                style = WorkbenchType.body,
                color = TextSecondary,
            )
        }
        entry.rulePaths.forEachIndexed { index, path ->
            RuleFileSection(
                path = path,
                index = index,
                last = entry.rulePaths.lastIndex,
                editable = editable,
                exists = exists,
                flow = variableFlow.getOrNull(index)?.takeIf { it.relativePath == path },
                ruleFile = ruleFiles.getOrNull(index)?.takeIf { it.relativePath == path },
                onOpenFile = { onOpenRuleFile(path) },
                onOpenRule = { ruleId -> onOpenRule(path, ruleId) },
                onMove = { to -> onEntryChange(entry.withRuleMoved(from = index, to = to)) },
            )
        }
        if (entry.rulePaths.isEmpty()) {
            Text(
                text = "(no rule files — this entry has nothing to evaluate)",
                style = WorkbenchType.small,
                color = AccentOrange,
                modifier = Modifier.padding(top = ControlDimens.ROW_GAP),
            )
        }
    }
}

@Suppress("FunctionNaming")
@Composable
private fun EntryHeader(entry: EditableManifestEntry, ordinal: Int, isActive: Boolean, onSelect: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
    ) {
        Cap(text = "Entry $ordinal")
        Text(text = entry.id.ifBlank { "(no id)" }, style = WorkbenchType.mono, color = TextPrimary)
        if (isActive) {
            InfoChip(label = "the save target")
        } else {
            TinyButton(text = "edit this entry", onClick = onSelect)
        }
    }
}

/** A schema file row: its label, then the path as a link that opens that area, or "Not linked". */
@Suppress("FunctionNaming")
@Composable
private fun FileLinkRow(label: String, path: String, exists: (String) -> Boolean, onOpen: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
    ) {
        Text(text = label, style = WorkbenchType.body, color = TextSecondary)
        TinyButton(text = "${path.ifBlank { "Not linked" }} →", onClick = onOpen)
        when {
            path.isBlank() -> WarningNote(text = "the entry cannot load without it")
            !exists(path) -> WarningNote(text = "not loaded ⚠")
        }
    }
}

@Suppress("FunctionNaming")
@Composable
private fun ScopeRow(entry: EditableManifestEntry, fieldTypes: Map<String, String>?) {
    val issue = scopeIssue(scope = entry.scope, fieldTypes = fieldTypes)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
    ) {
        Text(text = "Scope", style = WorkbenchType.body, color = TextSecondary)
        Text(text = entry.scope.ifBlank { "(none)" }, style = WorkbenchType.mono, color = TextPrimary)
        if (issue != null) WarningNote(text = "$issue ⚠")
    }
}

/** One rule file: ordinal, path, the variables it publishes and reads, and the two moves. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun RuleFileSection(
    path: String,
    index: Int,
    last: Int,
    editable: Boolean,
    exists: (String) -> Boolean,
    flow: RuleFileFlow?,
    ruleFile: ManifestRuleFileModel?,
    onOpenFile: () -> Unit,
    onOpenRule: (String) -> Unit,
    onMove: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = ControlDimens.ROW_GAP)) {
        Divider(color = BorderColor, thickness = ControlDimens.BORDER)
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = ControlDimens.ROW_GAP),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
        ) {
            InfoChip(label = "${index + 1}")
            TinyButton(text = "$path →", onClick = onOpenFile)
            if (!exists(path)) WarningNote(text = "not loaded ⚠")
            Row(modifier = Modifier.weight(weight = 1f)) {}
            MoveButton(arrow = "↑", description = "Move $path earlier", enabled = editable && index > 0) {
                onMove(index - 1)
            }
            MoveButton(arrow = "↓", description = "Move $path later", enabled = editable && index < last) {
                onMove(index + 1)
            }
        }
        RuleRows(ruleFile = ruleFile, onOpenRule = onOpenRule)
        VariableBadges(flow = flow)
        flow?.reads?.filterNot { read -> read.resolved }?.forEach { read ->
            WarningNote(text = "reads \$${read.name} before any file publishes it — null on every run")
        }
    }
}

@Suppress("FunctionNaming")
@Composable
private fun MoveButton(arrow: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    SecondaryButton(
        text = arrow,
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = description },
    )
}

/** `↑` sets and `↓` reads; a read that cannot resolve is a warning, next to the control that changes it. */
@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionNaming")
@Composable
private fun VariableBadges(flow: RuleFileFlow?) {
    if (flow == null || (flow.sets.isEmpty() && flow.reads.isEmpty())) return
    FlowRow(
        modifier = Modifier.padding(top = ControlDimens.TAG_GAP),
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP),
    ) {
        flow.sets.forEach { name -> StatusBadge(label = "↑\$$name", tone = BadgeTone.SUCCESS) }
        flow.reads.forEach { read ->
            StatusBadge(
                label = "↓\$${read.name}",
                tone = if (read.resolved) BadgeTone.NEUTRAL else BadgeTone.WARNING,
            )
        }
    }
}

@Suppress("FunctionNaming")
@Composable
private fun WarningNote(text: String) {
    Text(text = text, style = WorkbenchType.small, color = AccentOrange)
}

/** The rules of one file: each id opens that rule, with its status as a badge. */
@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionNaming")
@Composable
private fun RuleRows(ruleFile: ManifestRuleFileModel?, onOpenRule: (String) -> Unit) {
    ruleFile ?: return
    val rules = ruleFile.rules
    if (rules == null) {
        WarningNote(text = "does not parse")
        return
    }
    rules.forEach { rule ->
        Row(
            modifier = Modifier.padding(top = ControlDimens.TAG_GAP),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP),
        ) {
            TinyButton(text = rule.id, onClick = { onOpenRule(rule.id) })
            StatusBadge(
                label = rule.status.label,
                tone = if (rule.status == CatalogRuleStatus.INVALID) BadgeTone.WARNING else BadgeTone.NEUTRAL,
            )
        }
    }
}
