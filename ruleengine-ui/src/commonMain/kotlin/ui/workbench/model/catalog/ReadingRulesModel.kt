package ui.workbench.model.catalog

import ruleengine.dsl.ast.rule.RuleAst

/**
 * The entry's rules as far as "who reads or emits this" is concerned.
 *
 * [unparsableFile] names a file whose rules are unknown — it does not parse and neither its last good
 * parse nor its saved text helps — so nothing may be removed on the strength of [rules].
 */
data class ReadingRulesModel(
    val rules: List<RuleAst>,
    val unparsableFile: String?,
)
