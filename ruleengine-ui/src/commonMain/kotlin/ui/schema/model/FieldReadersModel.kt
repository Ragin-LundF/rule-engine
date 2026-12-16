package ui.schema.model

/**
 * The loaded rules that read each field, by dotted path, and the file whose rules are unknown.
 *
 * With [unparsableFile] set the counts are incomplete, so every removal is refused.
 */
data class FieldReadersModel(
    val byPath: Map<String, List<String>> = emptyMap(),
    val unparsableFile: String? = null,
)
