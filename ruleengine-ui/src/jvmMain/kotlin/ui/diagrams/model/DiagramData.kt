package ui.diagrams.model

import ruleengine.core.domain.dto.field.FieldSchema
import ruleengine.dsl.ast.rule.RuleAst

/**
 * Everything the diagram views read, gathered once by the host.
 *
 * A parameter object rather than eight parameters on every view: the views need overlapping but
 * different slices of it, and threading each slice separately turned the host into a wall of
 * argument passing.
 *
 * @param rules The rules currently in scope — the open file, or the whole entry when "All files" is
 *   selected. What the tree, outcome and field views draw.
 * @param run The entry's rule files read one by one for the run view, which is the only one that needs the
 *   per-file split; empty for every other view.
 * @param entryId Id of the selected manifest entry, or null when a loose rule file is open.
 * @param schemaPath Entry-relative path of the field schema, shown as provenance on the run view.
 * @param actionsPath Entry-relative path of the action schema, if the entry declares one.
 * @param schema The loaded field schema. The field view needs it to name the fields no rule reads.
 * @param entryWide Whether [rules] covers the whole entry or only the open file. The field view must
 *   know: "no rule reads this field" is a claim about the entry, and making it from one file's rules
 *   would report every field the other files read as dead.
 * @param ruleText The text [rules] were parsed from, so a rule the Builder cannot draw can show its source.
 * @param scope The scoped entry's collection (`loans`), or null; the field view reads member fields under it,
 *   so its names match the Schema area.
 * @param openFile The rule file open in the editor, or null with "All files" on; marks the chosen rule on the run.
 */
data class DiagramData(
    val rules: List<RuleAst>,
    val run: RunModel = RunModel(),
    val entryId: String? = null,
    val schemaPath: String? = null,
    val actionsPath: String? = null,
    val schema: FieldSchema? = null,
    val entryWide: Boolean = false,
    val ruleText: String = "",
    val openFile: String? = null,
    val scope: String? = null,
)
