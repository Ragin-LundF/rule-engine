package ui.builder.code

import ruleengine.dsl.lexer.Lexer
import ruleengine.dsl.lexer.TokenType

/**
 * Where a part of a generated row sits in the file, found through the lexer: the row's tokens are matched
 * against the rule block's tokens, so line breaks, indentation and comments the author wrote in between do
 * not matter. A range into the row's text is carried over token by token.
 *
 * A list, because two identical rows in one rule are legal and genuinely ambiguous: both are returned.
 */
internal object RowTokenRanges {

    private data class Lexeme(val type: TokenType, val text: String, val start: Int)

    /** The file ranges of the whole [rowText] for every place [block] writes the row, however it is wrapped. */
    fun rowRanges(fullText: String, block: IntRange, rowText: String): List<IntRange> {
        val row = rowText.trimEnd()
        if (row.isEmpty()) return emptyList()
        return partRanges(fullText = fullText, block = block, rowText = row, rangeInRow = row.indices)
    }

    /** The file ranges of [rangeInRow] (a range into [rowText]) for every place [block] writes the row. */
    fun partRanges(fullText: String, block: IntRange, rowText: String, rangeInRow: IntRange): List<IntRange> {
        val row = lexemes(text = rowText, offset = 0) ?: return emptyList()
        val first = row.indexOfFirst { lexeme -> lexeme.start >= rangeInRow.first }
        val last = row.indexOfLast { lexeme -> lexeme.start <= rangeInRow.last }
        if (first < 0 || last < first) return emptyList()
        val from = block.first.coerceIn(minimumValue = 0, maximumValue = fullText.length)
        val to = (block.last + 1).coerceIn(minimumValue = from, maximumValue = fullText.length)
        val file = lexemes(text = fullText.substring(startIndex = from, endIndex = to), offset = from)
            ?: return emptyList()
        // The last token's own length comes from the row: the same token is the same lexeme in both.
        val tail = rangeInRow.last - row[last].start
        return matchesOf(file = file, row = row).map { at -> file[at + first].start..file[at + last].start + tail }
    }

    private fun matchesOf(file: List<Lexeme>, row: List<Lexeme>): List<Int> {
        return (0..file.size - row.size).filter { at ->
            row.indices.all { index ->
                file[at + index].type == row[index].type && file[at + index].text == row[index].text
            }
        }
    }

    /** The tokens of [text] with their offsets plus [offset], or null when the text does not lex. */
    private fun lexemes(text: String, offset: Int): List<Lexeme>? {
        val lineStarts = listOf(0) + text.indices.filter { index -> text[index] == '\n' }.map { index -> index + 1 }
        val tokens = runCatching { Lexer(input = text).tokenize() }.getOrNull() ?: return null
        return tokens.filter { token -> token.type != TokenType.EOF }.map { token ->
            Lexeme(type = token.type, text = token.text, start = offset + lineStarts[token.line - 1] + token.col - 1)
        }
    }
}
