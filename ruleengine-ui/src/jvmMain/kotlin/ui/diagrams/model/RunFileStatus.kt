package ui.diagrams.model

/** What became of one rule file when the run was read; anything but [Ok] is a file the engine would refuse. */
sealed interface RunFileStatus {
    data object Ok : RunFileStatus

    data object Missing : RunFileStatus

    data class DoesNotParse(val reason: String) : RunFileStatus
}

/** The words shown on the file's label, or null when there is nothing to say. */
fun RunFileStatus.message(): String? {
    return when (this) {
        RunFileStatus.Ok -> null
        RunFileStatus.Missing -> "file missing"
        is RunFileStatus.DoesNotParse -> "does not parse: $reason"
    }
}
