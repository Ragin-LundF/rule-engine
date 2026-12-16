package ui.diagrams.model.tree

import ui.workbench.rules.model.TableOutcomeModel

/**
 * One declared branch below a tree. [taken] is null in a static tree; in a trace it says whether this branch
 * is the one the run took, so the others can be dimmed and every branch still says it in words.
 */
data class RouteModel(
    val outcome: TableOutcomeModel,
    val taken: Boolean? = null,
)
