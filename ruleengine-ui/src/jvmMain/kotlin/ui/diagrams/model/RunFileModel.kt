package ui.diagrams.model

/**
 * One rule file of the run with its rules in file order; [path] is the manifest-relative path, or null for the
 * unlabeled section of an edited All-files buffer. A file that is not [RunFileStatus.Ok] has no steps.
 */
data class RunFileModel(
    val path: String?,
    val steps: List<RunStepModel>,
    val status: RunFileStatus = RunFileStatus.Ok,
)
