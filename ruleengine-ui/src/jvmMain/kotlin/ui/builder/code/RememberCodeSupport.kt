package ui.builder.code

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.text.TextRange
import ruleengine.dsl.parser.Parser
import ui.builder.FormulaParser
import ui.builder.model.selection.SelectionStep
import ui.dsl.annotateRule
import ui.editor.rules.RuleEditorState
import ui.editor.rules.model.StatusKind
import ui.findRuleBlockRange
import ui.workbench.builderCatalogFieldsFrom

/** The [CodeSupport] over the editor's open file, its schemas and the engine's parser. */
@Composable
internal fun rememberCodeSupport(
    state: RuleEditorState,
    onOpenCode: () -> Unit,
    /** The Code tab as a place Back returns from; plain [onOpenCode] where there is no history. */
    onShowCode: () -> Unit = onOpenCode,
    /** Where recorded selections are moved after an edit; nowhere without a history. */
    onRemapSteps: (String, String, (List<SelectionStep>) -> List<SelectionStep>) -> Unit = { _, _, _ -> },
): CodeSupport {
    val openCode by rememberUpdatedState(newValue = onOpenCode)
    val showCode by rememberUpdatedState(newValue = onShowCode)
    val remapSteps by rememberUpdatedState(newValue = onRemapSteps)
    return remember(state) {
        CodeSupport(
            highlight = { text ->
                annotateRule(text = text, schema = state.ruleSchema, actions = state.parsedActionSchema.value)
            },
            readOperand = FormulaParser::readOperand,
            readConditionValue = FormulaParser::readConditionValue,
            readActionArgument = FormulaParser::readActionArgument,
            ruleBlock = { ruleId ->
                val text = state.ruleValue.value.text
                findRuleBlockRange(fullText = text, ruleId = ruleId)?.let { block -> text.substring(range = block) }
            },
            openCode = { openCode() },
            showInCode = { ruleId, rowText, rangeInRow ->
                val part = state.rowPart(ruleId = ruleId, rowText = rowText, rangeInRow = rangeInRow)
                if (part == null) {
                    state.refuse(msg = SHOW_IN_CODE_MISSING, kind = StatusKind.ERROR)
                } else {
                    showCode()
                    state.ruleValue.value = state.ruleValue.value.copy(
                        selection = TextRange(start = part.first, end = part.last + 1),
                    )
                }
            },
            rowSource = { ruleId, rowText ->
                state.rowPart(ruleId = ruleId, rowText = rowText, rangeInRow = rowText.indices)?.let { part ->
                    state.ruleValue.value.text.substring(range = part)
                }
            },
            schemaFields = { builderCatalogFieldsFrom(schema = state.ruleSchema) },
            isReservedWord = Parser::isReservedWord,
            namesReadBy = DslNames::readAtTopLevel,
            remapRecordedSteps = { ruleId, conditionId, remap -> remapSteps(ruleId, conditionId, remap) },
        )
    }
}

/** The part at [rangeInRow] of the row [rowText] of rule [ruleId] in the open file, where the dock marks it. */
private fun RuleEditorState.rowPart(ruleId: String, rowText: String, rangeInRow: IntRange): IntRange? {
    val text = ruleValue.value.text
    val block = findRuleBlockRange(fullText = text, ruleId = ruleId) ?: return null
    return RowTokenRanges.partRanges(fullText = text, block = block, rowText = rowText, rangeInRow = rangeInRow)
        .firstOrNull()
}

internal const val SHOW_IN_CODE_MISSING = "Can't find this part in the rule text, so Code can't select it."
