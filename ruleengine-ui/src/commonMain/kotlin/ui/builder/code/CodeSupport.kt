package ui.builder.code

import androidx.compose.ui.text.AnnotatedString
import ui.builder.model.BuilderOperand
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.selection.SelectionStep

/**
 * What the Builder needs from the rule text and language: the open file and the engine's parser and
 * highlighter live in `jvmMain`, so `commonMain` reaches them through [LocalCodeSupport], provided by the Rules area.
 * The schema's fields and the location history live there too.
 */
class CodeSupport(
    /** The text coloured the way the Code tab colours it. */
    val highlight: (text: String) -> AnnotatedString,
    /** One value expression read back into an operand, or a failure whose message says why for the author. */
    val readOperand: (text: String) -> Result<BuilderOperand>,
    /** A plain condition's value — a list its row cannot hold — read as `field operator <text>`, as written. */
    val readConditionValue: (field: String, operator: String, text: String) -> Result<String>,
    /** An action's argument — a list — read as `action <text>`, as written. */
    val readActionArgument: (action: String, text: String) -> Result<String>,
    /** The block of the rule with this id as written in the open file, or null when it is not there. */
    val ruleBlock: (ruleId: String) -> String?,
    /** Switches the Rules area to its Code tab. */
    val openCode: () -> Unit,
    /**
     * Switches to the Code tab with the part at [rangeInRow] of the row written as `rowText` in rule `ruleId`
     * selected; without a file to place it in, it only switches.
     */
    val showInCode: (ruleId: String, rowText: String, rangeInRow: IntRange) -> Unit = { _, _, _ -> openCode() },
    /** The row written as `rowText` in rule `ruleId` exactly as the file writes it, or null when it is not there. */
    val rowSource: (ruleId: String, rowText: String) -> String? = { _, _ -> null },
    /** The open rule's schema fields as the Builder's pickers offer them, read when asked. */
    val schemaFields: () -> BuilderCatalog = { BuilderCatalog.Empty },
    /** True when a word is one of the language's keywords, which can name no member. */
    val isReservedWord: (word: String) -> Boolean = { false },
    /**
     * The names a code-only part reads at its own level: never a member after `.`, a function, a `$` variable,
     * a string's content or a name inside a nested filter, which reads that filter's collection.
     */
    val namesReadBy: (text: String) -> List<String> = { emptyList() },
    /**
     * Moves the selections the location history recorded inside row `rowId` (a condition or a statement) of rule
     * `ruleId` with `remap`, after an edit moved the parts they address (a keyed-sum source added or removed before
     * them).
     */
    val remapRecordedSteps: (
        ruleId: String,
        rowId: String,
        remap: (List<SelectionStep>) -> List<SelectionStep>,
    ) -> Unit = { _, _, _ -> },
)
