package ui.builder.outline

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import ui.Bg
import ui.BgElevated
import ui.BorderColor
import ui.TextPrimary
import ui.TextSecondary
import ui.builder.code.LocalCodeSupport
import ui.builder.model.BuilderLockKind
import ui.builder.model.mutable.BuilderEditorState
import ui.components.PrimaryButton
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens

/**
 * What a canvas shows instead of a rule it cannot edit (C-18, fallback F2): the reason, a way to Code, and the
 * rule's whole block as written, coloured like the Code tab — so a locked rule never shows nothing. When the
 * block cannot be found in the open file, the reason and the way out stay.
 */
@Suppress("FunctionNaming")
@Composable
internal fun LockedRuleView(state: BuilderEditorState) {
    if (state.lockKind == BuilderLockKind.NO_RULE_SELECTED) {
        Text(text = "Select a rule to edit it here.", style = WorkbenchType.body, color = TextSecondary)
        return
    }
    val support = LocalCodeSupport.current
    val reason = state.lockReason
    val block = support.ruleBlock(state.ruleId)
    val boxShape = RoundedCornerShape(size = CanvasDimens.BOX_RADIUS)
    val codeShape = RoundedCornerShape(size = ControlDimens.CONTROL_RADIUS)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape = boxShape)
            .background(color = BgElevated)
            .border(width = ControlDimens.BORDER, color = BorderColor, shape = boxShape)
            .padding(all = ControlDimens.PAD),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.COL_GAP),
    ) {
        Text(text = "Read-only in Visual", style = WorkbenchType.h2, color = TextPrimary)
        Text(text = reason, style = WorkbenchType.body, color = TextSecondary)
        PrimaryButton(text = "Open Code", onClick = support.openCode)
        block?.let { text ->
            SelectionContainer {
                Text(
                    text = support.highlight(text),
                    style = WorkbenchType.mono,
                    color = TextPrimary,
                    softWrap = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape = codeShape)
                        .background(color = Bg)
                        .horizontalScroll(state = rememberScrollState())
                        .padding(
                            horizontal = ControlDimens.CONTROL_PADDING_H,
                            vertical = ControlDimens.CONTROL_PADDING_V,
                        ),
                )
            }
        }
    }
}
