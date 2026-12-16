package ui.tester

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import ruleengine.core.domain.dto.ConditionVerdict
import ui.TextPrimary
import ui.TextSecondary
import ui.components.StatusBadge
import ui.components.header.model.BadgeTone
import ui.tester.model.TraceRow
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens

/**
 * C-25 expanded flow body: one line per evaluated condition, a True / False / Unknown tag, the condition in
 * `mono` and a `small` "was <actual>". An Unknown condition says "was missing", because Unknown without the
 * reason reads like a fault.
 *
 * A plain [Column], not a lazy one, so it can sit inside the results' scroll without nested scroll bounds.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TraceView(
    rows: List<TraceRow>,
    modifier: Modifier = Modifier,
) {
    if (rows.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
    ) {
        rows.forEach { row ->
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
                verticalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                StatusBadge(label = row.verdict.label(), tone = row.verdict.tone())
                Text(text = row.label, style = WorkbenchType.mono, color = TextPrimary)
                row.actualNote()?.let { note -> Text(text = note, style = WorkbenchType.small, color = TextSecondary) }
            }
        }
    }
}

/** "missing" only when the verdict says there was no value, never for a type that does not report one. */
internal fun wasNote(verdict: ConditionVerdict, actual: String?): String? {
    return when {
        actual != null -> "was $actual"
        verdict == ConditionVerdict.UNKNOWN -> "was missing"
        else -> null
    }
}

private fun TraceRow.actualNote(): String? {
    return wasNote(verdict = verdict, actual = actual)
}

internal fun ConditionVerdict.label(): String {
    return when (this) {
        ConditionVerdict.TRUE -> "True"
        ConditionVerdict.FALSE -> "False"
        ConditionVerdict.UNKNOWN -> "Unknown"
    }
}

/** A false condition is gray, not red: in a rule set of exclusive pairs half of them must be false. */
internal fun ConditionVerdict.tone(): BadgeTone {
    return when (this) {
        ConditionVerdict.TRUE -> BadgeTone.SUCCESS
        ConditionVerdict.FALSE -> BadgeTone.NEUTRAL
        ConditionVerdict.UNKNOWN -> BadgeTone.WARNING
    }
}
