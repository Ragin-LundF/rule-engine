package ui.builder.keyed

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Divider
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import ui.AccentOrange
import ui.Bg
import ui.BgSurface
import ui.BorderColor
import ui.TextPrimary
import ui.TextSecondary
import ui.builder.components.dropdown.DropdownSelector
import ui.builder.components.row.PickBox
import ui.builder.components.row.PlainTextField
import ui.builder.inspector.InspectorField
import ui.builder.inspector.InspectorToggle
import ui.builder.model.BuilderOperand
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.keyed.KeyedSumView
import ui.builder.model.keyed.SourceCandidate
import ui.components.ConfirmDialog
import ui.theme.LocalWindowSize
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.LongExpressionDimens

/**
 * C-22: picks schema fields to add to the keyed sum [view] as new sources, found by their schema path, with the
 * filter and missing policy they start with in plain sight. Collections the sum already includes are not offered;
 * a field that may already hold others says so. [onAdd] gets the new sources in the order the list shows them.
 */
@Suppress("FunctionNaming")
@Composable
internal fun AddSourceDialog(
    view: KeyedSumView,
    fields: BuilderCatalog,
    onAdd: (List<BuilderOperand.FieldRef>) -> Unit,
    onDismiss: () -> Unit,
) {
    val candidates = remember(view, fields) { NewSources.candidates(view = view, fields = fields) }
    val picked = remember { mutableStateListOf<String>() }
    val defaultFilter = SourceSettings.filtersText(filters = NewSources.defaultFilters(view = view))
    var filter by remember { mutableStateOf(value = defaultFilter) }
    var missingAsEmpty by remember { mutableStateOf(NewSources.defaultMissingAsEmpty(view = view)) }
    val filterIndex = view.sources.firstOrNull()?.let { first ->
        SourceSettings.filteredStepIndex(view = view, size = first.field.path.size)
    }
    val filterChoices = filterIndex?.let { index -> SourceSettings.filterChoices(view = view, index = index) }
    val count = view.sources.size
    ConfirmDialog(
        title = "Add to the sum by ${view.key}",
        message = if (candidates.isEmpty()) {
            "Every compatible field is already in this sum. Remove a source to replace it."
        } else {
            "Choose fields to sum by ${view.key}. The $count collections already in this sum are not listed."
        },
        confirmLabel = addLabel(count = picked.size),
        confirmEnabled = picked.isNotEmpty(),
        onConfirm = {
            val filters = filterChoices?.get(filter).orEmpty()
            onAdd(
                candidates.filter { candidate -> candidate.name in picked }.map { candidate ->
                    NewSources.source(
                        view = view,
                        name = candidate.name,
                        filters = filters,
                        missingAsEmpty = missingAsEmpty,
                    )
                },
            )
        },
        onDismiss = onDismiss,
    ) {
        if (candidates.isNotEmpty()) {
            CandidatePicker(
                candidates = candidates,
                picked = picked,
                onToggle = { name -> if (!picked.remove(element = name)) picked += name },
            )
            NewSourceSettings(
                filterLabel = filterIndex?.let { index -> "Filter on ${view.sources.first().field.path[index].name}" },
                filter = filter,
                filterOptions = filterChoices?.keys?.toList().orEmpty(),
                onFilter = { text -> filter = text },
                showMissing = NewSources.hasMissingPolicy(view = view),
                missingAsEmpty = missingAsEmpty,
                onMissingAsEmpty = { checked -> missingAsEmpty = checked },
            )
        }
        // C-22 footer count. Its live region is for other platforms: Compose Desktop 1.12 ignores live regions, so
        // here nothing is announced; the add button's label ("Add 2 sources") carries the change too.
        Text(
            text = if (picked.isEmpty()) "$count in sum" else "$count → ${count + picked.size} in sum",
            style = WorkbenchType.small,
            color = TextSecondary,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/** The search field over the candidates' schema paths, and the capped, scrolling list of what it matches. */
@Suppress("FunctionNaming")
@Composable
private fun CandidatePicker(
    candidates: List<SourceCandidate>,
    picked: List<String>,
    onToggle: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val searchFocus = remember { FocusRequester() }
    // Opening focuses the search, as the prototype does; after a frame, because the dialog focuses its Close
    // button when it opens.
    LaunchedEffect(searchFocus) {
        withFrameNanos { }
        val _ = runCatching { searchFocus.requestFocus() }
    }
    val shown = candidates.filter { candidate -> candidate.path.contains(other = query.trim(), ignoreCase = true) }
    PlainTextField(
        value = query,
        placeholder = "Find a field",
        onValueChange = { text -> query = text },
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester = searchFocus)
            .semantics { contentDescription = "Find a field" },
    )
    val shape = RoundedCornerShape(size = LongExpressionDimens.PICKER_RADIUS)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = LocalWindowSize.current.height * LongExpressionDimens.PICKER_MAX_FRACTION)
            .clip(shape = shape)
            .background(color = BgSurface)
            .border(width = ControlDimens.BORDER, color = BorderColor, shape = shape)
            .verticalScroll(state = rememberScrollState()),
    ) {
        if (shown.isEmpty()) {
            Text(
                text = "No matching fields. Try another name.",
                style = WorkbenchType.body,
                color = TextSecondary,
                modifier = Modifier.padding(all = LongExpressionDimens.PICKER_EMPTY_PADDING),
            )
        }
        shown.forEachIndexed { index, candidate ->
            if (index > 0) Divider(color = BorderColor, thickness = ControlDimens.BORDER)
            CandidateOption(
                candidate = candidate,
                checked = candidate.name in picked,
                onToggle = { onToggle(candidate.name) },
            )
        }
    }
}

/** `.sourceOption`: the box, the schema path, and the double-counting warning where the name reads like a total. */
@Suppress("FunctionNaming")
@Composable
private fun CandidateOption(candidate: SourceCandidate, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(
            horizontal = LongExpressionDimens.PICKER_OPTION_PADDING_H,
            vertical = LongExpressionDimens.PICKER_OPTION_PADDING_V,
        ),
        horizontalArrangement = Arrangement.spacedBy(space = LongExpressionDimens.PICKER_OPTION_GAP),
        verticalAlignment = Alignment.Top,
    ) {
        PickBox(checked = checked, label = "Add ${candidate.path}", onToggle = onToggle)
        Column {
            Text(text = candidate.path, style = WorkbenchType.mono, color = TextPrimary)
            if (candidate.mayDoubleCount) {
                Text(
                    text = "May already include other sources. Adding it can count them twice.",
                    style = WorkbenchType.small,
                    color = AccentOrange,
                    modifier = Modifier.padding(top = LongExpressionDimens.PICKER_WARNING_PADDING_V),
                )
            }
        }
    }
}

/** "Settings for new sources" (`.pathSteps`): the filter and the missing policy every added source starts with. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun NewSourceSettings(
    filterLabel: String?,
    filter: String,
    filterOptions: List<String>,
    onFilter: (String) -> Unit,
    showMissing: Boolean,
    missingAsEmpty: Boolean,
    onMissingAsEmpty: (Boolean) -> Unit,
) {
    if (filterLabel == null && !showMissing) return
    val shape = RoundedCornerShape(size = LongExpressionDimens.STEPS_RADIUS)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape = shape)
            .background(color = Bg)
            .padding(all = LongExpressionDimens.STEPS_PADDING),
        verticalArrangement = Arrangement.spacedBy(space = LongExpressionDimens.STEPS_GAP),
    ) {
        Text(
            text = "Settings for new sources",
            style = WorkbenchType.body.merge(other = WorkbenchType.strong),
            color = TextPrimary,
        )
        filterLabel?.let { label ->
            InspectorField(label = label, modifier = Modifier) {
                DropdownSelector(selected = filter, options = filterOptions, label = "Filter", onSelected = onFilter)
            }
        }
        if (showMissing) {
            InspectorToggle(
                label = "Treat missing collections as empty",
                checked = missingAsEmpty,
                onCheckedChange = onMissingAsEmpty,
            )
        }
    }
}

private fun addLabel(count: Int): String {
    return when (count) {
        0 -> "Add to sum"
        1 -> "Add 1 source"
        else -> "Add $count sources"
    }
}
