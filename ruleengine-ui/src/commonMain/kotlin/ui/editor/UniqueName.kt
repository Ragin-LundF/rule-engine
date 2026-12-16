package ui.editor

/** [base], or [base] with the first free number from 2 up, so it is none of [taken]. */
internal fun uniqueName(taken: List<String>, base: String): String {
    var name = base
    var index = 2
    while (name in taken) {
        name = "$base$index"
        index++
    }
    return name
}
