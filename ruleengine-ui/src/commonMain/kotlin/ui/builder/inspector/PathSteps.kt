package ui.builder.inspector

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ui.AccentCyan
import ui.AccentOrange
import ui.BgSurface
import ui.BorderColor
import ui.TextSecondary
import ui.builder.OperandRules
import ui.builder.OperandText
import ui.builder.OperatorOptions
import ui.builder.components.dropdown.DropdownSelector
import ui.builder.components.filter.FilterPartEdits
import ui.builder.components.row.JoinButton
import ui.builder.components.row.PlainTextField
import ui.builder.components.row.groupMeaning
import ui.builder.components.row.groupRail
import ui.builder.model.BuilderConditionNode
import ui.builder.model.BuilderFilter
import ui.builder.model.BuilderPathDecoration
import ui.builder.model.BuilderPathStep
import ui.builder.model.asFilter
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.catalog.CatalogFieldInfo
import ui.builder.model.filter
import ui.builder.model.filters
import ui.builder.model.join
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.mutable.toMutable
import ui.builder.model.namesAField
import ui.builder.model.selection.SelectionStep
import ui.builder.model.slice
import ui.builder.model.sort
import ui.builder.model.withFilters
import ui.builder.model.withSegmentName
import ui.builder.model.withSlice
import ui.builder.model.withSort
import ui.builder.model.withoutSegment
import ui.components.TinyButton
import ui.components.ToggleButton
import ui.components.icons.WorkbenchIcons
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.LongExpressionDimens
import ui.util.replaceAt

/**
 * A field path as a **vertical list of steps**, one card per level.
 *
 * This replaces a horizontal breadcrumb of pills whose selected pill opened a separate `where` drawer.
 * Two things were wrong with that. The drawer was a second place to look, nested inside an operand
 * panel that was itself nested under a row — a fourth level of indentation for the thing the author
 * came to edit. And the decorations were reduced to the glyphs `↕ ⋯ 3` on a closed pill, so a silent
 * filter or a silent truncation was exactly what you had to open a drawer to discover.
 *
 * Here every step states what it carries. A filter, an ordering and a bound are visible on the card
 * that owns them, and the order-of-operations switch is a control rather than a consequence of where a
 * drawer row happened to sit.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun PathSteps(
    path: List<BuilderPathStep>,
    fields: BuilderCatalog,
    onPathChanged: (List<BuilderPathStep>) -> Unit,
    onDrillFilter: (depth: Int, filterIndex: Int) -> Unit,
    prefix: List<BuilderPathStep> = emptyList(),
    canAppend: Boolean = true,
) {
    InspectorSection(title = "Path", hint = "one step per level, picked from the schema")

    // Resolution runs over the whole path; only [path] is rendered. A segment opened on its own is
    // still the third level of its path, and offering it the schema's top-level fields is what used to
    // report a declared field as undeclared.
    val whole = prefix + path

    path.forEachIndexed { depth, step ->
        val level = prefix.size + depth
        val members = OperandRules.segmentOptions(fields = fields, path = whole, depth = level)
            .flatMap { field -> listOfNotNull(field.id, field.alias) }
        StepCard(
            step = step,
            depth = level,
            members = members,
            declared = OperandRules.fieldAt(fields = fields, path = whole.take(n = level + 1)) != null,
            orderable = OperandRules.canSort(fields = fields, path = whole, depth = level),
            memberOptions = OperandRules.filterFieldOptions(fields = fields, path = whole, depth = level),
            canRemove = level > 0 && prefix.isEmpty(),
            onStepChanged = { updated ->
                onPathChanged(path.replaceAt(index = depth, value = updated))
            },
            onNameChanged = { name ->
                onPathChanged(path.withSegmentName(depth = depth, name = name))
            },
            onRemove = { onPathChanged(path.withoutSegment(depth = depth)) },
            onDrillFilter = { index -> onDrillFilter(level, index) },
        )
    }

    // Suppressed when a single segment is being edited on its own: its setter replaces that one step,
    // so an appended segment would be generated into the panel and then silently dropped.
    if (canAppend && OperandRules.canAppendSegment(fields = fields, path = whole)) {
        val next = OperandRules
            .segmentOptions(fields = fields, path = whole, depth = whole.size)
            .firstOrNull()
        if (next != null) {
            InspectorActions {
                TinyButton(
                    text = "+ step into ${whole.lastOrNull()?.name.orEmpty()}",
                    onClick = { onPathChanged(path + BuilderPathStep(name = next.id)) },
                )
            }
        }
    }
}

/** One level of the path: its name, and everything applied to it. */
@Suppress("FunctionNaming", "LongParameterList", "LongMethod")
@Composable
private fun StepCard(
    step: BuilderPathStep,
    depth: Int,
    members: List<String>,
    declared: Boolean,
    orderable: Boolean,
    memberOptions: List<CatalogFieldInfo>,
    canRemove: Boolean,
    onStepChanged: (BuilderPathStep) -> Unit,
    onNameChanged: (String) -> Unit,
    onRemove: () -> Unit,
    onDrillFilter: (Int) -> Unit,
) {
    // A bare alias resolves without appearing among the members of its level — it stands for a whole
    // path rather than for one of them. Offering its own spelling keeps the dropdown from flagging a
    // legal identifier as off-list.
    val options = if (declared && step.name !in members) members + step.name else members
    val shape = RoundedCornerShape(size = LongExpressionDimens.STEPS_RADIUS)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = LongExpressionDimens.STEPS_GAP)
            .clip(shape = shape)
            .background(color = BgSurface)
            .border(width = ControlDimens.BORDER, color = BorderColor, shape = shape)
            .padding(all = LongExpressionDimens.STEPS_PADDING),
        verticalArrangement = Arrangement.spacedBy(space = LongExpressionDimens.STEPS_GAP),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(space = LongExpressionDimens.STEPS_GAP),
        ) {
            Text(text = "${depth + 1}", style = WorkbenchType.num, color = TextSecondary)
            val join = step.join
            if (join != null || members.isEmpty()) {
                // A segment below one the schema does not declare has nothing valid to offer, and the
                // name the rule text carried is preserved rather than rewritten. A join's key and inputs
                // are edited in its join view (under a condition row, or under a statement's editor),
                // where one edit reaches every copy.
                Text(
                    text = join?.let { OperandText.joinToDsl(join = it) } ?: step.name,
                    style = WorkbenchType.mono,
                    color = if (join != null) AccentCyan else AccentOrange,
                    modifier = Modifier.weight(weight = 1f),
                )
            } else {
                DropdownSelector(
                    label = "Segment ${depth + 1}",
                    selected = step.name,
                    options = options,
                    onSelected = onNameChanged,
                    modifier = Modifier.weight(weight = 1f),
                )
            }
            if (canRemove) {
                TinyButton(
                    text = "Remove path step ${depth + 1}",
                    icon = WorkbenchIcons.Close,
                    muted = true,
                    onClick = onRemove,
                )
            }
        }

        if (!declared && members.isNotEmpty()) {
            InspectorNote(
                text = "'${step.name}' is not declared in the schema. The rule still evaluates, but the " +
                    "members below it cannot be offered — declare it in Schema to edit this path here.",
                warning = true,
            )
        }

        StepFilters(
            step = step,
            memberOptions = memberOptions,
            onStepChanged = onStepChanged,
            onDrillFilter = onDrillFilter,
        )

        if (orderable) {
            StepOrdering(step = step, memberOptions = memberOptions, onStepChanged = onStepChanged)
            StepBound(step = step, onStepChanged = onStepChanged)
            StepOrderOfOperations(step = step, onStepChanged = onStepChanged)
        }
    }
}

/** The `where` restrictions of one level, `and`-joined in the order they were written. */
@Suppress("FunctionNaming")
@Composable
private fun StepFilters(
    step: BuilderPathStep,
    memberOptions: List<CatalogFieldInfo>,
    onStepChanged: (BuilderPathStep) -> Unit,
    onDrillFilter: (Int) -> Unit,
) {
    val existing = step.filters
    existing.forEachIndexed { index, current ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(space = LongExpressionDimens.STEPS_GAP),
        ) {
            StepLabel(text = if (index == 0) "where" else "and")
            Column(modifier = Modifier.weight(weight = 1f)) {
                InspectorLine(
                    text = "[ ${OperandText.filterToDsl(filter = current)} ]",
                    selected = false,
                    onClick = { onDrillFilter(index) },
                )
            }
            TinyButton(
                text = "Remove filter ${index + 1}",
                icon = WorkbenchIcons.Close,
                muted = true,
                onClick = {
                    onStepChanged(
                        step.withFilters(filters = existing.filterIndexed { i, _ -> i != index }),
                    )
                },
            )
        }
        if (!current.namesAField) {
            InspectorNote(
                text = "This restriction names nothing yet, so it contributes nothing to the rule.",
                warning = true,
            )
        }
    }
    // A restriction names a member of the element, so it needs declared members to name.
    if (memberOptions.isNotEmpty()) {
        InspectorActions {
            TinyButton(
                text = if (existing.isEmpty()) "+ where" else "+ and",
                onClick = {
                    onStepChanged(
                        step.withFilters(
                            filters = existing + filter(
                                field = memberOptions.first().id,
                                operator = OperatorOptions.FILTER_OPERATORS.first(),
                                value = "",
                            ),
                        ),
                    )
                },
            )
        }
    }
}

/** Which order to read this level's elements in — what `sortBy` generates. */
@Suppress("FunctionNaming")
@Composable
private fun StepOrdering(
    step: BuilderPathStep,
    memberOptions: List<CatalogFieldInfo>,
    onStepChanged: (BuilderPathStep) -> Unit,
) {
    val ordering = step.sort
    if (ordering == null) {
        InspectorActions {
            TinyButton(
                text = "+ order by",
                onClick = {
                    onStepChanged(
                        step.withSort(
                            sort = BuilderPathDecoration.Sort(
                                member = memberOptions.firstOrNull()?.id,
                                descending = false,
                            ),
                        ),
                    )
                },
            )
        }
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = LongExpressionDimens.STEPS_GAP),
    ) {
        StepLabel(text = "order by")
        if (memberOptions.isNotEmpty()) {
            DropdownSelector(
                label = "Order by",
                selected = ordering.member.orEmpty(),
                options = memberOptions.map { member -> member.id },
                onSelected = { member ->
                    onStepChanged(step.withSort(sort = ordering.copy(member = member)))
                },
                modifier = Modifier.weight(weight = 1f),
            )
        } else {
            // A string_set declares no members; ordering it by its own values is why the drawer opens.
            Text(
                text = "own values",
                style = WorkbenchType.input,
                color = TextSecondary,
                modifier = Modifier.weight(weight = 1f),
            )
        }
        DropdownSelector(
            label = "Sort direction",
            selected = if (ordering.descending) "descending" else "ascending",
            options = listOf("ascending", "descending"),
            onSelected = { choice ->
                onStepChanged(step.withSort(sort = ordering.copy(descending = choice == "descending")))
            },
            modifier = Modifier.weight(weight = 1f),
        )
        TinyButton(
            text = "Remove ordering",
            icon = WorkbenchIcons.Close,
            muted = true,
            onClick = { onStepChanged(step.withSort(sort = null)) },
        )
    }
}

/** How many elements to keep, and from which end — what `take` / `takeLast` generate. */
@Suppress("FunctionNaming")
@Composable
private fun StepBound(
    step: BuilderPathStep,
    onStepChanged: (BuilderPathStep) -> Unit,
) {
    val bound = step.slice
    if (bound == null) {
        InspectorActions {
            TinyButton(
                text = "+ first / last n",
                onClick = {
                    onStepChanged(
                        step.withSlice(slice = BuilderPathDecoration.Slice(fromEnd = false, count = "10")),
                    )
                },
            )
        }
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = LongExpressionDimens.STEPS_GAP),
    ) {
        StepLabel(text = "keep")
        DropdownSelector(
            label = "Keep first or last",
            selected = if (bound.fromEnd) "last" else "first",
            options = listOf("first", "last"),
            onSelected = { choice ->
                onStepChanged(step.withSlice(slice = bound.copy(fromEnd = choice == "last")))
            },
            modifier = Modifier.weight(weight = 1f),
        )
        PlainTextField(
            value = bound.count,
            placeholder = "10",
            onValueChange = { count -> onStepChanged(step.withSlice(slice = bound.copy(count = count))) },
            modifier = Modifier.weight(weight = 1f),
        )
        TinyButton(
            text = "Remove first / last n",
            icon = WorkbenchIcons.Close,
            muted = true,
            onClick = { onStepChanged(step.withSlice(slice = null)) },
        )
    }
}

/**
 * Filter first, or keep first — stated as a control, because the order *is* the meaning.
 *
 * `take(orders, 3)[paid == true]` selects paid orders among the first three;
 * `take(orders[paid == true], 3)` selects the first three paid orders. Those are different questions,
 * and the old drawer answered whichever one the row's position happened to imply.
 */
@Suppress("FunctionNaming")
@Composable
private fun StepOrderOfOperations(
    step: BuilderPathStep,
    onStepChanged: (BuilderPathStep) -> Unit,
) {
    val bound = step.slice ?: return
    if (step.filters.isEmpty()) {
        return
    }
    val filterFirst = step.decorations.indexOfFirst { it is BuilderPathDecoration.Filter } <
        step.decorations.indexOfFirst { it is BuilderPathDecoration.Slice }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = LongExpressionDimens.STEPS_GAP),
    ) {
        StepLabel(text = "order")
        DropdownSelector(
            label = "Order of filter and keep",
            selected = if (filterFirst) "filter, then keep" else "keep, then filter",
            options = listOf("filter, then keep", "keep, then filter"),
            onSelected = { choice ->
                onStepChanged(reorderDecorations(step = step, filterFirst = choice == "filter, then keep"))
            },
            modifier = Modifier.weight(weight = 1f),
        )
    }
    InspectorNote(
        text = if (filterFirst) {
            "\"the ${if (bound.fromEnd) "last" else "first"} ${bound.count} that match\" — ${
                OperandText.pathToDsl(path = listOf(step))
            }"
        } else {
            "\"among the ${if (bound.fromEnd) "last" else "first"} ${bound.count}, the ones that match\" — ${
                OperandText.pathToDsl(path = listOf(step))
            }"
        },
    )
}

/** Rebuilds a step's decorations so the filters sit before or after the bound, as asked. */
private fun reorderDecorations(step: BuilderPathStep, filterFirst: Boolean): BuilderPathStep {
    val filters = step.decorations.filterIsInstance<BuilderPathDecoration.Filter>()
    val sorts = step.decorations.filterIsInstance<BuilderPathDecoration.Sort>()
    val slices = step.decorations.filterIsInstance<BuilderPathDecoration.Slice>()
    // A join starts the path and an orEmpty covers the path written before this step's filters: both stay first.
    val orEmpty = step.decorations.filter { decoration ->
        decoration is BuilderPathDecoration.Join || decoration is BuilderPathDecoration.OrEmpty
    }
    // Ordering stays before the bound either way: sorting then keeping three gives the three largest,
    // where keeping three first puts an arbitrary three in order.
    val rebuilt = if (filterFirst) {
        orEmpty + filters + sorts + slices
    } else {
        orEmpty + sorts + slices + filters
    }
    return step.copy(decorations = rebuilt)
}

/** The label column of a step's row (C-21 steps panel). */
@Suppress("FunctionNaming")
@Composable
private fun StepLabel(text: String) {
    Text(
        text = text,
        style = WorkbenchType.small,
        color = TextSecondary,
        modifier = Modifier.width(width = LongExpressionDimens.STEPS_LABEL_WIDTH),
    )
}

/**
 * The parts of a filter with `and`/`or`/`not` — the drawer a compound `[...]` opens into. Each part has its
 * join, its NOT and its text, which opens the part's own filter editor; a group is bracketed by the rows' rail.
 * The meaning line reads the joins the way the parser does (`and` before `or`), so what it says is what runs.
 */
@Suppress("FunctionNaming")
@Composable
internal fun FilterPartsEditor(
    filter: BuilderFilter,
    write: (BuilderFilter) -> Unit,
    onEdited: () -> Unit,
    onDrill: (List<SelectionStep>) -> Unit,
) {
    var refusal by remember(filter) { mutableStateOf<String?>(null) }
    val edit = FilterPartEditing(
        filter = filter,
        update = { value ->
            write(value)
            onEdited()
        },
        refuse = { reason -> refusal = reason },
        onDrill = onDrill,
    )
    DslEcho(text = "[ ${OperandText.filterToDsl(filter = filter)} ]")
    val top = MutableConditionNode.Group(id = "", nodes = filter.parts.map { part -> part.toMutable() })
    InspectorNote(text = groupMeaning(group = top, number = ""))
    FilterParts(nodes = filter.parts, steps = emptyList(), number = "", edit = edit)
    refusal?.let { reason -> InspectorNote(text = reason, warning = true) }
    AddFilterPart(filter = filter, update = edit.update)
}

/** "+ and" / "+ or": one more comparison in the same `[...]`. */
@Suppress("FunctionNaming")
@Composable
internal fun AddFilterPart(filter: BuilderFilter, update: (BuilderFilter) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(space = LongExpressionDimens.STEPS_GAP)) {
        listOf("and", "or").forEach { join ->
            TinyButton(
                text = "+ $join",
                onClick = { update(FilterPartEdits.addPart(filter = filter, join = join)) },
                modifier = Modifier.semantics { contentDescription = "Add a part to the filter, joined by $join" },
            )
        }
    }
}

/** What a part's controls do, handed down the tree once. */
private class FilterPartEditing(
    val filter: BuilderFilter,
    val update: (BuilderFilter) -> Unit,
    val refuse: (String) -> Unit,
    val onDrill: (List<SelectionStep>) -> Unit,
)

@Suppress("FunctionNaming")
@Composable
private fun FilterParts(
    nodes: List<BuilderConditionNode>,
    steps: List<SelectionStep>,
    number: String,
    edit: FilterPartEditing,
) {
    nodes.forEachIndexed { index, node ->
        val partSteps = steps + SelectionStep.Part(index = index)
        val partNumber = if (number.isEmpty()) "${index + 1}" else "$number.${index + 1}"
        FilterPartRow(node = node, isFirst = index == 0, partNumber = partNumber, partSteps = partSteps, edit = edit)
        if (node is BuilderConditionNode.Group) {
            Column(modifier = Modifier.groupRail()) {
                FilterParts(nodes = node.nodes, steps = partSteps, number = partNumber, edit = edit)
            }
        }
    }
}

/** One part's line: its join, its NOT, its number, its text (or a group's meaning), Ungroup and ×. */
@Suppress("FunctionNaming")
@Composable
private fun FilterPartRow(
    node: BuilderConditionNode,
    isFirst: Boolean,
    partNumber: String,
    partSteps: List<SelectionStep>,
    edit: FilterPartEditing,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = LongExpressionDimens.STEPS_GAP),
    ) {
        FilterPartSwitches(node = node, isFirst = isFirst, partNumber = partNumber, edit = edit)
        Text(
            text = partNumber,
            modifier = Modifier.width(width = LongExpressionDimens.FILTER_NUMBER_WIDTH),
            style = WorkbenchType.small,
            color = TextSecondary,
            softWrap = false,
        )
        Column(modifier = Modifier.weight(weight = 1f)) {
            when (node) {
                is BuilderConditionNode.Group -> Text(
                    text = groupMeaning(
                        group = node.toMutable() as MutableConditionNode.Group,
                        number = partNumber,
                    ),
                    style = WorkbenchType.small,
                    color = TextSecondary,
                )

                is BuilderConditionNode.Comparison -> InspectorLine(
                    text = OperandText.filterToDsl(filter = node.asFilter()),
                    selected = false,
                    onClick = { edit.onDrill(partSteps) },
                )

                is BuilderConditionNode.Condition -> Unit
            }
        }
        if (node is BuilderConditionNode.Group) {
            TinyButton(
                text = "Ungroup",
                onClick = {
                    FilterPartEdits.ungroup(filter = edit.filter, id = node.nodeId, write = edit.update)
                        ?.let(edit.refuse)
                },
                modifier = Modifier.semantics { contentDescription = "Ungroup part $partNumber" },
            )
        }
        TinyButton(
            text = "Remove part $partNumber",
            icon = WorkbenchIcons.Close,
            muted = true,
            onClick = { edit.update(FilterPartEdits.removePart(filter = edit.filter, id = node.nodeId)) },
        )
    }
}

/** A part's join and NOT, each in a fixed-width slot so the parts' columns line up. */
@Suppress("FunctionNaming")
@Composable
private fun FilterPartSwitches(
    node: BuilderConditionNode,
    isFirst: Boolean,
    partNumber: String,
    edit: FilterPartEditing,
) {
    Box(modifier = Modifier.width(width = LongExpressionDimens.FILTER_JOIN_WIDTH)) {
        if (!isFirst) {
            val join = node.joinToPrevious.ifBlank { "and" }
            val other = if (join == "or") "AND" else "OR"
            JoinButton(
                join = join,
                onToggle = { edit.update(FilterPartEdits.toggleJoin(filter = edit.filter, id = node.nodeId)) },
                description = "Join of part $partNumber: ${join.uppercase()}, switch to $other",
            )
        }
    }
    Box(modifier = Modifier.width(width = LongExpressionDimens.FILTER_NOT_WIDTH)) {
        ToggleButton(
            label = "NOT",
            checked = node.negated,
            onCheckedChange = {
                edit.update(FilterPartEdits.toggleNot(filter = edit.filter, id = node.nodeId))
            },
            description = "NOT on part $partNumber",
        )
    }
}
