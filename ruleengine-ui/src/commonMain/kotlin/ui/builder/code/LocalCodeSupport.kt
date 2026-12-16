package ui.builder.code

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.AnnotatedString

/**
 * The [CodeSupport] of the running editor. Without a provider (component tests) text stays uncoloured, code
 * cannot be read back (an edit is refused with a reason, never applied unchecked), no rule block is found, and
 * a way to Code fails loudly instead of doing nothing.
 */
val LocalCodeSupport: ProvidableCompositionLocal<CodeSupport> = staticCompositionLocalOf {
    CodeSupport(
        highlight = { text -> AnnotatedString(text = text) },
        readOperand = { Result.failure(exception = IllegalStateException(NOT_HERE)) },
        readConditionValue = { _, _, _ -> Result.failure(exception = IllegalStateException(NOT_HERE)) },
        readActionArgument = { _, _ -> Result.failure(exception = IllegalStateException(NOT_HERE)) },
        ruleBlock = { null },
        openCode = { error("LocalCodeSupport is not provided: RulesAreaContent provides the way to Code") },
    )
}

private const val NOT_HERE = "Code cannot be read here."
