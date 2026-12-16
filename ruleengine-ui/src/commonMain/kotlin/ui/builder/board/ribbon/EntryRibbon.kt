package ui.builder.board.ribbon

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import ui.AccentCyan
import ui.TextPrimary
import ui.TextSecondary
import ui.builder.board.ribbon.model.RibbonCard
import ui.builder.board.ribbon.model.RibbonGroup
import ui.components.WorkbenchButton
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.workbench.workspace.filter.NavigatorFilter

/**
 * C-19 ribbon: the run along the top — every rule in the order it is evaluated, one card per rule.
 *
 * This is what no other view shows at a glance next to the rule: evaluation order decides whether a `$variable` is
 * set when it is read and what a `stop` cuts off. A card reads "NN · id" over "file · badges", the navigator's
 * badges (reads, sets, stop, code only), or "—" when there are none. A card whose rule takes part in the lit
 * variable's flow shows its badge line in [AccentCyan].
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun EntryRibbon(
    groups: List<RibbonGroup>,
    selectedRuleId: String,
    highlighted: VariableFlow.Flow?,
    onSelectRule: (relativePath: String, ruleId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val badges = remember(groups) { NavigatorFilter.badgesByOrdinal(groups = groups) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(state = rememberScrollState())
            .padding(bottom = CanvasDimens.RIBBON_PADDING_BOTTOM)
            // Every card as tall as the tallest, as the prototype's flex row stretches them. Heights only: the
            // widths are stated (see RibbonFileGroup).
            .height(intrinsicSize = IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(space = CanvasDimens.RIBBON_GAP),
        verticalAlignment = Alignment.Top,
    ) {
        groups.filter { group -> group.cardCount > 0 }.forEach { group ->
            RibbonFileGroup(
                group = group,
                badges = badges,
                selectedRuleId = selectedRuleId,
                highlighted = highlighted,
                onSelectRule = { ruleId -> onSelectRule(group.relativePath, ruleId) },
            )
        }
    }
}

/**
 * One file's cards.
 *
 * **The width is stated, not measured** — `n × card + (n − 1) × gap`. The HTML prototype of this ribbon painted its
 * cards on top of each other in two of three browser engines: the group was a shrinkable flex child, and each engine
 * computed a different intrinsic width for it. `Row` with `horizontalScroll` and intrinsically-sized children has
 * the same failure mode, and it fails the same silently. The card count is data on [RibbonGroup], so the width is
 * arithmetic, and there is nothing for a measuring pass to get wrong.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun RibbonFileGroup(
    group: RibbonGroup,
    badges: Map<Int, List<String>>,
    selectedRuleId: String,
    highlighted: VariableFlow.Flow?,
    onSelectRule: (String) -> Unit,
) {
    val n = group.cardCount
    val statedWidth: Dp = CanvasDimens.RIBBON_CARD_MAX * n + CanvasDimens.RIBBON_GAP * (n - 1)
    val fileName = group.relativePath.substringAfterLast(delimiter = '/')
    Row(
        modifier = Modifier.width(width = statedWidth).fillMaxHeight(),
        horizontalArrangement = Arrangement.spacedBy(space = CanvasDimens.RIBBON_GAP),
    ) {
        group.cards.forEach { card ->
            RuleCard(
                card = card,
                meta = "$fileName · ${badges[card.ordinal].orEmpty().joinToString(separator = " · ").ifEmpty { "—" }}",
                selected = card.ruleId == selectedRuleId,
                lit = highlighted?.touches(ordinal = card.ordinal) == true,
                onSelect = { onSelectRule(card.ruleId) },
            )
        }
    }
}

/**
 * C-01 card: "NN · id" (at most [TITLE_LINES]) over the `small` meta line (at most [META_LINES]), `on` while selected.
 * Both wrap, then ellipsise; the full text stays in the accessible name and in the navigator.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun RuleCard(card: RibbonCard, meta: String, selected: Boolean, lit: Boolean, onSelect: () -> Unit) {
    WorkbenchButton(
        onClick = onSelect,
        modifier = Modifier.width(width = CanvasDimens.RIBBON_CARD_MAX).fillMaxHeight(),
        restColor = TextPrimary,
        on = selected,
        alignment = Alignment.Start,
    ) { color ->
        Column(modifier = Modifier.weight(weight = 1f)) {
            Text(
                text = "${card.ordinal.toString().padStart(length = 2, padChar = '0')} · ${card.ruleId}",
                style = WorkbenchType.button,
                color = color,
                maxLines = TITLE_LINES,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = meta,
                style = WorkbenchType.small,
                color = if (lit) AccentCyan else TextSecondary,
                maxLines = META_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The title and the meta line each wrap once, as the prototype's card text does, then ellipsise. */
private const val TITLE_LINES = 2
private const val META_LINES = 2
