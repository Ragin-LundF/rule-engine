package ui.builder

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import ui.builder.model.BuilderRule
import ui.builder.model.mutable.BuilderEditorState
import ui.findRuleBlockRange
import ui.findRuleHeader
import ui.renameRuleHeader
import ui.replaceRuleDslBlock

/** Why a Builder edit was not written: the rule's text changed in Code after the state was built. */
internal const val STALE_EDIT_REFUSAL =
    "Not applied: the rule text changed in Code since Visual read it. Visual shows the text again."

/** Why a rule whose text does not parse is read-only in Visual; Checks names the error. */
internal const val UNPARSABLE_REASON =
    "The rule text does not parse, so Visual cannot show it. Fix it in Code; Checks shows where."

/**
 * The Builder's per-rule editor states, which rule is selected, and the edits that change both.
 *
 * Text is reached through [ruleText] / [onRuleTextChange] rather than held here: the buffer belongs
 * to the editor screen, and renaming or adding a rule has to rewrite it.
 *
 * State is exposed as Compose [MutableState] rather than flows for the same reason as
 * `RuleTestController`: the caller reads it during composition, and a coroutine hop would show one
 * frame of the previous selection.
 *
 * **The two sync entry points must stay two separate effects at the call site, in the order
 * [syncSelection] then [rebuildStateMap].** Compose applies effects in declaration order, and that
 * order decides whether [activeState] resolves against the old or the new map on the first frame
 * after a parse. Merging them into one call changes what the Builder shows.
 */
internal class BuilderRulesController(
    private val ruleText: () -> String,
    private val onRuleTextChange: (String) -> Unit,
) {

    val stateMap: MutableState<Map<String, BuilderEditorState>> = mutableStateOf(value = emptyMap())

    val selectedId: MutableState<String> = mutableStateOf(value = "")

    /**
     * A rule that has been added or renamed but whose DSL has not been re-parsed yet.
     *
     * Without it, the selection sync would run against the old parse and snap the selection back to
     * whatever was selected before the rule was added.
     */
    val pendingId: MutableState<String> = mutableStateOf(value = "")

    /**
     * Each rule's block as it stood when its state last matched the buffer (built from a parse, or written by
     * the Builder). A Builder write is refused when the block has changed since: the state no longer shows the
     * text, and writing it would put an older rule over what the user typed.
     */
    private val syncedBlocks = mutableMapOf<String, String>()

    /** The rules of the last [rebuildStateMap], to put a refused state back. */
    private var lastRules: List<BuilderRule> = emptyList()

    /**
     * The state for the selected rule, or a fresh empty one.
     *
     * Deliberately not memoised: the fallback is rebuilt on every read so edits made against a
     * missing selection cannot accumulate in a shared object.
     */
    fun activeState(): BuilderEditorState {
        return stateMap.value[selectedId.value] ?: BuilderEditorState.fromBuilderRule(rule = BuilderRule.None)
    }

    /** Keeps the selection pointing at something that still exists after a re-parse. */
    fun syncSelection(rules: List<BuilderRule>, preferredId: String?) {
        val available = rules.mapNotNull { it.ruleId().takeIf { id -> id.isNotBlank() } }
        selectedId.value = when {
            pendingId.value.isNotBlank() && pendingId.value in available -> {
                val id = pendingId.value
                pendingId.value = ""
                id
            }

            pendingId.value.isNotBlank() -> pendingId.value // not yet parsed, keep waiting
            selectedId.value in available -> selectedId.value // keep current selection
            preferredId != null && preferredId in available -> preferredId
            available.isNotEmpty() -> available.first()
            else -> selectedId.value // don't clear when parse temporarily fails
        }
    }

    /**
     * Rebuilds the per-rule states from a fresh parse.
     *
     * A state is kept only when it still matches the rule it was built from; it is rebuilt when the
     * rule appeared, changed lock kind, or the buffer no longer contains the DSL the state would
     * generate — which is how an edit made in Code mode reaches the Builder. States for rules that
     * are not in [rules] yet are carried over, so a just-added rule survives until its text parses.
     *
     * A carried state whose text is gone while the buffer does not parse becomes read-only: showing (and
     * writing back) the last rule that parsed would hide what the text now says.
     */
    fun rebuildStateMap(rules: List<BuilderRule>) {
        val newMap = mutableMapOf<String, BuilderEditorState>()
        val currentFullText = ruleText()

        rules.forEach { rule ->
            val ruleId = rule.ruleId()
            val existing = stateMap.value[ruleId]
            val shouldReset = existing == null ||
                    existing.isLocked != rule.isLocked() ||
                    isBuilderStateStale(existing = existing, currentFullText = currentFullText) ||
                    hasMixedJoins(nodes = existing.conditionNodes)
            newMap[ruleId] = if (shouldReset) BuilderEditorState.fromBuilderRule(rule = rule) else existing
        }
        val parsed = rules.any { rule -> rule.ruleId().isNotBlank() }
        if (parsed) rules.forEach { rule -> markSynced(ruleId = rule.ruleId()) }
        lastRules = rules
        stateMap.value.forEach { (id, existingState) ->
            if (id in newMap) return@forEach
            val unparsable = !parsed && isBuilderStateStale(existing = existingState, currentFullText = currentFullText)
            newMap[id] = if (unparsable) unparsableState(ruleId = id) else existingState
        }
        stateMap.value = newMap
    }

    private fun unparsableState(ruleId: String): BuilderEditorState {
        return BuilderEditorState.fromBuilderRule(
            rule = BuilderRule.Unsupported(
                id = ruleId,
                reason = UNPARSABLE_REASON,
                reads = emptyList(),
                writes = emptyList(),
                ownResolvedReads = emptyList(),
            ),
        )
    }

    fun select(ruleId: String) {
        selectedId.value = ruleId
    }

    /** Marks [ruleId] as the selection to adopt once the buffer parses again. */
    fun selectWhenParsed(ruleId: String) {
        pendingId.value = ruleId
    }

    /**
     * Renames a rule and, when [description] is given, rewrites its description too — as one text change.
     *
     * The rename carries the whole editor state over and touches only the quoted id in the rule's own
     * header (not a mention in a comment or string), so a locked rule stays locked and its text is never
     * regenerated; a locked rule's [description] is ignored. The description is written under [oldId]
     * first, while the block can still be found by it, then the header moves.
     *
     * Returns why nothing changed, or null when the edit was applied. Every check runs before the text or
     * the state is touched, so a refusal never leaves half an edit behind: a blank or taken id, and a
     * buffer with no header for [oldId] (moving the state without the text would make the next edit append
     * a second rule).
     */
    fun rename(oldId: String, newId: String, description: String? = null): String? {
        val currentText = ruleText()
        val oldState = stateMap.value[oldId]
        val refusal = renameRefusal(oldId = oldId, newId = newId, rewritesBlock = description != null)
        if (refusal != null || oldState == null) return refusal

        val described = describedText(text = currentText, state = oldState, description = description)
        if (newId == oldId) {
            if (described != currentText) onRuleTextChange(described)
            markSynced(ruleId = oldId)
            return null
        }
        val renamedText = renameRuleHeader(fullText = described, oldId = oldId, newId = newId)
            ?: return "The rule \"$oldId\" is not in the text any more. Check it in Code mode."
        stateMap.value = stateMap.value.toMutableMap().apply {
            remove(oldId)
            put(newId, BuilderEditorState.renamed(state = oldState, newId = newId))
        }
        selectedId.value = newId
        pendingId.value = newId
        onRuleTextChange(renamedText)
        syncedBlocks.remove(key = oldId)
        markSynced(ruleId = newId)
        return null
    }

    private fun renameRefusal(oldId: String, newId: String, rewritesBlock: Boolean): String? {
        val currentText = ruleText()
        return when {
            newId.isBlank() -> "Enter a rule ID."
            newId != oldId && findRuleHeader(fullText = currentText, ruleId = newId) != null ->
                "Another rule already uses the ID \"$newId\"."
            stateMap.value[oldId] == null || findRuleHeader(fullText = currentText, ruleId = oldId) == null ->
                "The rule \"$oldId\" is not in the text any more. Check it in Code mode."
            rewritesBlock && isOutOfSync(ruleId = oldId) -> STALE_EDIT_REFUSAL
            else -> null
        }
    }

    /** [text] with [state]'s block regenerated for [description]; unchanged for a locked rule or no change. */
    private fun describedText(text: String, state: BuilderEditorState, description: String?): String {
        if (description == null || state.isLocked || description == state.description) return text
        state.description = description
        val dsl = BuilderToRuleDsl.generate(state = state) ?: return text
        return replaceRuleDslBlock(fullText = text, ruleId = state.ruleId, newRuleDsl = dsl)
    }

    /** Appends an empty rule and selects it. */
    fun add() {
        val newId = generateUniqueRuleId(existingIds = stateMap.value.keys)
        val newState = BuilderEditorState.fromBuilderRule(
            rule = BuilderRule.Supported(id = newId, conditionNodes = emptyList(), actions = emptyList()),
        )
        stateMap.value = stateMap.value + mapOf(newId to newState)
        selectedId.value = newId
        pendingId.value = newId

        val skeleton = listOf("", """rule "$newId" {""", "  when", "  then", "}").joinToString(separator = "\n")
        val current = ruleText()
        onRuleTextChange(if (current.isBlank()) skeleton.trimStart() else current + skeleton)
        markSynced(ruleId = newId)
    }

    /**
     * Replaces only the selected rule's block in the buffer, leaving the other rules intact.
     *
     * Returns why nothing was written, or null. A rule whose block changed since its state last matched it is
     * refused and its state rebuilt from the last parse (read-only while the text does not parse).
     */
    fun applyDsl(ruleId: String, newDsl: String): String? {
        if (isOutOfSync(ruleId = ruleId)) {
            rebuildStateMap(rules = lastRules)
            return STALE_EDIT_REFUSAL
        }
        onRuleTextChange(replaceRuleDslBlock(fullText = ruleText(), ruleId = ruleId, newRuleDsl = newDsl))
        markSynced(ruleId = ruleId)
        return null
    }

    /** A rule never synced (a state made outside a parse) is not refused. */
    private fun isOutOfSync(ruleId: String): Boolean {
        val synced = syncedBlocks[ruleId] ?: return false
        return synced != blockOf(text = ruleText(), ruleId = ruleId)
    }

    private fun markSynced(ruleId: String) {
        val block = blockOf(text = ruleText(), ruleId = ruleId)
        if (block == null) syncedBlocks.remove(key = ruleId) else syncedBlocks[ruleId] = block
    }

    private fun blockOf(text: String, ruleId: String): String? {
        return findRuleBlockRange(fullText = text, ruleId = ruleId)?.let { range -> text.substring(range = range) }
    }
}
