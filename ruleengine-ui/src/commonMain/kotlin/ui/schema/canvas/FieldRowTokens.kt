package ui.schema.canvas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import ruleengine.core.domain.dto.field.isStructure
import ui.AccentCyan
import ui.AccentOrange
import ui.AccentPurple
import ui.TextMuted
import ui.TextSecondary
import ui.components.InfoChip
import ui.components.StatusBadge
import ui.components.header.model.BadgeTone
import ui.schema.SchemaIssues
import ui.schema.model.EditableField
import ui.schema.yamlValue
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens

/**
 * One schema field, as two lines: the name and its type, then what the file says about it.
 *
 * Nothing here is an editing control: the row is read, and the Inspector writes. The first line is the
 * path (`mono`, strong), the alias a rule may use instead, the declared type as a tag. The second is
 * the `small` line: format, missing policy, the normalizer **chain in order** and the operators.
 *
 * The first line centres its items on the line: a text and a tag of different sizes then share one
 * visual middle instead of hanging from the top edge.
 */
@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionNaming")
@Composable
internal fun FieldTokens(field: EditableField) {
    Column(verticalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
            verticalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Token(text = field.path.ifBlank { "…" }, color = AccentCyan)
            if (field.alias.isNotBlank()) {
                Text(text = "as", style = WorkbenchType.small, color = TextMuted, maxLines = 1, softWrap = false)
                Token(text = field.alias, color = AccentPurple)
            }
            InfoChip(label = field.type.yamlValue)
            if (field.type.isStructure) {
                StatusBadge(label = memberLabel(count = field.fields.size), tone = BadgeTone.INFO)
            }
        }
        CarriedLine(field = field)
    }
}

internal fun memberLabel(count: Int): String {
    return if (count == 1) "1 member" else "$count members"
}

/** What the field carries, read far more often than it is changed, so it is the quiet `small` line. */
@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionNaming")
@Composable
private fun CarriedLine(field: EditableField) {
    val stray = SchemaIssues.strayOperators(field = field)
    val allowed = field.operators.filterNot { operator -> operator in stray }
    val carried = buildList {
        if (field.format.isNotBlank()) add("fmt ${field.format}")
        if (field.missingAsEmpty) add("missing: empty")
        // Joined with arrows because the order *is* the meaning: the engine applies the chain left to
        // right, and a comma would read as a set.
        if (field.normalizers.isNotEmpty()) add(field.normalizers.joinToString(separator = " → "))
        if (allowed.isNotEmpty()) add(allowed.joinToString(separator = " · "))
    }
    if (carried.isEmpty() && stray.isEmpty()) {
        return
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP),
    ) {
        carried.forEach { text -> Crumb(text = text, color = TextSecondary) }
        stray.forEach { operator -> Crumb(text = "$operator ⚠", color = AccentOrange, bold = true) }
    }
}

/** A name in the file: the path, the alias. Monospace, because that is how the file spells it. */
@Suppress("FunctionNaming")
@Composable
private fun Token(text: String, color: Color) {
    Text(
        text = text,
        style = WorkbenchType.token,
        color = color,
        // Wraps as a unit or not at all: a name split across lines is how `integer` came out as
        // `inte` / `ger` once the Inspector was dragged wide enough to squeeze this column.
        maxLines = 1,
        softWrap = false,
    )
}

@Suppress("FunctionNaming")
@Composable
private fun Crumb(text: String, color: Color, bold: Boolean = false) {
    Text(
        text = text,
        style = if (bold) WorkbenchType.small.copy(fontWeight = FontWeight.SemiBold) else WorkbenchType.small,
        color = color,
        maxLines = 1,
        softWrap = false,
    )
}
