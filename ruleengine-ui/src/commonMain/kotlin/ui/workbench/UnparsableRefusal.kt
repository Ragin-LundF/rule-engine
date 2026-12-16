package ui.workbench

/**
 * Why nothing is removed while [file]'s rules are unknown — the same words in the Schema and Actions
 * areas, because it is the same reason: a count that cannot see a file must not fail open.
 */
internal fun unparsableRefusal(file: String): String {
    return "Fix the rule text first: $file does not parse."
}
