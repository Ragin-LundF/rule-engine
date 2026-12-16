package ui.workbench.rules.model

/**
 * One rule file of the entry as the table reads it. [path] is null for the joined "All files" buffer, which
 * cannot be attributed to files. A file that does not parse has no [rules] and a [problem] instead.
 */
data class TableFileModel(
    val path: String?,
    val rules: List<TableRuleModel>,
    val problem: String? = null,
)
