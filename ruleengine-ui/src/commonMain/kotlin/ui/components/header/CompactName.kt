package ui.components.header

import ui.theme.dimens.LongExpressionDimens

/**
 * The short form of a file path for a narrow slot (`compactFile()` in the prototype).
 *
 * The basename only; a basename longer than [LongExpressionDimens.COMPACT_NAME_LIMIT] characters keeps its first
 * [LongExpressionDimens.COMPACT_NAME_HEAD] and last [LongExpressionDimens.COMPACT_NAME_TAIL] around a `…`, so the
 * extension stays readable. Characters are code points, so an emoji is never cut in half. When another path in
 * `siblings` has the same basename, parent folders go in front — as many as it takes to tell them apart —
 * because two identical labels would name two different files.
 */
object CompactName {

    fun of(path: String, siblings: List<String> = emptyList()): String {
        val name = elide(name = path.substringAfterLast(delimiter = '/'))
        return withParents(path = path, siblings = siblings, name = name)
    }

    /** Like [of] but with the whole basename: for a menu, which has the room a chip lacks. */
    fun distinct(path: String, siblings: List<String>): String {
        return withParents(path = path, siblings = siblings, name = path.substringAfterLast(delimiter = '/'))
    }

    private fun withParents(path: String, siblings: List<String>, name: String): String {
        val segments = path.split('/')
        val folders = segments.dropLast(n = 1)
        val rivals = siblings
            .filter { other -> other != path && other.substringAfterLast(delimiter = '/') == segments.last() }
            .map { other -> other.split('/').dropLast(n = 1) }
        if (rivals.isEmpty() || folders.isEmpty()) return name
        val depth = (1..folders.size).firstOrNull { levels ->
            rivals.none { rival -> rival.takeLast(n = levels) == folders.takeLast(n = levels) }
        } ?: folders.size
        return (folders.takeLast(n = depth) + name).joinToString(separator = "/")
    }

    private fun elide(name: String): String {
        val length = name.codePointCount(0, name.length)
        if (length <= LongExpressionDimens.COMPACT_NAME_LIMIT) return name
        val headEnd = name.offsetByCodePoints(0, LongExpressionDimens.COMPACT_NAME_HEAD)
        val tailStart = name.offsetByCodePoints(name.length, -LongExpressionDimens.COMPACT_NAME_TAIL)
        return name.substring(0, headEnd) + "…" + name.substring(tailStart)
    }
}
