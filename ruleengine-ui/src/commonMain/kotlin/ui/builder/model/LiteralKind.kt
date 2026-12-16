package ui.builder.model

/**
 * How a literal was written in the DSL, so a visual edit writes it back the same way.
 *
 * A literal read from the rule text has a kind. A value typed into the Builder is [TEXT] when the schema
 * says its field holds text (OQ-7, `OperandText.typedKind`), else it has none (null) and the writer
 * guesses from the text — which is exactly what must not happen to a read `"100"`, `"true"` or
 * `"$total"`: guessing would drop the quotes and turn the text into a number, a boolean or a variable read.
 */
enum class LiteralKind {
    /** A quoted string; always written quoted. */
    TEXT,

    /** A number; written bare. */
    NUMBER,

    /** `true` or `false`; written bare. */
    BOOLEAN,

    /** A variable read (`$name`) or an extraction reference (`$1`); written bare. */
    VARIABLE,

    /**
     * DSL text the Builder cannot edit, e.g. a list as an action argument; written verbatim.
     * The text-held counterpart of [BuilderOperand.Raw].
     */
    RAW,
}
