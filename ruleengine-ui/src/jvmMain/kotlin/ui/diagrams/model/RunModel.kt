package ui.diagrams.model

/** The whole run: its files in order and, when the files could not be told apart, a [caption] saying why. */
data class RunModel(
    val files: List<RunFileModel> = emptyList(),
    val caption: String? = null,
) {
    val engineWouldRefuse: Boolean = files.any { file -> file.status != RunFileStatus.Ok }
}
