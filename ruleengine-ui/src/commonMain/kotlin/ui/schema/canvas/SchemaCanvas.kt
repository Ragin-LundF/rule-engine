package ui.schema.canvas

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
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ruleengine.core.domain.dto.field.isStructure
import ui.AccentCyan
import ui.AccentCyanSoft
import ui.AccentOrange
import ui.AccentRed
import ui.PrimaryBlue
import ui.TextSecondary
import ui.builder.components.row.groupRail
import ui.components.AccentTile
import ui.components.CanvasHeading
import ui.components.DeclarationRow
import ui.components.TinyButton
import ui.components.UsageChip
import ui.components.WorkbenchButton
import ui.components.icons.WorkbenchIcon
import ui.components.icons.WorkbenchIcons
import ui.editor.uniqueName
import ui.schema.FieldTemplates
import ui.schema.IssueLevel
import ui.schema.SchemaIssues
import ui.schema.model.EditableField
import ui.schema.model.FieldReadersModel
import ui.schema.model.SchemaEditorState
import ui.schema.model.SchemaFoldModel
import ui.schema.model.readersOf
import ui.schema.model.revealing
import ui.schema.model.toggled
import ui.schema.model.withNewField
import ui.schema.removeAtPath
import ui.schema.updateAtPath
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.ShellDimens
import ui.workbench.unparsableRefusal

/**
 * The field schema as an outline: one line per field, nested members on a bracket rail.
 *
 * What this replaces was a table in name only. `FieldSchemaTable` drew a `Path / Alias / Type /
 * Normalizers / Operators` header and then, under it, one bordered **card** per field holding three text
 * fields, a dropdown and two buttons on its first line, then a Format line, a Normalizers line of six
 * chips and an Operators line of up to seven. So the headers described columns that did not exist below
 * them, a field cost three to five rows of height, and — because every cell was a live text box — the
 * schema could only be edited, never read.
 *
 * Here the row is read and the Inspector writes. Twelve fields is twelve lines.
 *
 * The whole row is the click target. The 36 dp `ⓘ` button it replaces existed for a stated reason —
 * "every cell is a text field, so a row-wide target would fight the editing under it" — and that reason
 * is gone with the text fields.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
fun SchemaCanvas(
    state: SchemaEditorState,
    onStateChange: (SchemaEditorState) -> Unit,
    /** The folded structures; held by the caller so a fold outlives the area. */
    fold: SchemaFoldModel,
    onFoldChange: (SchemaFoldModel) -> Unit,
    modifier: Modifier = Modifier,
    /** The dotted path the Inspector is on, highlighted here. */
    selectedPath: String? = null,
    onSelectPath: (String) -> Unit = {},
    /** The loaded rules that read each field, by dotted path. Empty when nothing is parsed. */
    readBy: FieldReadersModel = FieldReadersModel(),
    /** Where a refused gesture explains itself — a delete that would break a rule. */
    onMessage: (String) -> Unit = {},
) {
    val editable = !state.isReadOnly
    val onToggle = { path: String -> onFoldChange(fold.toggled(path = path)) }
    RevealSelection(selected = selectedPath, fold = fold, onFoldChange = onFoldChange)

    Column(modifier = modifier.fillMaxSize().verticalScroll(state = rememberScrollState())) {
        Column(modifier = Modifier.widthIn(max = CanvasDimens.CONTENT_MAX_WIDTH).fillMaxWidth()) {
            if (state.isReadOnly) {
                Text(
                    text = "Read-only: the YAML uses constructs this editor cannot round-trip. " +
                        "Edit the text directly.",
                    style = WorkbenchType.small,
                    color = AccentOrange,
                    modifier = Modifier.padding(bottom = ControlDimens.ROW_GAP),
                )
            }
            AccentTile(
                icon = WorkbenchIcons.Schema,
                color = AccentCyan,
                soft = AccentCyanSoft,
                modifier = Modifier.padding(bottom = ControlDimens.ROW_GAP),
            )
            CanvasHeading(
                title = "Input fields",
                summary = "Fields and their allowed comparisons, in schema order.",
            )
            if (editable) {
                AddFieldRow(state = state, onStateChange = onStateChange, onSelectPath = onSelectPath)
            }
            state.fields.forEach { field ->
                FieldRow(
                    field = field,
                    path = field.path,
                    depth = 0,
                    state = state,
                    editable = editable,
                    selectedPath = selectedPath,
                    onSelectPath = onSelectPath,
                    readBy = readBy,
                    collapsedPaths = fold.collapsedPaths,
                    onToggleCollapsed = onToggle,
                    onStateChange = onStateChange,
                    onMessage = onMessage,
                )
            }
            if (state.fields.isEmpty()) {
                Text(
                    text = "(no fields yet — a rule can read nothing until one is declared)",
                    style = WorkbenchType.small,
                    color = TextSecondary,
                    modifier = Modifier.padding(vertical = CanvasDimens.SECTION_PADDING_V),
                )
            }
        }
    }
}

/** A field chosen elsewhere (the Inspector's members, a check) must be visible: unfolds what hides it, once. */
@Suppress("FunctionNaming")
@Composable
private fun RevealSelection(selected: String?, fold: SchemaFoldModel, onFoldChange: (SchemaFoldModel) -> Unit) {
    LaunchedEffect(selected) {
        val revealed = fold.revealing(selected = selected)
        if (revealed != fold) {
            onFoldChange(revealed)
        }
    }
}

/**
 * One field, and — when it is a structure — its members on a rail beneath it.
 *
 * Recursive, so nesting is unbounded.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun FieldRow(
    field: EditableField,
    path: String,
    depth: Int,
    state: SchemaEditorState,
    editable: Boolean,
    selectedPath: String?,
    onSelectPath: (String) -> Unit,
    readBy: FieldReadersModel,
    collapsedPaths: Set<String>,
    onToggleCollapsed: (String) -> Unit,
    onStateChange: (SchemaEditorState) -> Unit,
    onMessage: (String) -> Unit,
) {
    val selected = path == selectedPath
    val uses = readBy.byPath[path]?.size
    val issue = SchemaIssues.ofField(path = path, field = field, readBy = uses)
        // Notes are not row issues: "no rule reads this" is already said by the `unread` tag on the
        // same line, and repeating it in warning colour made a third of the rows look wrong.
        .firstOrNull { found -> found.level != IssueLevel.NOTE }

    DeclarationRow(
        accent = AccentCyan,
        selected = selected,
        onClick = { onSelectPath(path) },
        actions = {
            if (selected && editable) {
                RowActions(
                    field = field,
                    path = path,
                    readBy = readBy,
                    state = state,
                    onStateChange = onStateChange,
                    onSelectPath = onSelectPath,
                    onMessage = onMessage,
                )
            }
        },
    ) {
        Column(modifier = Modifier.weight(weight = 1f)) {
            FieldTokens(field = field)
            issue?.let { found -> IssueNote(issue = found) }
        }
        uses?.let { count -> UsageChip(count = count, zeroLabel = "unread") }
    }

    if (field.type.isStructure) {
        MemberRail(
            field = field,
            path = path,
            depth = depth,
            state = state,
            editable = editable,
            selectedPath = selectedPath,
            onSelectPath = onSelectPath,
            readBy = readBy,
            collapsedPaths = collapsedPaths,
            onToggleCollapsed = onToggleCollapsed,
            onStateChange = onStateChange,
            onMessage = onMessage,
        )
    }
}

/** A structure's members, drawn as the Builder's group rail (C-14), so the two areas bracket alike. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun MemberRail(
    field: EditableField,
    path: String,
    depth: Int,
    state: SchemaEditorState,
    editable: Boolean,
    selectedPath: String?,
    onSelectPath: (String) -> Unit,
    readBy: FieldReadersModel,
    collapsedPaths: Set<String>,
    onToggleCollapsed: (String) -> Unit,
    onStateChange: (SchemaEditorState) -> Unit,
    onMessage: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().groupRail()) {
        val collapsed = path in collapsedPaths
        RailHeader(
            field = field,
            path = path,
            collapsed = collapsed,
            onToggle = { onToggleCollapsed(path) },
        )
        val shown = if (collapsed) emptyList() else field.fields
        shown.forEach { member ->
            FieldRow(
                field = member,
                path = "$path.${member.path}",
                depth = depth + 1,
                state = state,
                editable = editable,
                selectedPath = selectedPath,
                onSelectPath = onSelectPath,
                readBy = readBy,
                collapsedPaths = collapsedPaths,
                onToggleCollapsed = onToggleCollapsed,
                onStateChange = onStateChange,
                onMessage = onMessage,
            )
        }
    }
}

/** The fold button over the members, or — with none to fold — the plain caption and why it is empty. */
@Suppress("FunctionNaming")
@Composable
private fun RailHeader(field: EditableField, path: String, collapsed: Boolean, onToggle: () -> Unit) {
    if (field.fields.isNotEmpty()) {
        RailToggle(field = field, path = path, collapsed = collapsed, onToggle = onToggle)
        return
    }
    RailTitle(field = field, color = PrimaryBlue)
    Text(
        text = "(no members — a structure with nothing in it cannot be navigated into)",
        style = WorkbenchType.small,
        color = TextSecondary,
    )
}

/** The rail's caption, `PATH MEMBERS`; the count is the `N members` badge on the field's own line. */
@Suppress("FunctionNaming")
@Composable
private fun RailTitle(field: EditableField, color: Color) {
    Text(text = "${field.path.uppercase()} MEMBERS", style = WorkbenchType.cap, color = color)
}

/**
 * The caption as a fold button: the navigator's file-header disclosure (chevron down/next), so a long
 * collection can be put out of the way. Its name carries the state, which the desktop bridge reads.
 */
@Suppress("FunctionNaming")
@Composable
private fun RailToggle(field: EditableField, path: String, collapsed: Boolean, onToggle: () -> Unit) {
    WorkbenchButton(
        onClick = onToggle,
        modifier = Modifier.semantics {
            val fold = if (collapsed) "collapsed" else "expanded"
            contentDescription = "$path, ${memberLabel(count = field.fields.size)}, $fold"
        },
        restColor = PrimaryBlue,
        bordered = false,
        paddingH = ShellDimens.NAV_FILE_PADDING,
        paddingV = ShellDimens.NAV_FILE_PADDING,
    ) { tint ->
        WorkbenchIcon(
            icon = if (collapsed) WorkbenchIcons.Next else WorkbenchIcons.Down,
            contentDescription = null,
            tint = tint,
        )
        RailTitle(field = field, color = tint)
    }
}

/** The selected row's own controls, which is the only time they take any space. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun RowActions(
    field: EditableField,
    path: String,
    readBy: FieldReadersModel,
    state: SchemaEditorState,
    onStateChange: (SchemaEditorState) -> Unit,
    onSelectPath: (String) -> Unit,
    onMessage: (String) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP)) {
        if (field.type.isStructure) {
            TinyButton(
                text = "+",
                onClick = {
                    val name = uniqueName(taken = field.fields.map { member -> member.path }, base = "member")
                    onStateChange(
                        state.copy(
                            fields = state.fields.updateAtPath(dotted = path) { host ->
                                host.copy(fields = host.fields + EditableField(path = name))
                            },
                        ),
                    )
                    onSelectPath("$path.$name")
                },
            )
        }
        TinyButton(
            text = "×",
            onClick = {
                val blocked = SchemaCanvasGuards.blockedRemoval(path = path, readBy = readBy)
                if (blocked != null) {
                    onMessage(blocked)
                } else {
                    onStateChange(state.copy(fields = state.fields.removeAtPath(dotted = path)))
                }
            },
        )
    }
}

@Suppress("FunctionNaming")
@Composable
private fun IssueNote(issue: ui.schema.SchemaIssue) {
    Text(
        text = issue.message,
        style = WorkbenchType.small,
        color = if (issue.level == IssueLevel.ERROR) AccentRed else AccentOrange,
        modifier = Modifier.padding(top = ControlDimens.TAG_GAP),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionNaming")
@Composable
private fun AddFieldRow(
    state: SchemaEditorState,
    onStateChange: (SchemaEditorState) -> Unit,
    onSelectPath: (String) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP),
        modifier = Modifier.padding(bottom = ControlDimens.ROW_GAP),
    ) {
        FieldTemplates.forEach { (label, template) ->
            TinyButton(
                text = "+ ${label.substringBefore(delimiter = " ").lowercase()}",
                onClick = {
                    val added = state.withNewField(template = template)
                    onStateChange(added)
                    onSelectPath(added.fields.last().path)
                },
            )
        }
    }
}

/** Guards on the canvas's structural gestures. */
internal object SchemaCanvasGuards {

    /**
     * Why [path] may not be removed, or null when it may.
     *
     * A field a loaded rule reads is not deleted silently: the rules are on disk, the delete would stop
     * the entry compiling, and the refusal is where that gets taught. Same rule as the Builder's
     * `blockedRemoval`, and the same reason — a gesture that springs back without saying why is
     * indistinguishable from a broken one.
     *
     * A structure goes with its members, so a rule reading `applicant.income` keeps `applicant` too.
     * [readBy] holds the rules reading each dotted path, as `FieldUsage` spells it. While a rule file's
     * rules are unknown, nothing is removed: an incomplete count must not fail open.
     */
    fun blockedRemoval(path: String, readBy: FieldReadersModel): String? {
        readBy.unparsableFile?.let { file -> return unparsableRefusal(file = file) }
        val readers = readBy.readersOf(path = path)
        if (readers.isEmpty()) {
            return null
        }
        val named = readers.take(n = NAMED_READERS).joinToString(separator = ", ")
        val more = readers.size - NAMED_READERS
        return "Not removed: $path is read by " + (if (readers.size == 1) "rule " else "rules ") + named +
            (if (more > 0) " and $more more" else "") +
            ". Change those rules first, or the entry stops compiling."
    }

    /** How many reading rules the refusal names before it only counts the rest. */
    private const val NAMED_READERS: Int = 3
}
