package ui.builder.code

import ruleengine.dsl.lexer.Lexer
import ruleengine.dsl.lexer.Token
import ruleengine.dsl.lexer.TokenType

/** The names a piece of rule text reads, as the engine's lexer splits it. */
internal object DslNames {

    /**
     * The names [text] reads at its own level: identifiers outside every `[…]` (a filter's members belong to its
     * collection), never a member after `.`, a function name, a `$` variable or anything inside a string.
     */
    fun readAtTopLevel(text: String): List<String> {
        val tokens = runCatching { Lexer(input = text).tokenize() }.getOrDefault(defaultValue = emptyList())
        val names = mutableListOf<String>()
        var depth = 0
        tokens.forEachIndexed { index, token ->
            when (token.type) {
                TokenType.LBRACKET -> depth++
                TokenType.RBRACKET -> depth--
                TokenType.IDENT -> if (depth == 0 && readsName(tokens = tokens, index = index)) names += token.text
                else -> Unit
            }
        }
        return names
    }

    private fun readsName(tokens: List<Token>, index: Int): Boolean {
        val afterDot = tokens.getOrNull(index = index - 1)?.type == TokenType.DOT
        val call = tokens.getOrNull(index = index + 1)?.type == TokenType.LPAREN
        return !afterDot && !call && !tokens[index].text.startsWith(prefix = "$")
    }
}
