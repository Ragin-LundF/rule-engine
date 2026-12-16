package ui.samples

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import ui.TextPrimary
import ui.builder.components.dropdown.DropdownSelector
import ui.components.AccentTile
import ui.components.PanelCard
import ui.components.PrimaryButton
import ui.components.TinyButton
import ui.components.icons.WorkbenchIcons
import ui.samples.model.LoadedSample
import ui.samples.model.SampleDescriptor
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.workbench.workspace.canvasPadding

/** C-35 browse view: one file of a sample at a time, read only, so a look never replaces the editor's work. */
@Composable
internal fun SampleBrowseView(
    descriptor: SampleDescriptor,
    onBack: () -> Unit,
    onReturnToWorkspace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loaded by produceState<Result<LoadedSample>?>(initialValue = null, key1 = descriptor) {
        value = runCatching { loadSample(descriptor = descriptor) }
    }
    val files = loaded?.getOrNull()?.let(::sourceFilesOf).orEmpty()
    val placeholder = loaded?.exceptionOrNull()?.let { error -> "This sample could not be read: ${error.message}" }
        ?: "Loading…"
    var selectedName by remember(descriptor) { mutableStateOf(value = MANIFEST_FILE) }
    val shown = files.firstOrNull { (name, _) -> name == selectedName } ?: files.firstOrNull()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(state = rememberScrollState())
            .padding(paddingValues = canvasPadding()),
    ) {
        Column(
            modifier = Modifier.widthIn(max = CanvasDimens.CONTENT_MAX_WIDTH).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(space = ControlDimens.COL_GAP),
        ) {
            TinyButton(text = "← All samples", onClick = onBack)
            val (accent, accentSoft) = descriptor.category.colors()
            Row(
                horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AccentTile(icon = WorkbenchIcons.Samples, color = accent, soft = accentSoft)
                Text(
                    text = descriptor.name,
                    style = WorkbenchType.h1,
                    color = TextPrimary,
                    modifier = Modifier.semantics { heading() },
                )
            }
            DropdownSelector(
                selected = shown?.first.orEmpty(),
                options = files.map { (name, _) -> name },
                onSelected = { name -> selectedName = name },
                label = "Browse source, read only: ${shown?.first.orEmpty()}",
            )
            PanelCard(padded = true, modifier = Modifier.fillMaxWidth()) {
                SelectionContainer {
                    Text(
                        text = shown?.second ?: placeholder,
                        style = WorkbenchType.mono,
                        color = TextPrimary,
                        softWrap = false,
                        modifier = Modifier.horizontalScroll(state = rememberScrollState()),
                    )
                }
            }
            PrimaryButton(text = "Return to workspace", onClick = onReturnToWorkspace)
        }
    }
}

private fun sourceFilesOf(sample: LoadedSample): List<Pair<String, String>> {
    return listOf(
        MANIFEST_FILE to sample.manifestYaml,
        "schema.yaml" to sample.schemaYaml,
        "actions.yaml" to sample.actionsYaml,
    ) + sample.ruleFiles
}

private const val MANIFEST_FILE = "manifest.yaml"
