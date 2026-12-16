package ui

import ui.builder.OperandText

/**
 * Locating and replacing one rule's block inside a `.rule` buffer.
 *
 * Kept out of the editor screen because it is pure text work with no Compose in it, which is also
 * what makes it testable: `RuleBlockReplacementTest` drives it directly. Same package as before, so
 * that test needed no change.
 */

/**
 * Replaces the DSL block for [ruleId] inside [fullText] with [newRuleDsl].
 * If the rule has no header in the text, appends [newRuleDsl] at the end. If it has a header but its
 * block cannot be delimited (unbalanced braces), returns [fullText] unchanged: appending then would
 * leave two copies of the rule.
 *
 * Comments inside the old block (whole-line, trailing, and between header and `{`) are kept as comment
 * lines directly above the new block, in source order: the generator cannot place them per row, and
 * dropping them loses the author's notes. Once above the block they are outside it, so a later edit
 * leaves them where they are instead of collecting them again.
 *
 * The body is located by counting braces rather than by a `[^}]*` match, because a rule body may
 * legitimately contain `}` — most often inside a regex pattern such as `regex "^DE\\d{20}$"`. A
 * regex-based match fails on those rules, and a failed match silently appended a duplicate instead of
 * replacing the original.
 */
internal fun replaceRuleDslBlock(fullText: String, ruleId: String, newRuleDsl: String): String {
    val header = findRuleHeader(fullText = fullText, ruleId = ruleId)
        ?: return if (fullText.isBlank()) newRuleDsl else "$fullText\n$newRuleDsl"
    val range = blockRangeFrom(fullText = fullText, header = header) ?: return fullText
    val lineStart = fullText.lastIndexOf(char = '\n', startIndex = header.first - 1) + 1
    val indent = fullText.substring(startIndex = lineStart, endIndex = header.first)
        .takeIf { it.isBlank() }
        .orEmpty()
    val keptComments = commentsIn(text = fullText, range = range).joinToString(separator = "") { "$it\n$indent" }
    // The block ends at its `}`, so the line break after it is the file's own: the generator's final one would
    // add a blank line on every edit.
    return fullText.replaceRange(range = range, replacement = keptComments + newRuleDsl.trimEnd())
}

/** The `#` comments inside [range], whole-line and trailing ones, in source order; `#` in strings is skipped. */
private fun commentsIn(text: String, range: IntRange): List<String> {
    val comments = mutableListOf<String>()
    var index = range.first
    while (index <= range.last) {
        val codeIndex = skipStringOrComment(text = text, index = index)
        if (text[index] == '#') {
            comments.add(element = text.substring(startIndex = index, endIndex = codeIndex).trimEnd())
        }
        index = if (codeIndex != index) codeIndex else index + 1
    }
    return comments
}

/**
 * Finds the character range of the `rule "<id>" { ... }` block, or null when there is none.
 * Headers and braces inside string literals and `#` comments are ignored.
 */
internal fun findRuleBlockRange(fullText: String, ruleId: String): IntRange? {
    val header = findRuleHeader(fullText = fullText, ruleId = ruleId) ?: return null
    return blockRangeFrom(fullText = fullText, header = header)
}

/**
 * Rewrites the quoted id in [oldId]'s header to [newId], escaped, leaving every other character as it is.
 * Null when the text has no header for [oldId].
 */
internal fun renameRuleHeader(fullText: String, oldId: String, newId: String): String? {
    val header = findRuleHeader(fullText = fullText, ruleId = oldId) ?: return null
    val quotedId = fullText.indexOf(char = '"', startIndex = header.first)..header.last
    return fullText.replaceRange(range = quotedId, replacement = "\"${OperandText.escapeText(value = newId)}\"")
}

/**
 * The range from `rule` to the closing quote of the header `rule "<id>"`, or null when there is none.
 *
 * Any whitespace may separate the keyword from the id, as in the lexer, and the id is compared as the lexer
 * reads it, so `rule "a\"b"` is the header of the rule `a"b`. Text inside string literals and `#` comments
 * is skipped, so a header quoted in a description or a comment never matches.
 */
internal fun findRuleHeader(fullText: String, ruleId: String): IntRange? {
    var index = 0
    while (index < fullText.length) {
        val codeIndex = skipStringOrComment(text = fullText, index = index)
        if (codeIndex != index) {
            index = codeIndex
            continue
        }
        val idStart = quotedIdStartAfterKeyword(text = fullText, index = index)
        val idEnd = idStart?.takeIf { start -> fullText[start] == '"' }
            ?.let { start -> closingQuoteOf(text = fullText, open = start) }
        if (idStart != null && idEnd != null && idOf(text = fullText, open = idStart, close = idEnd) == ruleId) {
            return index..idEnd
        }
        index++
    }
    return null
}

/** The id the lexer reads from the literal between [open] and [close]: `\\` and `\"` are its only escapes. */
private fun idOf(text: String, open: Int, close: Int): String {
    return OperandText.unescapeText(value = text.substring(startIndex = open + 1, endIndex = close))
}

/** Where the quoted id starts when [index] holds the keyword `rule` followed by whitespace, else null. */
private fun quotedIdStartAfterKeyword(text: String, index: Int): Int? {
    val isKeyword = text.startsWith(prefix = RULE_KEYWORD, startIndex = index) &&
        (index == 0 || !text[index - 1].isIdentifierPart())
    if (!isKeyword) return null
    val afterKeyword = index + RULE_KEYWORD.length
    val idStart = skipWhitespace(text = text, index = afterKeyword)
    return idStart.takeIf { it > afterKeyword }
}

/** The block that starts at [header]: its `{` must follow after whitespace only. Null when unbalanced. */
private fun blockRangeFrom(fullText: String, header: IntRange): IntRange? {
    val brace = skipWhitespaceAndComments(text = fullText, index = header.last + 1)
    if (brace >= fullText.length || fullText[brace] != '{') return null

    var depth = 0
    var index = brace
    while (index < fullText.length) {
        val codeIndex = skipStringOrComment(text = fullText, index = index)
        if (codeIndex != index) {
            index = codeIndex
            continue
        }
        when (fullText[index]) {
            '{' -> depth++
            '}' -> {
                depth--
                if (depth == 0) return header.first..index
            }
        }
        index++
    }
    // Unbalanced braces: treat the rule as not found rather than corrupting the text.
    return null
}

/** The first index from [index] that is neither whitespace nor inside a `#` comment. */
private fun skipWhitespaceAndComments(text: String, index: Int): Int {
    var current = skipWhitespace(text = text, index = index)
    while (current < text.length && text[current] == '#') {
        current = skipWhitespace(text = text, index = skipStringOrComment(text = text, index = current))
    }
    return current
}

/** The index after the string literal or `#` comment that starts at [index], or [index] itself. */
private fun skipStringOrComment(text: String, index: Int): Int {
    return when (text[index]) {
        '#' -> text.indexOf(char = '\n', startIndex = index).takeIf { newline -> newline >= 0 } ?: text.length
        '"' -> endOfString(text = text, open = index)
        else -> index
    }
}

/** The index after the closing quote of the string opened at [open]; an unterminated string runs to the end. */
private fun endOfString(text: String, open: Int): Int {
    return closingQuoteOf(text = text, open = open)?.plus(other = 1) ?: text.length
}

/** The index of the quote that closes the string opened at [open], or null when it is unterminated. */
private fun closingQuoteOf(text: String, open: Int): Int? {
    var index = open + 1
    while (index < text.length) {
        when (text[index]) {
            '\\' -> index++ // skip the escaped character
            '"' -> return index
        }
        index++
    }
    return null
}

private fun skipWhitespace(text: String, index: Int): Int {
    var current = index
    while (current < text.length && text[current].isWhitespace()) current++
    return current
}

private fun Char.isIdentifierPart(): Boolean {
    return isLetterOrDigit() || this == '_'
}

private const val RULE_KEYWORD = "rule"

/**
 * The id of the rule whose `rule "<id>" { ... }` block contains [caret], or null when the caret sits
 * between rules — in a blank line, a file-level comment, or past the last block.
 *
 * Blocks never overlap, so the first containing block is the only one. Locating them with
 * [findRuleBlockRange] rather than with the parser is deliberate: this runs on every caret move, and
 * a buffer mid-edit is routinely unparseable while its text still says plainly which rule the caret
 * is in.
 */
internal fun ruleIdAtCaret(fullText: String, ruleIds: List<String>, caret: Int): String? {
    if (fullText.isEmpty() || ruleIds.isEmpty()) return null
    val position = caret.coerceIn(minimumValue = 0, maximumValue = fullText.length)
    return ruleIds.firstOrNull { ruleId ->
        val range = findRuleBlockRange(fullText = fullText, ruleId = ruleId)
        range != null && position in range
    }
}

/**
 * The 1-based line range spanned by [ruleId]'s block, or null when there is no such block.
 *
 * Used to scope diagnostics to one rule: a `ValidationDiagnostic` carries a line, and a rule
 * inspector that showed every diagnostic in the buffer would attribute its neighbours' errors to the
 * rule on screen.
 */
internal fun ruleLineRange(fullText: String, ruleId: String): IntRange? {
    val range = findRuleBlockRange(fullText = fullText, ruleId = ruleId) ?: return null
    val firstLine = fullText.lineCountUpTo(offset = range.first)
    val lastLine = firstLine + fullText.substring(range.first, range.last + 1).count { it == '\n' }
    return firstLine..lastLine
}

/** 1-based line number of [offset]. */
private fun String.lineCountUpTo(offset: Int): Int {
    var lines = 1
    for (index in 0 until offset.coerceAtMost(length)) {
        if (this[index] == '\n') lines++
    }
    return lines
}
