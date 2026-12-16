package ui.builder.components.row

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import ui.BgSurface
import ui.BorderColor
import ui.PrimaryBlue
import ui.TextPrimary
import ui.TextSecondary
import ui.components.text.rememberTextFieldStateOf
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens

/**
 * C-03 single-line input: `BgSurface`, 1 dp border, the control padding and radius, `WorkbenchType.input`.
 *
 * Focus draws the 2 dp `PrimaryBlue` ring on every focus, not only the keyboard's: a browser shows
 * `:focus-visible` on a text input clicked with the mouse too. [readOnly] keeps the text at full contrast and
 * selectable; only a disabled field fades to `DISABLED_ALPHA`.
 */
@Composable
fun PlainTextField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** True for a file the visual editor will not rewrite — see `SchemaEditorState.isReadOnly`. */
    readOnly: Boolean = false,
    /** `BgSurface`; the navigator's search field sits on `Bg`. */
    background: Color = BgSurface,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(size = ControlDimens.CONTROL_RADIUS)
    val state = rememberTextFieldStateOf(value = value, onValueChange = onValueChange)
    BasicTextField(
        state = state,
        enabled = enabled,
        readOnly = readOnly,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = WorkbenchType.input.copy(color = TextPrimary),
        cursorBrush = SolidColor(value = PrimaryBlue),
        interactionSource = interaction,
        modifier = modifier
            .alpha(alpha = if (enabled) 1f else ControlDimens.DISABLED_ALPHA)
            .background(color = background, shape = shape)
            .border(
                width = if (focused) ControlDimens.FOCUS_RING else ControlDimens.BORDER,
                color = if (focused) PrimaryBlue else BorderColor,
                shape = shape,
            )
            // CSS sizes are border-box: the padding carries the 1 dp border, so focus never moves the text.
            .padding(
                horizontal = ControlDimens.CONTROL_PADDING_H + ControlDimens.BORDER,
                vertical = ControlDimens.CONTROL_PADDING_V + ControlDimens.BORDER,
            ),
        decorator = { innerTextField ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (state.text.isEmpty()) {
                    Text(text = placeholder, style = WorkbenchType.input, color = TextSecondary, maxLines = 1)
                }
                innerTextField()
            }
        },
    )
}
