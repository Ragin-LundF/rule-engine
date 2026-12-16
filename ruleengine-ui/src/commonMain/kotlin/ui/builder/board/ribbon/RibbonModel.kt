package ui.builder.board.ribbon

import ui.builder.board.ribbon.model.RibbonCard
import ui.builder.board.ribbon.model.RibbonGroup
import ui.builder.model.BuilderRule
import ui.workbench.model.catalog.RuleTreeFile

/**
 * Builds the ribbon from the rules already loaded, in the order they run.
 *
 * All of this is derived. The board holds no state of its own about the run — it reads the same
 * `BuilderRule` list and the same file grouping the tree panel uses, so the ribbon cannot disagree with
 * the rule the canvas below it is showing. Anything the board needed to remember separately would be a
 * second source of truth about evaluation order, which is the one thing the board exists to show.
 */
object RibbonModel {

    /**
     * The groups, in manifest order, with ordinals running continuously across files.
     *
     * Continuous numbering is deliberate: the ordinal is the rule's position in the *run*, and the run
     * does not restart at each file. Numbering per file would make `⊘` on rule 3 of file 1 look like it
     * stops three rules rather than everything after it.
     */
    fun groups(files: List<RuleTreeFile>, rules: List<BuilderRule>): List<RibbonGroup> {
        val byId = rules.associateBy { rule -> ruleIdOf(rule = rule) }
        var ordinal = 0

        return files.map { file ->
            RibbonGroup(
                relativePath = file.relativePath,
                cards = file.rules.map { catalogRule ->
                    ordinal++
                    cardFor(ordinal = ordinal, ruleId = catalogRule.id, rule = byId[catalogRule.id])
                },
            )
        }
    }

    private fun ruleIdOf(rule: BuilderRule): String = when (rule) {
        is BuilderRule.Supported -> rule.id
        is BuilderRule.Unsupported -> rule.id
        BuilderRule.None -> ""
    }

    /**
     * The card for one rule.
     *
     * Reads and sets come from the parse (core's `VariableUsage`, carried on `BuilderRule`), so
     * a rule the Builder cannot render still shows its full variable flow. Such a rule still gets a card:
     * leaving it out would make the ribbon claim an evaluation order that skips it.
     */
    private fun cardFor(ordinal: Int, ruleId: String, rule: BuilderRule?): RibbonCard {
        return when (rule) {
            is BuilderRule.Supported -> RibbonCard(
                ordinal = ordinal,
                ruleId = ruleId,
                reads = rule.reads,
                sets = rule.writes,
                ownResolvedReads = rule.ownResolvedReads,
                halts = rule.stopOnThen || rule.stopOnElse || rule.stopOnNotExists,
                locked = false,
            )

            is BuilderRule.Unsupported -> RibbonCard(
                ordinal = ordinal,
                ruleId = ruleId,
                reads = rule.reads,
                sets = rule.writes,
                ownResolvedReads = rule.ownResolvedReads,
                halts = false,
                locked = true,
            )

            BuilderRule.None, null -> RibbonCard(
                ordinal = ordinal,
                ruleId = ruleId,
                reads = emptyList(),
                sets = emptyList(),
                halts = false,
                locked = true,
            )
        }
    }
}
