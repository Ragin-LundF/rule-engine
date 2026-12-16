package ui.builder.outline

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ruleengine.core.domain.dto.RuleBranch
import ruleengine.dsl.ast.rule.AssignmentKindAst
import ui.builder.model.catalog.CatalogActionInfo
import ui.builder.model.mutable.BuilderEditorState
import ui.components.TinyButton
import ui.components.header.HeaderMenu
import ui.components.header.HeaderMenuItem

/**
 * "+ Add" — or "+ Then" / "+ Else" / "+ Not exists" while the block is empty — and the menu of what a block can
 * hold. "Stop" is not offered once the block stops: a block ends only once.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun OutcomeAddLink(
    state: BuilderEditorState,
    branch: RuleBranch,
    catalogActions: List<CatalogActionInfo>,
    empty: Boolean,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(value = false) }

    fun add(change: () -> Unit) {
        expanded = false
        change()
        onEdited()
    }

    Box {
        TinyButton(
            text = if (empty) "+ ${branchName(branch = branch)}" else "+ Add",
            onClick = { expanded = true },
            modifier = Modifier.semantics {
                contentDescription = "Add to ${branchName(branch = branch)}, opens menu"
            },
        )
        HeaderMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            HeaderMenuItem(
                label = "Action",
                onClick = {
                    // A blank action name writes a lone `""`, which does not parse: refuse rather than write it.
                    if (catalogActions.isEmpty()) {
                        expanded = false
                        onMessage(NO_ACTIONS)
                        return@HeaderMenuItem
                    }
                    add {
                        val first = catalogActions.first()
                        state.addAction(
                            defaultName = first.name,
                            defaultArgCount = if (first.argType == "none") 0 else 1,
                            branch = branch,
                        )
                    }
                },
            )
            HeaderMenuItem(
                label = "Set variable",
                onClick = { add { addAssignment(state = state, branch = branch, kind = AssignmentKindAst.SET) } },
            )
            HeaderMenuItem(
                label = "Add to list",
                onClick = { add { addAssignment(state = state, branch = branch, kind = AssignmentKindAst.ADD) } },
            )
            if (!state.stopOf(branch = branch)) {
                HeaderMenuItem(label = "Stop", onClick = { add { state.setStop(branch = branch, stop = true) } })
            }
        }
    }
}

private fun addAssignment(state: BuilderEditorState, branch: RuleBranch, kind: AssignmentKindAst) {
    state.addVariable(defaultName = nextVariableName(state = state), branch = branch, kind = kind)
}

/**
 * A placeholder name that does not collide with one this rule already assigns.
 *
 * A blank name would generate `set  = …`, which does not parse — so the rule file would break the moment the row
 * is added rather than once the author has finished filling it in.
 */
private fun nextVariableName(state: BuilderEditorState): String {
    val existing = state.variables + state.elseVariables + state.notExistsVariables
    val taken = existing.map { variable -> variable.name }.toSet()
    var index = existing.size + 1
    while ("value$index" in taken) {
        index++
    }
    return "value$index"
}

private const val NO_ACTIONS = "Link an actions schema first: an action needs a name from it."
