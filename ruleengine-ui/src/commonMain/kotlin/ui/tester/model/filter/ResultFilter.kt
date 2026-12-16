package ui.tester.model.filter

import ui.tester.model.RuleMatchStatus
import ui.tester.model.RuleResult

/**
 * The seven filters of a run's rule list. Each shows exactly the results of one [status]; [ALL] shows every
 * result, so the other six counts always add up to its count.
 */
enum class ResultFilter(val label: String, private val status: RuleMatchStatus?) {
    ALL(label = "All", status = null),
    MATCHED(label = "Matched", status = RuleMatchStatus.MATCHED),
    ELSE(label = "Else", status = RuleMatchStatus.ELSE_MATCHED),
    NOT_EXISTS(label = "Not exists", status = RuleMatchStatus.NOT_EXISTS_MATCHED),
    PARTIAL(label = "Partial", status = RuleMatchStatus.PARTIAL),
    NO_MATCH(label = "No match", status = RuleMatchStatus.NO_MATCH),
    NOT_EVALUATED(label = "Not evaluated", status = RuleMatchStatus.NOT_EVALUATED),
    ;

    fun admits(result: RuleResult): Boolean {
        return status == null || result.status == status
    }
}
