package ruleengine.core.domain.dto.action

data class ActionDefinition(
    val name: String,
    val argTypes: List<ActionArgType>
) {
    companion object {
        /** How many arguments an action takes at most in rule text: `ThenBlockParser` reads one optional literal. */
        const val MAX_ARGUMENTS: Int = 1
    }
}
