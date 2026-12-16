package ui.workbench.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import ui.Bg
import ui.PrimaryBlue
import ui.TextSecondary
import ui.components.ModeTabs
import ui.components.WorkbenchButton
import ui.theme.LocalWindowSize
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ResponsiveDimens
import ui.workbench.model.InspectorItem
import ui.workbench.model.mode.RuleMode
import ui.workbench.model.workspace.Crumb

/**
 * C-10, the trail under the Rules area bar: where you are inside the rule, and what this mode offers next.
 *
 * Every crumb with a target is a link that selects what it names, except the last one below the rule: that
 * is where you are. The file (shown only with "All files") is text. Its end depends on the mode: the
 * Outline/Board switch in Visual (OQ-3 — it changes how one rule is drawn, so it sits with the scope it
 * draws rather than with the mode tabs), a pointer to the test target in Test, and the way back to Visual
 * everywhere else.
 *
 * The trail wraps rather than clips: a narrow window gets a two-line trail, never one whose last crumb —
 * the one that says what is being edited — is cut off.
 *
 * @param canGoUp  Something below the rule is selected, so `Esc` has a level to go up to. Only the
 *                 Visual workspace handles `Esc`, so only there does the trail say so.
 */
@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionNaming", "LongParameterList")
@Composable
fun ContextBar(
    crumbs: List<Crumb>,
    canGoUp: Boolean,
    ruleMode: RuleMode,
    onCrumb: (InspectorItem) -> Unit,
    onRuleModeChange: (RuleMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val visual = ruleMode == RuleMode.BUILDER || ruleMode == RuleMode.BOARD
    // `.bar` at ≤ 1350 narrows every bar's inline padding, the trail's included.
    val paddingH = if (ResponsiveDimens.isCompact(window = LocalWindowSize.current)) {
        CanvasDimens.BAR_PADDING_H_COMPACT
    } else {
        CanvasDimens.TRAIL_PADDING_H
    }
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .background(color = Bg)
            .padding(horizontal = paddingH, vertical = CanvasDimens.TRAIL_PADDING_V),
        horizontalArrangement = Arrangement.spacedBy(space = CanvasDimens.TRAIL_GAP),
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        crumbs.forEachIndexed { index, crumb ->
            if (index > 0) {
                // Drawn, not read: a screen reader moves from crumb button to crumb button.
                TrailText(text = "›", modifier = Modifier.clearAndSetSemantics {})
            }
            val target = crumb.target
            // The rule is always a link (workbench.js trail()); below it, the last crumb is where you are.
            val last = index == crumbs.lastIndex
            when {
                target != null && (!last || target is InspectorItem.Rule) -> {
                    TrailLink(text = crumb.label, onClick = { onCrumb(target) })
                }

                last && canGoUp && visual -> TrailText(text = "${crumb.label} · Esc to go up")
                else -> TrailText(text = crumb.label)
            }
        }
        Spacer(modifier = Modifier.weight(weight = 1f))
        TrailEnd(ruleMode = ruleMode, visual = visual, onRuleModeChange = onRuleModeChange)
    }
}

/** What the mode offers next, at the trail's end. */
@Suppress("FunctionNaming")
@Composable
private fun TrailEnd(ruleMode: RuleMode, visual: Boolean, onRuleModeChange: (RuleMode) -> Unit) {
    when {
        // No icons on this pair: "Board" is a thing to learn, and an unfamiliar glyph teaches nobody.
        visual -> ModeTabs(
            modes = CANVAS_TABS,
            current = ruleMode,
            label = { mode -> if (mode == RuleMode.BOARD) "Board" else "Outline" },
            onSelect = onRuleModeChange,
            subordinate = true,
        )

        ruleMode == RuleMode.TEST -> TrailText(text = "Test target is set below")
        else -> TrailLink(text = "Edit in Visual →", onClick = { onRuleModeChange(RuleMode.BUILDER) })
    }
}

/** `.trail button.link`: a C-01 flat button at the trail's size. */
@Suppress("FunctionNaming")
@Composable
private fun TrailLink(text: String, onClick: () -> Unit) {
    WorkbenchButton(
        onClick = onClick,
        modifier = Modifier,
        restColor = PrimaryBlue,
        bordered = false,
        paddingH = CanvasDimens.TRAIL_BUTTON_PADDING_H,
        paddingV = CanvasDimens.TRAIL_BUTTON_PADDING_V,
        minHeight = CanvasDimens.TRAIL_BUTTON_MIN_HEIGHT,
    ) { color ->
        Text(
            text = text,
            style = WorkbenchType.trailButton,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Suppress("FunctionNaming")
@Composable
private fun TrailText(text: String, modifier: Modifier = Modifier) {
    Text(text = text, style = WorkbenchType.small, color = TextSecondary, modifier = modifier)
}

private val CANVAS_TABS: List<RuleMode> = listOf(RuleMode.BUILDER, RuleMode.BOARD)
