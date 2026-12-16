package ui.workbench.model.workspace

/**
 * A `$` variable an earlier rule publishes, with the rule that publishes it first.
 *
 * @param name           The DSL spelling, `$` included.
 * @param producerRuleId The first rule in run order that sets or adds to it.
 * @param producerFile   That rule's file relative to the manifest; `null` when the rule lives in the open
 *   buffer that holds no single file (the whole entry, or a buffer without a manifest).
 */
data class EarlierVariable(
    val name: String,
    val producerRuleId: String,
    val producerFile: String?,
)
