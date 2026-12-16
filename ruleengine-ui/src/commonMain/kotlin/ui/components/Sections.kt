package ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Divider
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ui.BorderColor
import ui.TextSecondary
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens

/**
 * A section title label used as a header inside catalog panels: the prototype's `.cap` (11 px, uppercase,
 * letter-spaced, `--sub`).
 */
@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text.uppercase(),
        style = WorkbenchType.cap,
        color = TextSecondary,
        modifier = modifier.padding(bottom = ControlDimens.ROW_GAP),
    )
}

/**
 * A rule between two sections, with enough room around it to read as a break.
 *
 * The space is the larger half of what this does; the line only makes the break look deliberate rather
 * than like a gap someone forgot to close. Both are needed: at ordinary item spacing, two sections of
 * boxes read as one continuous list, which is the wrong reading whenever the sections answer different
 * questions — as the Builder's `when` and its outcomes do.
 *
 * The gap (`.gap`, 12 dp) is applied on top of whatever spacing the surrounding column already has, so the break
 * comes out at roughly three times any gap inside either section.
 */
@Composable
fun SectionDivider(modifier: Modifier = Modifier) {
    Divider(
        color = BorderColor,
        thickness = ControlDimens.BORDER,
        modifier = modifier.fillMaxWidth().padding(vertical = ControlDimens.BLOCK_GAP),
    )
}
