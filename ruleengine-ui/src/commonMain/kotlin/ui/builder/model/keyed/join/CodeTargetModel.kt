package ui.builder.model.keyed.join

/** A row as written in the rule text and the range of one part in it; a null [range] has no part to select. */
data class CodeTargetModel(val rowText: String, val range: IntRange?)
