package ui.builder.outline

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import ui.TextPrimary
import ui.TextSecondary
import ui.builder.keyed.ExpressionShapes
import ui.builder.model.mutable.BuilderEditorState
import ui.components.StatusBadge
import ui.components.TinyButton
import ui.components.header.model.BadgeTone
import ui.components.icons.WorkbenchIcons
import ui.theme.LocalWindowSize
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.LongExpressionDimens
import ui.theme.dimens.ResponsiveDimens

/**
 * C-11: the rule id as h1, the edit icon that opens [RenameRuleDialog], the rule's place in the run
 * ("NN of M", from [ruleIds] in run order), then the description as the summary paragraph.
 *
 * The dialog sits in its own window layer, so the edit icon keeps the window's focus and has it again once
 * the dialog closes.
 */
@Composable
internal fun RuleHeading(
    state: BuilderEditorState,
    ruleIds: List<String>,
    /** Returns why the edit was refused (the dialog stays open and shows it), or null once applied. */
    onRename: (newId: String, newDescription: String) -> String?,
) {
    // Nothing to name: the locked note underneath says "Select a rule to edit it here."
    if (state.ruleId.isBlank()) return
    var editing by remember { mutableStateOf(value = false) }
    val (summaryTop, summaryBottom) = summaryMargins(state = state)

    Column(modifier = Modifier.fillMaxWidth().padding(bottom = summaryBottom)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
        ) {
            // Inner row weighted, so the position keeps its room and a long id wraps before the icon moves.
            Row(
                modifier = Modifier.weight(weight = 1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
            ) {
                Text(
                    text = state.ruleId,
                    style = WorkbenchType.h1,
                    color = TextPrimary,
                    modifier = Modifier.weight(weight = 1f, fill = false).semantics { heading() },
                )
                TinyButton(
                    text = EDIT_RULE_LABEL,
                    onClick = { editing = true },
                    icon = WorkbenchIcons.Edit,
                    muted = true,
                )
                if (state.isLocked) {
                    StatusBadge(label = "Code only", tone = BadgeTone.WARNING)
                }
            }
            positionText(ruleId = state.ruleId, ruleIds = ruleIds)?.let { position ->
                Text(text = position, style = WorkbenchType.small, color = TextSecondary)
            }
        }
        if (state.description.isNotBlank()) {
            Text(
                text = state.description,
                style = WorkbenchType.body,
                color = TextSecondary,
                modifier = Modifier.padding(top = summaryTop),
            )
        }
    }

    if (editing) {
        RenameRuleDialog(
            ruleId = state.ruleId,
            description = state.description,
            descriptionEditable = !state.isLocked,
            takenIds = ruleIds,
            onApply = { newId, newDescription ->
                onRename(newId, newDescription).also { refusal -> if (refusal == null) editing = false }
            },
            onDismiss = { editing = false },
        )
    }
}

/** "NN of M", or null while the rule is not in the run yet (added, not yet re-parsed). */
private fun positionText(ruleId: String, ruleIds: List<String>): String? {
    val index = ruleIds.indexOf(element = ruleId)
    if (index < 0) return null
    return "${(index + 1).toString().padStart(length = 2, padChar = '0')} of ${ruleIds.size}"
}

internal const val EDIT_RULE_LABEL = "Edit rule name and description"

/** The summary's top and bottom margin: `.monthly .summary` keeps a long expression's heading tight. */
@Composable
private fun summaryMargins(state: BuilderEditorState): Pair<Dp, Dp> {
    if (!ExpressionShapes.hasKeyedSum(nodes = state.conditionNodes)) {
        return CanvasDimens.SUMMARY_MARGIN_TOP to CanvasDimens.SUMMARY_MARGIN_BOTTOM
    }
    val top = if (ResponsiveDimens.isShort(window = LocalWindowSize.current)) {
        LongExpressionDimens.SHORT_SUMMARY_MARGIN_TOP
    } else {
        CanvasDimens.SUMMARY_MARGIN_TOP
    }
    return top to LongExpressionDimens.LONG_SUMMARY_MARGIN_BOTTOM
}
