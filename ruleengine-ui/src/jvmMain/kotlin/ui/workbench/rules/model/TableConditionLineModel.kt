package ui.workbench.rules.model

/**
 * One line of a rule's conditions in the table. [exact] is what the DSL writes; [compact] is the shorter
 * comparison shown first when the label form elides something (a long path, filter, slice or join), else null.
 */
data class TableConditionLineModel(
    val exact: String,
    val compact: String? = null,
)
