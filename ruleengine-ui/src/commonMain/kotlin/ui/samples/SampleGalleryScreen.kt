package ui.samples

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import ui.AccentCyan
import ui.AccentCyanSoft
import ui.AccentGreen
import ui.AccentGreenSoft
import ui.AccentOrange
import ui.AccentOrangeSoft
import ui.AccentPurple
import ui.AccentPurpleSoft
import ui.TextPrimary
import ui.TextSecondary
import ui.components.AccentTag
import ui.components.AccentTile
import ui.components.CanvasHeading
import ui.components.ConfirmDialog
import ui.components.InfoChip
import ui.components.PanelCard
import ui.components.SecondaryButton
import ui.components.TinyButton
import ui.components.icons.WorkbenchIcons
import ui.samples.model.SampleCategory
import ui.samples.model.SampleDescriptor
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.workbench.workspace.canvasPadding

/**
 * The Samples area (C-35): the bundled sample projects as cards, and a read-only look into one of them.
 *
 * Loading a sample replaces the schema, the actions and every rule, so it is always asked first and
 * Cancel leaves the editor exactly as it was. Browsing never touches the editor.
 */
@Composable
fun SampleGalleryScreen(
    onSampleSelected: (SampleDescriptor) -> Unit,
    onReturnToWorkspace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingDescriptor by remember { mutableStateOf<SampleDescriptor?>(value = null) }
    var browsedDescriptor by remember { mutableStateOf<SampleDescriptor?>(value = null) }

    val browsed = browsedDescriptor
    if (browsed == null) {
        SampleCards(
            onLoad = { descriptor -> pendingDescriptor = descriptor },
            onBrowse = { descriptor -> browsedDescriptor = descriptor },
            modifier = modifier,
        )
    } else {
        SampleBrowseView(
            descriptor = browsed,
            onBack = { browsedDescriptor = null },
            onReturnToWorkspace = onReturnToWorkspace,
            modifier = modifier,
        )
    }

    pendingDescriptor?.let { descriptor ->
        ConfirmDialog(
            title = "Load \"${descriptor.name}\"?",
            message = "This replaces your current schema, actions and rules, including edits you have not saved.",
            confirmLabel = "Load Sample",
            onConfirm = {
                pendingDescriptor = null
                onSampleSelected(descriptor)
            },
            onDismiss = { pendingDescriptor = null },
        )
    }
}

@Composable
private fun SampleCards(
    onLoad: (SampleDescriptor) -> Unit,
    onBrowse: (SampleDescriptor) -> Unit,
    modifier: Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = CanvasDimens.CARDS_MIN_WIDTH),
        contentPadding = canvasPadding(),
        verticalArrangement = Arrangement.spacedBy(space = CanvasDimens.CARDS_GAP),
        horizontalArrangement = Arrangement.spacedBy(space = CanvasDimens.CARDS_GAP),
        modifier = modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(currentLineSpan = maxLineSpan) }) {
            Column {
                CanvasHeading(
                    title = "Sample projects",
                    summary = "Browse the bundled files without touching your edits, or load a sample " +
                        "to replace the project in the editor.",
                )
            }
        }
        items(SampleRegistry.all) { descriptor ->
            SampleCard(
                descriptor = descriptor,
                onLoad = { onLoad(descriptor) },
                onBrowse = { onBrowse(descriptor) },
            )
        }
    }
}

@Composable
private fun SampleCard(
    descriptor: SampleDescriptor,
    onLoad: () -> Unit,
    onBrowse: () -> Unit,
) {
    PanelCard(
        padded = true,
        accent = descriptor.category.colors().first,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(space = ControlDimens.COL_GAP)) {
            SampleCardHeader(descriptor = descriptor)
            // Fixed line counts give every card the same height, so the grid reads as rows, not a scatter.
            Text(
                text = descriptor.name,
                style = WorkbenchType.h2,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = descriptor.description,
                style = WorkbenchType.body,
                color = TextSecondary,
                minLines = DESCRIPTION_LINES,
                maxLines = DESCRIPTION_LINES,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(height = ControlDimens.CONTROL_GAP))
            Row(
                horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TinyButton(
                    text = "Browse files →",
                    onClick = onBrowse,
                    modifier = Modifier.semantics { contentDescription = "Browse files of ${descriptor.name}" },
                )
                SecondaryButton(
                    text = "Load Sample",
                    onClick = onLoad,
                    modifier = Modifier.semantics { contentDescription = "Load Sample ${descriptor.name}" },
                )
            }
        }
    }
}

@Composable
private fun SampleCardHeader(descriptor: SampleDescriptor) {
    val (accent, accentSoft) = descriptor.category.colors()
    Row(
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AccentTile(icon = WorkbenchIcons.Samples, color = accent, soft = accentSoft)
        AccentTag(text = descriptor.category.label, color = accent, soft = accentSoft)
        Spacer(modifier = Modifier.weight(weight = 1f))
        InfoChip(label = ruleFilesLabel(count = descriptor.ruleCount))
    }
}

/** Accent and its soft background per category: the colour tells the cards apart at a glance; the label says it. */
internal fun SampleCategory.colors(): Pair<Color, Color> {
    return when (this) {
        SampleCategory.FINANCE -> AccentGreen to AccentGreenSoft
        SampleCategory.COMPLIANCE, SampleCategory.SECURITY -> AccentPurple to AccentPurpleSoft
        SampleCategory.LOGGING, SampleCategory.SUPPORT -> AccentOrange to AccentOrangeSoft
        SampleCategory.ECOMMERCE, SampleCategory.LOGISTICS -> AccentCyan to AccentCyanSoft
    }
}

private const val DESCRIPTION_LINES = 3

private fun ruleFilesLabel(count: Int): String {
    return if (count == 1) "1 rule file" else "$count rule files"
}
