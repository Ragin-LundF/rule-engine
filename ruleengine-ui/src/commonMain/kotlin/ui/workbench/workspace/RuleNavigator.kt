package ui.workbench.workspace

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Divider
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import ui.Bg
import ui.BorderColor
import ui.PrimaryBlue
import ui.TextPrimary
import ui.TextSecondary
import ui.builder.board.ribbon.RibbonModel
import ui.builder.board.ribbon.model.RibbonCard
import ui.builder.board.ribbon.model.RibbonGroup
import ui.builder.components.row.PlainTextField
import ui.builder.model.BuilderRule
import ui.components.InfoChip
import ui.components.TinyButton
import ui.components.WithTooltip
import ui.components.WorkbenchButton
import ui.components.header.CompactName
import ui.components.icons.WorkbenchIcon
import ui.components.icons.WorkbenchIcons
import ui.components.style.startAccentBar
import ui.theme.LocalWindowSize
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.ResponsiveDimens
import ui.theme.dimens.ShellDimens
import ui.workbench.model.catalog.RuleTreeFile
import ui.workbench.model.mode.AppArea
import ui.workbench.workspace.filter.NavigatorFilter

/**
 * C-07, the navigator: every rule of the entry in the order it runs, and what passes between them.
 *
 * Each rule carries `↓ reads`, `↑ sets` and `Stops run`, which is the whole of what one rule can do to another.
 * The numbering runs across files because the run does not restart at a file, and it is the number the
 * context bar uses. A read with no earlier setter carries `⚠`: the rule parses and runs, and silently never
 * fires. Search only filters ([NavigatorFilter]); a selected rule it hides is named, with a way back.
 *
 * Built on [RibbonModel] — the board's own derivation — so the two cannot give different answers about the
 * same rules. Its width comes from the window and counts the 1 dp line the caller draws after it.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
fun RuleNavigator(
    files: List<RuleTreeFile>,
    rules: List<BuilderRule>,
    selectedRuleId: String?,
    onRuleSelected: (relativePath: String, ruleId: String) -> Unit,
    onAddRule: () -> Unit,
    onCollapse: () -> Unit,
    onShowArea: (AppArea) -> Unit,
    modifier: Modifier = Modifier,
    collapseFocus: FocusRequester = remember { FocusRequester() },
) {
    val groups = remember(files, rules) { RibbonModel.groups(files = files, rules = rules) }
    val descriptions = remember(rules) {
        rules.filterIsInstance<BuilderRule.Supported>().associate { rule -> rule.id to rule.description }
    }
    val badges = remember(groups) { NavigatorFilter.badgesByOrdinal(groups = groups) }
    var query by remember { mutableStateOf(value = "") }
    val shown = remember(groups, descriptions, badges, query) {
        NavigatorFilter.filter(groups = groups, descriptions = descriptions, badges = badges, query = query)
    }
    val searching = query.isNotBlank()
    val searchFocus = remember { FocusRequester() }

    Column(
        modifier = modifier
            .width(width = ResponsiveDimens.navigatorWidth(window = LocalWindowSize.current) - ControlDimens.BORDER)
            .fillMaxHeight()
            .testTag(tag = WorkspaceLayout.NAVIGATOR_TAG)
            .verticalScroll(state = rememberScrollState())
            .padding(horizontal = ShellDimens.NAV_PADDING_H, vertical = ShellDimens.NAV_PADDING_V),
    ) {
        NavigatorHeader(
            ruleCount = groups.sumOf { group -> group.cardCount },
            onAddRule = onAddRule,
            onCollapse = onCollapse,
            collapseFocus = collapseFocus,
        )
        SearchField(
            query = query,
            onQueryChange = { typed -> query = typed },
            result = if (searching) searchResultText(shown = shown) else null,
            focus = searchFocus,
        )
        if (searching) {
            HiddenSelectionNotice(
                selected = groups.cardOf(ruleId = selectedRuleId),
                shown = shown,
                onClearSearch = {
                    query = ""
                    // The button goes with the notice; focus would otherwise be lost.
                    searchFocus.requestFocus()
                },
            )
        }
        RuleList(
            groups = groups,
            shown = shown,
            badges = badges,
            searching = searching,
            selectedRuleId = selectedRuleId,
            onRuleSelected = onRuleSelected,
            onShowArea = onShowArea,
        )
        Legend(onEditFileOrder = { onShowArea(AppArea.MANIFEST) })
    }
}

/** The files and their rules; while [searching], every file with a match is open. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun RuleList(
    groups: List<RibbonGroup>,
    shown: List<RibbonGroup>,
    badges: Map<Int, List<String>>,
    searching: Boolean,
    selectedRuleId: String?,
    onRuleSelected: (relativePath: String, ruleId: String) -> Unit,
    onShowArea: (AppArea) -> Unit,
) {
    val collapsedFiles = remember { mutableStateMapOf<String, Boolean>() }
    when {
        groups.isEmpty() -> EmptyNotice(
            text = "No rules to show yet.",
            link = "Open a project or sample",
            onLink = { onShowArea(AppArea.SAMPLES) },
        )

        shown.isEmpty() -> EmptyNotice(text = NavigatorFilter.NO_MATCH)
        else -> shown.forEach { group ->
            val open = searching || collapsedFiles[group.relativePath] != true
            FileHeader(
                group = group,
                siblings = groups.map { other -> other.relativePath },
                open = open,
                onToggle = { collapsedFiles[group.relativePath] = collapsedFiles[group.relativePath] != true },
            )
            if (open) {
                group.cards.forEach { card ->
                    RuleEntry(
                        card = card,
                        badges = badges[card.ordinal].orEmpty(),
                        selected = card.ruleId == selectedRuleId,
                        onClick = { onRuleSelected(group.relativePath, card.ruleId) },
                    )
                }
            }
        }
    }
}

@Suppress("FunctionNaming")
@Composable
private fun NavigatorHeader(
    ruleCount: Int,
    onAddRule: () -> Unit,
    onCollapse: () -> Unit,
    collapseFocus: FocusRequester,
) {
    // `.row.between`: "+ Rule" sits in the free space between the title and the fold button.
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = "Run order", style = WorkbenchType.h2, color = TextPrimary, maxLines = 1)
            InfoChip(label = "$ruleCount")
        }
        TinyButton(text = "+ Rule", onClick = onAddRule)
        // Folded away entirely; the area bar's `☰ Rules` brings it back (Q-581).
        TinyButton(
            text = "Collapse rule list",
            icon = WorkbenchIcons.Back,
            onClick = onCollapse,
            modifier = Modifier.focusRequester(focusRequester = collapseFocus),
        )
    }
}

/** The search field; its name carries [result]: Compose Desktop reads neither live regions nor state text. */
@Suppress("FunctionNaming")
@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, result: String?, focus: FocusRequester) {
    PlainTextField(
        value = query,
        placeholder = "Find rule, file or \$variable",
        onValueChange = onQueryChange,
        background = Bg,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = ShellDimens.NAV_SEARCH_MARGIN_V)
            .focusRequester(focusRequester = focus)
            .semantics {
                contentDescription = result?.let { text -> "Find a rule, $text" } ?: "Find a rule"
            },
    )
}

/** Search keeps the selection; when it hides the selected rule, say so rather than let it vanish. */
@Suppress("FunctionNaming")
@Composable
private fun HiddenSelectionNotice(selected: RibbonCard?, shown: List<RibbonGroup>, onClearSearch: () -> Unit) {
    if (selected == null || shown.cardOf(ruleId = selected.ruleId) != null) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Selected rule ${ordinalText(card = selected)} · ${selected.ruleId} is hidden by the filter",
            style = WorkbenchType.small,
            color = TextSecondary,
            modifier = Modifier.weight(weight = 1f),
        )
        TinyButton(text = "Clear search", onClick = onClearSearch)
    }
}

/**
 * `p.pad`; the search field's name says the same, but desktop reads a changed name only on the next
 * focus, so a search that empties the list is not announced while typing.
 */
@Suppress("FunctionNaming")
@Composable
private fun EmptyNotice(text: String, link: String? = null, onLink: () -> Unit = {}) {
    Column(modifier = Modifier.fillMaxWidth().padding(all = ControlDimens.PAD)) {
        Text(text = text, style = WorkbenchType.body, color = TextSecondary)
        link?.let { label -> TinyButton(text = label, onClick = onLink) }
    }
}

/** `.file`: a flat full-width button that folds the file's rules; its tooltip is the full path. */
@Suppress("FunctionNaming")
@Composable
private fun FileHeader(group: RibbonGroup, siblings: List<String>, open: Boolean, onToggle: () -> Unit) {
    WithTooltip(
        text = group.relativePath,
        modifier = Modifier.fillMaxWidth().padding(top = ShellDimens.NAV_FILE_MARGIN_TOP),
    ) {
        WorkbenchButton(
            onClick = onToggle,
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    val fold = if (open) "expanded" else "collapsed"
                    contentDescription = "${group.relativePath}, ${rulesText(count = group.cardCount)}, $fold"
                },
            restColor = TextSecondary,
            bordered = false,
            paddingH = ShellDimens.NAV_FILE_PADDING,
            paddingV = ShellDimens.NAV_FILE_PADDING,
            alignment = Alignment.Start,
        ) { color ->
            WorkbenchIcon(
                icon = if (open) WorkbenchIcons.Down else WorkbenchIcons.Next,
                contentDescription = null,
                tint = color,
            )
            WorkbenchIcon(icon = WorkbenchIcons.File, contentDescription = null, tint = color)
            Text(
                text = CompactName.of(path = group.relativePath, siblings = siblings),
                style = WorkbenchType.trailButton,
                color = color,
                maxLines = 1,
                modifier = Modifier.weight(weight = 1f),
            )
            Text(text = "${group.cardCount}", style = WorkbenchType.trailButton, color = color, maxLines = 1)
        }
    }
}

/** `.navRule`: ordinal, id and the meta line; selected adds the start bar and the bolder id. */
@Suppress("FunctionNaming")
@Composable
private fun RuleEntry(card: RibbonCard, badges: List<String>, selected: Boolean, onClick: () -> Unit) {
    val compact = ResponsiveDimens.isCompact(window = LocalWindowSize.current)
    WorkbenchButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = ShellDimens.NAV_RULE_MARGIN_V)
            .semantics { this.selected = selected },
        restColor = TextPrimary,
        bordered = false,
        on = selected,
        paddingH = if (compact) ShellDimens.NAV_RULE_PADDING_H_COMPACT else ShellDimens.NAV_RULE_PADDING_H,
        paddingV = ShellDimens.NAV_RULE_PADDING_V,
        alignment = Alignment.Start,
        inside = if (selected) Modifier.startAccentBar() else Modifier,
    ) { color ->
        Row(horizontalArrangement = Arrangement.spacedBy(space = ShellDimens.NAV_RULE_GAP)) {
            Text(
                text = ordinalText(card = card),
                style = WorkbenchType.num,
                color = if (selected) PrimaryBlue else TextSecondary,
                maxLines = 1,
            )
            Column(modifier = Modifier.weight(weight = 1f)) {
                Text(
                    text = card.ruleId,
                    style = if (selected) WorkbenchType.navRuleSelected else WorkbenchType.navRule,
                    color = color,
                )
                if (badges.isNotEmpty()) {
                    Text(
                        text = badges.joinToString(separator = " · "),
                        style = WorkbenchType.navRuleMeta,
                        color = color,
                        modifier = Modifier
                            .padding(top = ShellDimens.NAV_RULE_META_TOP)
                            .semantics { contentDescription = spokenBadges(badges = badges) },
                    )
                }
            }
        }
    }
}

/** Divider, the arrow legend, and the way to the manifest's file order, which is the run order between files. */
@Suppress("FunctionNaming")
@Composable
private fun Legend(onEditFileOrder: () -> Unit) {
    Spacer(modifier = Modifier.height(height = ControlDimens.BLOCK_GAP))
    Divider(color = BorderColor)
    val compact = ResponsiveDimens.isCompact(window = LocalWindowSize.current)
    Text(
        text = "↑ Sets a variable   ↓ Reads it\nRules run from top to bottom.",
        style = WorkbenchType.small,
        color = TextPrimary,
        modifier = Modifier
            .padding(
                horizontal = if (compact) CanvasDimens.SECTION_PADDING_COMPACT else CanvasDimens.SECTION_PADDING_H,
                vertical = if (compact) CanvasDimens.SECTION_PADDING_COMPACT else CanvasDimens.SECTION_PADDING_V,
            )
            .semantics {
                contentDescription = "Up arrow: sets a variable. Down arrow: reads it. Rules run from top to bottom."
            },
    )
    TinyButton(text = "Edit file order →", onClick = onEditFileOrder)
}

private fun rulesText(count: Int): String {
    return if (count == 1) "1 rule" else "$count rules"
}

private fun searchResultText(shown: List<RibbonGroup>): String {
    val count = shown.sumOf { group -> group.cardCount }
    return if (count == 0) NavigatorFilter.NO_MATCH else "${rulesText(count = count)} shown"
}

private fun ordinalText(card: RibbonCard): String {
    return card.ordinal.toString().padStart(length = 2, padChar = '0')
}

private fun List<RibbonGroup>.cardOf(ruleId: String?): RibbonCard? {
    return asSequence().flatMap { group -> group.cards }.firstOrNull { card -> card.ruleId == ruleId }
}

/** The meta line for a screen reader: the arrows and `⚠` are symbols, so they are said in words. */
private fun spokenBadges(badges: List<String>): String {
    return badges.joinToString(separator = ", ") { badge ->
        badge.replace(oldValue = NavigatorFilter.READS, newValue = "reads ")
            .replace(oldValue = NavigatorFilter.SETS, newValue = "sets ")
            .replace(oldValue = " ⚠", newValue = ", nothing earlier sets it")
    }
}
