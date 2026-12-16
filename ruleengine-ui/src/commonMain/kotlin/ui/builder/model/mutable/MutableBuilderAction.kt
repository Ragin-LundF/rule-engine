package ui.builder.model.mutable

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import ui.builder.model.BuilderAction
import ui.builder.model.BuilderExtraction
import ui.builder.model.LiteralKind

/**
 * Mutable editor state for a single action row in Builder mode.
 */
class MutableBuilderAction(
    val id: String,
    name: String,
    arguments: List<String> = emptyList(),
    argumentKinds: List<LiteralKind?> = emptyList(),
    extraction: BuilderExtraction? = null,
) {
    var name by mutableStateOf(value = name)
    val arguments: SnapshotStateList<String> = arguments.toMutableStateList()

    private val readName: String = name
    private val readArguments: List<String> = arguments
    private val readArgumentKinds: List<LiteralKind?> = argumentKinds

    /**
     * Replaced whole rather than mutated field by field, the same way an operand is: three
     * `mutableStateOf` slots for source/pattern/group would be three recompositions for one edit, and
     * null-versus-absent is the state the row actually branches on.
     */
    var extraction by mutableStateOf(value = extraction)

    /**
     * The declared `argTypes` entry of the action, set by the editor; a typed argument (one without a
     * kind) is written by it (OQ-7, see `OperandText.typedKind`). Null when unknown: the writer guesses.
     */
    var argumentType: String? by mutableStateOf<String?>(value = null)

    /**
     * The kind the argument at [index] was read with, as long as the action and the argument still hold
     * what was read. Once the author switches the action or types a different value it is null, and the
     * writer goes by [argumentType].
     */
    fun argumentKind(index: Int): LiteralKind? {
        if (name != readName) {
            return null
        }
        if (index == 0 && codeArgument != null && arguments.firstOrNull() == codeArgument) {
            return LiteralKind.RAW
        }
        return readArgumentKinds.getOrNull(index)
            ?.takeIf { arguments.getOrNull(index) == readArguments.getOrNull(index) }
    }

    /** The last first argument written by [writeCodeArgument]; it keeps its kind while it is unchanged. */
    private var codeArgument: String? = null

    /** Sets the first argument to [text] kept as code: written verbatim, as a list read from the file is (OQ-8). */
    fun writeCodeArgument(text: String) {
        codeArgument = text
        arguments[0] = text
    }

    fun toImmutable(): BuilderAction = BuilderAction(
        id = id,
        name = name,
        arguments = arguments.toList(),
        argumentKinds = arguments.indices.map { index -> argumentKind(index = index) },
        extraction = extraction,
    )
}
