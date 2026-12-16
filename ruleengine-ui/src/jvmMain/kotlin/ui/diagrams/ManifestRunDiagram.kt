package ui.diagrams

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ui.BgSurface
import ui.PrimaryBlue
import ui.PrimaryGlow
import ui.TextPrimary
import ui.TextSecondary
import ui.builder.model.BuilderRule
import ui.components.Cap
import ui.components.InfoChip
import ui.components.header.model.BadgeTone
import ui.components.icons.WorkbenchIcon
import ui.components.icons.WorkbenchIcons
import ui.components.text.SeparatorWrappedText
import ui.components.tonePair
import ui.diagrams.model.DiagramData
import ui.diagrams.model.RunFileModel
import ui.diagrams.model.RunModel
import ui.diagrams.model.RunStepModel
import ui.diagrams.model.message
import ui.diagrams.render.DiagramConditionLine
import ui.diagrams.render.DiagramPlaceholderContent
import ui.diagrams.render.diagramLink
import ui.diagrams.render.ruleNumber
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.DiagramDimens
import ui.util.Plurals
import ui.workbench.rules.conditionLines
import ui.workbench.rules.model.TableBranch
import ui.workbench.rules.outcomes

/**
 * C-30: a manifest entry as the one run the engine makes of it.
 *
 * `RuleEngineBuilder` joins every rule file of an entry into one ordered list, so the files are only captions on
 * a single spine and the number on each rule counts across them. [chosenRuleId] is the rule open in the editor.
 */
@Composable
internal fun ManifestRunDiagram(data: DiagramData, chosenRuleId: String? = null) {
    if (data.entryId == null) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(all = DiagramDimens.STAGE_PADDING),
            contentAlignment = Alignment.Center,
        ) {
            DiagramPlaceholderContent(
                headline = "No manifest entry loaded",
                hint = "Load a manifest to see the whole entry in run order",
            )
        }
        return
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        RunHead(data = data)
        Spine(run = data.run, chosenRuleId = chosenRuleId, openFile = data.openFile)
        ResultHead()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RunHead(data: DiagramData) {
    val run = data.run
    val ruleCount = run.files.sumOf { file -> file.steps.size }
    HeadBox {
        Cap(text = "Manifest entry")
        Text(
            text = data.entryId ?: "(no entry selected)",
            style = WorkbenchType.nodeTitle,
            color = LabelRule,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
            verticalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP),
        ) {
            data.schemaPath?.let { path -> InfoChip(label = path) }
            data.actionsPath?.let { path -> InfoChip(label = path) }
            if (run.caption == null) {
                InfoChip(label = "${run.files.size} file${Plurals.suffix(count = run.files.size)}")
            }
            InfoChip(label = "$ruleCount rule${Plurals.suffix(count = ruleCount)}")
        }
        run.caption?.let { caption -> Text(text = caption, style = WorkbenchType.small, color = TextSecondary) }
        if (run.engineWouldRefuse) {
            Text(
                text = "⚠ The engine would refuse this entry: a file does not parse or is missing.",
                style = WorkbenchType.small,
                color = TextSecondary,
            )
        }
    }
}

@Composable
private fun ResultHead() {
    HeadBox {
        Text(text = "Evaluation result", style = WorkbenchType.h3, color = TextPrimary)
        Text(
            text = "Actions, variables and trace in run order. A stop skips all remaining rules.",
            style = WorkbenchType.small,
            color = TextSecondary,
        )
    }
}

@Composable
private fun HeadBox(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(size = DiagramDimens.TREE_HEAD_RADIUS)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape = shape)
            .background(color = NodeBgRule)
            .border(width = ControlDimens.BORDER, color = BorderRule, shape = shape)
            .padding(horizontal = DiagramDimens.TREE_HEAD_PADDING_H, vertical = DiagramDimens.TREE_HEAD_PADDING_V),
        verticalArrangement = Arrangement.spacedBy(space = DiagramDimens.TREE_HEAD_GAP),
    ) {
        content()
    }
}

/** One rail behind every file and rule: a rail per file would say the files were separate runs. */
@Composable
private fun Spine(run: RunModel, chosenRuleId: String?, openFile: String?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = DiagramDimens.SPINE_MARGIN_START)
            .drawBehind {
                val x = DiagramDimens.SPINE_RAIL.toPx() / 2
                drawLine(
                    color = LineColor,
                    start = Offset(x = x, y = 0f),
                    end = Offset(x = x, y = size.height),
                    strokeWidth = DiagramDimens.SPINE_RAIL.toPx(),
                )
            }
            .padding(
                start = DiagramDimens.SPINE_RAIL + DiagramDimens.SPINE_PADDING_START,
                top = DiagramDimens.SPINE_PADDING_TOP,
                bottom = DiagramDimens.SPINE_PADDING_BOTTOM,
            ),
    ) {
        run.files.forEach { file ->
            FileLabel(file = file)
            file.steps.forEach { step ->
                val chosen = step.ruleId() == chosenRuleId && (openFile == null || file.path == openFile)
                RunNode(step = step, file = file.path, chosen = chosen)
            }
        }
    }
}

@Composable
private fun FileLabel(file: RunFileModel) {
    val problem = file.status.message()
    file.path?.let { path -> FilePath(path = path, count = file.steps.size, problem = problem) }
    problem?.let { message ->
        Text(
            text = "⚠ $message",
            style = WorkbenchType.small,
            color = TextSecondary,
            modifier = Modifier.padding(top = DiagramDimens.FILE_LABEL_MARGIN_TOP),
        )
    }
}

@Composable
private fun FilePath(path: String, count: Int, problem: String?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = DiagramDimens.FILE_LABEL_MARGIN_TOP, bottom = DiagramDimens.FILE_LABEL_MARGIN_BOTTOM)
            .semantics(mergeDescendants = true) {
                contentDescription =
                    "File $path, $count rule${Plurals.suffix(count = count)}${problem?.let { ", $it" }.orEmpty()}"
            },
        horizontalArrangement = Arrangement.spacedBy(space = DiagramDimens.FILE_LABEL_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WorkbenchIcon(icon = WorkbenchIcons.File, contentDescription = null, tint = TextSecondary)
        SeparatorWrappedText(
            text = path,
            style = WorkbenchType.mono,
            color = TextSecondary,
            modifier = Modifier.weight(weight = 1f, fill = false),
        )
        InfoChip(label = "$count rule${Plurals.suffix(count = count)}")
    }
}

@Composable
private fun RunNode(step: RunStepModel, file: String?, chosen: Boolean) {
    val number = ruleNumber(number = step.number)
    val state = if (chosen) ", selected" else ""
    Box(modifier = Modifier.fillMaxWidth().padding(vertical = DiagramDimens.RUN_NODE_MARGIN_V)) {
        RunCard(
            step = step,
            chosen = chosen,
            description = "Rule $number ${step.ruleId()}${file?.let { ", $it" }.orEmpty()}$state",
        )
        Box(
            modifier = Modifier
                .offset(x = DiagramDimens.ORD_OFFSET_X, y = DiagramDimens.ORD_OFFSET_Y)
                .size(size = DiagramDimens.ORD_SIZE)
                .background(color = BgSurface, shape = CircleShape)
                .border(width = ControlDimens.BORDER, color = LineColor, shape = CircleShape)
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            Text(text = number, style = WorkbenchType.ord, color = TextPrimary)
        }
    }
}

@Composable
private fun RunCard(step: RunStepModel, chosen: Boolean, description: String) {
    val shape = RoundedCornerShape(size = ControlDimens.CONTROL_RADIUS)
    val border = if (chosen) {
        ControlDimens.BORDER + DiagramDimens.SELECTED_NODE_RING to PrimaryBlue
    } else {
        ControlDimens.BORDER to BorderCondition
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape = shape)
            .background(color = if (chosen) PrimaryGlow else NodeBgCondition)
            .diagramLink(shape = shape, description = description, onClick = null)
            .border(width = border.first, color = border.second, shape = shape)
            .padding(horizontal = DiagramDimens.RUN_CARD_PADDING_H, vertical = DiagramDimens.RUN_CARD_PADDING_V),
        verticalArrangement = Arrangement.spacedBy(space = DiagramDimens.RUN_CARD_GAP),
    ) {
        Text(text = step.ruleId(), style = WorkbenchType.nodeTitle, color = LabelRule)
        when (val rule = step.rule) {
            is BuilderRule.Supported -> SupportedBody(rule = rule)
            is BuilderRule.Unsupported ->
                Text(text = "⚠ ${rule.reason}", style = WorkbenchType.small, color = TextSecondary)
            BuilderRule.None -> Unit
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SupportedBody(rule: BuilderRule.Supported) {
    rule.conditionLines().forEach { line -> DiagramConditionLine(text = line.exact) }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP),
    ) {
        rule.outcomes().forEach { outcome ->
            outcome.lines.forEach { line -> OutputTag(branch = outcome.branch, line = line) }
        }
    }
}

/** An output of the rule; a branch other than Then is named in front of it, and `stop` is amber. */
@Composable
private fun OutputTag(branch: TableBranch, line: String) {
    val tone = if (line == STOP) BadgeTone.WARNING else branch.tone
    val (textColor, background) = tonePair(tone = tone)
    val text = if (branch == TableBranch.THEN) line else "${branch.label} · $line"
    SeparatorWrappedText(
        text = text,
        style = WorkbenchType.tag,
        color = textColor,
        modifier = Modifier
            .background(color = background, shape = RoundedCornerShape(size = ControlDimens.TAG_RADIUS))
            .padding(horizontal = ControlDimens.TAG_PADDING_H, vertical = ControlDimens.TAG_PADDING_V),
    )
}

private fun RunStepModel.ruleId(): String {
    return when (val rule = rule) {
        is BuilderRule.Supported -> rule.id
        is BuilderRule.Unsupported -> rule.id
        BuilderRule.None -> ""
    }
}

private const val STOP = "stop"
