package ui.schema.model

/**
 * The rules reading [path] or one of its members, entry-wide.
 *
 * A structure goes with its members, so a rule reading `applicant.income` counts for `applicant` too. The
 * one definition behind both the removal guard and the Inspector's "Show usages".
 */
fun FieldReadersModel.readersOf(path: String): List<String> {
    return byPath
        .filterKeys { read -> read == path || read.startsWith(prefix = "$path.") }
        .values
        .flatten()
        .distinct()
}
