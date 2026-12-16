package ui.diagrams.model

import ui.builder.model.BuilderRule

/** One rule of the run: its place in the engine's order across all files, and the rule as the Builder reads it. */
data class RunStepModel(
    val number: Int,
    val rule: BuilderRule,
)
