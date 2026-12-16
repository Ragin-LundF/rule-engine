package ui.builder.outline

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import ui.AccentRed
import ui.TextSecondary
import ui.builder.components.row.PlainTextField
import ui.components.ConfirmDialog
import ui.components.input.FieldLabel
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens

/**
 * C-27 "Edit rule": the rule's id and description in one dialog.
 *
 * Apply stays disabled while the id is refused, and Enter in either field applies only then. When [onApply]
 * still refuses (the text changed underneath), the dialog stays open with that reason. A code-only
 * rule ([descriptionEditable] false) gets no description field: its text is never regenerated, so only the
 * header can change.
 */
@Composable
internal fun RenameRuleDialog(
    ruleId: String,
    description: String,
    descriptionEditable: Boolean,
    takenIds: Collection<String>,
    onApply: (newId: String, newDescription: String) -> String?,
    onDismiss: () -> Unit,
) {
    var idDraft by remember { mutableStateOf(value = ruleId) }
    var descriptionDraft by remember { mutableStateOf(value = description) }
    var refusal by remember { mutableStateOf<String?>(value = null) }
    val problem = ruleIdProblem(id = idDraft.trim(), currentId = ruleId, takenIds = takenIds)
    val shown = problem ?: refusal

    fun apply() {
        if (problem == null) refusal = onApply(idDraft.trim(), descriptionDraft.trim())
    }

    ConfirmDialog(
        title = "Edit rule",
        message = "",
        confirmLabel = "Apply",
        onConfirm = ::apply,
        onDismiss = onDismiss,
        confirmEnabled = problem == null,
    ) {
        LabelledField(
            label = RULE_ID_LABEL,
            value = idDraft,
            onValueChange = { text ->
                idDraft = text
                refusal = null
            },
            onEnter = ::apply,
            error = shown,
        )
        if (shown != null) {
            Text(text = shown, style = WorkbenchType.small, color = AccentRed)
        }
        if (descriptionEditable) {
            LabelledField(
                label = DESCRIPTION_LABEL,
                value = descriptionDraft,
                onValueChange = { descriptionDraft = it },
                onEnter = ::apply,
            )
        } else {
            Text(text = CODE_ONLY_NOTE, style = WorkbenchType.small, color = TextSecondary)
        }
    }
}

/** `label > input`: the C-03 label with the field 5 dp below it, full width. */
@Composable
private fun LabelledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onEnter: () -> Unit,
    error: String? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(space = ControlDimens.LABEL_GAP)) {
        FieldLabel(text = label)
        PlainTextField(
            value = value,
            placeholder = "",
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = label
                    if (error != null) error(description = error)
                }
                .onPreviewKeyEvent { event ->
                    val enter = event.type == KeyEventType.KeyDown &&
                        (event.key == Key.Enter || event.key == Key.NumPadEnter)
                    if (enter) onEnter()
                    enter
                },
        )
    }
}

/**
 * Why [id] (already trimmed) cannot replace [currentId], or null when it can.
 *
 * The id is written into `rule "<id>"` as typed, so a quote, a backslash or a line break would end or
 * break the string literal. The unchanged id is always accepted: a rule with an unusual legacy id can
 * still get a new description.
 */
internal fun ruleIdProblem(id: String, currentId: String, takenIds: Collection<String>): String? {
    return when {
        id.isEmpty() -> "Enter a rule ID."
        id == currentId -> null
        id.any { char -> char == '"' || char == '\\' || char.isISOControl() } ->
            "A rule ID cannot contain \", \\ or line breaks."
        id in takenIds -> "Another rule already uses this ID."
        else -> null
    }
}

internal const val RULE_ID_LABEL = "Rule ID"
internal const val DESCRIPTION_LABEL = "Description"
private const val CODE_ONLY_NOTE = "This rule is code only: edit its description in Code mode."
