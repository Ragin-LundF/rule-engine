package ui.builder.model
/** Internal holder for a decomposed literal value; [kind] is that of [value]. */
internal data class LiteralValue(
    val value: String = "",
    val kind: LiteralKind? = null,
    val valueTo: String = "",
    val listItems: List<String> = emptyList(),
    val listItemKinds: List<LiteralKind?> = emptyList(),
)
