package ui.dsl

import ruleengine.dsl.lexer.Token
import ruleengine.dsl.lexer.TokenType

/** What the tokens around an identifier say it is, which decides its colour before its name does. */
internal enum class IdentifierRole {
    JOIN_ALIAS,
    CALL,
    PATH,
    BARE,
    ;

    companion object {
        fun of(previous: Token?, next: Token?): IdentifierRole {
            return when {
                next?.type == TokenType.COLON -> JOIN_ALIAS
                next?.type == TokenType.LPAREN -> CALL
                previous?.type == TokenType.DOT || next?.type == TokenType.DOT -> PATH
                else -> BARE
            }
        }
    }
}
