package ui.builder.outline

import androidx.compose.ui.graphics.Color
import ruleengine.core.domain.dto.RuleBranch
import ui.AccentGreen
import ui.AccentOrange
import ui.TextMuted

/** The rail colour of a section or lane: the branch tag's colour, with Else in the muted neutral. */
internal fun branchAccent(branch: RuleBranch): Color {
    return when (branch) {
        RuleBranch.THEN -> AccentGreen
        RuleBranch.ELSE -> TextMuted
        RuleBranch.NOT_EXISTS -> AccentOrange
    }
}
