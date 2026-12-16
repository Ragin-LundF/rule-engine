package ui.workbench.rules.model

/** One declared branch of a rule in the table: its label and the exact statements it writes. */
data class TableOutcomeModel(
    val branch: TableBranch,
    val lines: List<String>,
)
