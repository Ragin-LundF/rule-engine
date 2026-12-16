package ruleengine.compiler.support

import ruleengine.core.domain.dto.action.ActionDefinition
import ruleengine.dsl.ast.rule.ActionAst

/**
 * Wording for an action whose declared arguments and a rule's arguments disagree.
 *
 * `Validator` reports an action declaring too many arguments; keeping the text here lets other checks
 * say the same thing.
 */
internal object ActionArgumentMessages {

    fun tooManyDeclared(action: String, declared: Int): String {
        return "Action '$action' declares $declared argument types, but the rule language allows at most " +
            "${ActionDefinition.MAX_ARGUMENTS} argument per action"
    }

    fun countMismatch(action: ActionAst, definition: ActionDefinition): String {
        val declared = definition.argTypes.size
        if (declared > ActionDefinition.MAX_ARGUMENTS) {
            return tooManyDeclared(action = action.name, declared = declared)
        }
        return "Action '${action.name}' expects $declared arguments but got ${action.arguments.size}"
    }
}
