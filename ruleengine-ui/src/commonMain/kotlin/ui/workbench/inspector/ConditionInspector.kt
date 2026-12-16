package ui.workbench.inspector

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Divider
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ui.TextSecondary
import ui.builder.OperandText
import ui.builder.OperatorOptions
import ui.builder.model.BuilderConditionNode
import ui.components.SectionTitle
import ui.theme.dimens.PanelDimens

/**
 * Inspector for a single selected condition row.
 * Shows field, operator, value details and quick-fix hints.
 */
@Composable
fun ConditionInspector(
    condition: BuilderConditionNode.Condition,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(PanelDimens.SPACE_12),
        verticalArrangement = Arrangement.spacedBy(PanelDimens.SPACE_8),
    ) {
        SectionTitle(text = "CONDITION")
        Text(
            text = condition.field,
            style = MaterialTheme.typography.h6,
            color = MaterialTheme.colors.onSurface,
        )
        Divider()

        InspectorRow(label = "Operator", value = condition.operator)
        InspectorRow(
            label = "Value type",
            value = when {
                OperatorOptions.isBetween(condition.operator) -> "range"
                OperatorOptions.isList(condition.operator) -> "list"
                else -> "single"
            },
        )
        InspectorRow(
            label = "Current value",
            value = OperandText.conditionValueToDsl(condition = condition),
        )

        Divider()
        SectionTitle(text = "QUICK FIX")
        Text(
            text = "Switch to Code mode to edit unsupported syntax.",
            style = MaterialTheme.typography.caption,
            color = TextSecondary,
        )
    }
}
