package ui.workbench.rules.model

import ui.builder.model.BuilderRule

/** One rule of a [TableFileModel]; [sourceText] is its text in the file, kept for a rule the Builder cannot map. */
data class TableRuleModel(
    val rule: BuilderRule,
    val file: String?,
    val sourceText: String? = null,
)
