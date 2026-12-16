# ruleengine-ui Instructions

Use this file when touching `ruleengine-ui`, UI source sets, Compose code, autocomplete, or syntax highlighting.

## Platform targets

`ruleengine-ui` is a Kotlin Multiplatform module with a single `jvm()` target and two source sets:

- `commonMain`: `expect` declarations for platform operations such as file pickers, clipboard, and `@Composable expect fun RuleEditor()`.
- `jvmMain`: `actual` implementations for JVM desktop using Compose for Desktop.

A browser/JS target is explicitly out of scope. Do not add `expect`/`actual` indirection for its own sake.

## Source-set rules

- Put shared Composable logic and shared state in `commonMain`.
- Put only platform-specific I/O or platform API calls in `jvmMain` `actual` implementations.
- Do not duplicate shared UI state or business rules across platform source sets.

## Package layout

Each feature package (`ui.builder`, `ui.tester`, `ui.project`, `ui.workbench`, `ui.diagrams`, `ui.yaml`, `ui.dsl`, …) is organised the same way:

| Package | Holds |
|---|---|
| `ui.<feature>` | Composables, controllers, services, mappers — anything with behavior. |
| `ui.<feature>.model` | Every model and enum of that feature. See the Models and DTOs rules in `coding-guidelines.md`. |
| `ui.<feature>.<role>` | Further behavior groups when the feature package exceeds 8 files: `ui.workbench.areas`, `ui.builder.outline`, `ui.builder.board`, `ui.builder.inspector`. |
| `ui.<feature>.model.<group>` | Model groups when `model` itself exceeds 8 files: `ui.workbench.model.mode`, `ui.project.model.dialog`. |

- A new data class or enum goes in `model`, never beside the composable that uses it.
- `ui.components` holds only cross-feature Compose widgets — nothing feature-specific.
- Keep at most 8 files per directory.
- `RuleEditor` and the other `actual` declarations must stay in package `ui` in `jvmMain`, matching their `expect` in `commonMain`.

## Architecture & Constraints

### Kotlin Multiplatform (KMP) Boundaries
- **Logic/UI Separation:** All business logic, state calculation, and DSL parsing MUST reside in `commonMain` or `ruleengine-core`. `jvmMain` should only contain `actual` implementations for platform-specific APIs (File I/O, Clipboard, Window management).
- **No Core Leaks:** Avoid importing `ruleengine-core` implementation details (like private internal engine classes) directly into UI components. UI should interact with the engine via high-level, stable interfaces.

### State Management & Unidirectional Data Flow (UDF)
- **State Ownership:** UI state must be hosted in ViewModels (or equivalent state holders) in `commonMain`. 
- **Flow Pattern:** Use `StateFlow` for exposing state to Composables. Composables should be "dumb" and only emit events via lambdas (e.g., `onRuleChanged: (String) -> Unit`).
- **Concurrency:** All UI state mutations must be performed on `Dispatchers.Main`. Use `viewModelScope` for launching coroutines.

### Error & Diagnostic Handling
- **Non-Fatal Errors:** Validation issues (e.g., syntax errors in a rule) must be treated as data (list of `ValidationDiagnostic`) and rendered as UI overlays/decorations. They should **not** throw exceptions that crash the UI.
- **Fatal Errors:** Unrecoverable errors (e.g., failed schema loading) should be caught at the platform level and displayed via a standard "Error Dialog" component.

## UI design system
- Colours, sizes and type are tokens in `ui/theme` (`AppPalette` via `LightPalette` / `DarkPalette`,
  `dimens`, `BrandColors`, `WorkbenchType`); `ui.Theme` only holds the named colour getters on top of them. The
  values and their meaning are in `.plan/ui-redesign/design-tokens.md`.
- **Redesigned composables use tokens only.** No `Color(0x...)`, no raw `dp`/`sp` literals — take a named colour
  (`PrimaryBlue`, `AccentOrange`, `TextSecondary`, …) or a `dimens` constant. A new value becomes a token first.
- Screen-reader state: the Compose Desktop accessibility bridge never reads `stateDescription` or
  `liveRegion`. For an on/off control use `toggleableState` or `selected`; otherwise put the state into
  the content description after the visible label (`"Inspector"` → toggleable; `"rules/a.rule, 4 rules,
  collapsed"`). Tests assert the property that is read. The toast's `liveRegion` is a known, accepted gap.
  A changed content description is read only on the next focus; only `toggleableState`/`selected` and
  text changes send events while the node has focus.
  Known gap of the same kind: the code editor's find field carries its count ("2 of 5") in its name, so it
  is heard when the field is focused (Ctrl/Cmd+F), not after each Enter.

## Syntax highlighting and autocomplete
- **Syntax highlighting:** Handled by `annotateRule`. It uses the `Lexer` from `ruleengine-core` to tokenize text and then applies colors based on token type and context (keywords, logic, field/action names). It also handles `#` comments and renders `ValidationDiagnostic` underlines (Red for ERROR, Orange for WARNING).
- **Autocomplete:** Implementation lives in `ui.autocompletion` (`Builders.kt`, `Model.kt`).
- **Updating patterns:**
    - New DSL keywords/operators must be added to the `build*Completions` functions in `ui/autocompletion/Builders.kt`.
    - New DSL keywords/operators must also be added to the relevant `DSL_NAMED_OPS`, `DSL_STRUCTURE`, or `DSL_LOGIC` sets in `SyntaxHighlighter.kt`.
    - A new *structural* keyword (one that opens a block, like `when` / `then` / `else` / `not_exists`)
      additionally needs: a `DslSection` case plus its transition in `ui/dsl/DslContext.kt` (add it to
      `BRANCH_KEYWORDS`, and to `DslSection.isBranch()` if it holds output clauses — `literal()` and
      `closeBracket()` both dispatch on that), an entry in `DSL_BLOCK_KEYWORDS` in
      `ui/editor/rules/DesktopRuleEditorItems.kt`, and a branch in `buildContextualCompletions` whose
      `followingBranchKeywords` lists only the blocks the parser still accepts after it.
    - A new **output branch** is the same plus: `RuleBranch` in `ruleengine-model` (which makes most of
      the rest a compile error), `BuilderRule.Supported` and `BuilderEditorState` (`actionsOf`,
      `variablesOf`, `stopOf`, `setStop`, `hasBranch`, the id counters, `fromBuilderRule`, `removeAction`,
      `removeVariable`), an `OptionalBranch` call in `RuleBuilderView` **in the order the DSL requires**,
      `branchTitle` / `branchSubtitle` in `BranchSectionView`, a `RuleMatchStatus` case with its tone and label
      (`RuleMatchStatus.tone`/`label`, OQ-5) and a `ResultFilter` entry (its count comes with it), and `RuleTablePanel` /
      `InspectorPanel` so the branch is not silently missing from the overview.
    - A clause with no value to edit (`stop`) belongs in the Builder as a **removable badge with an add
      button**, not as a row: a row would offer a dropdown and a value box for choices that do not exist.
      Hold it as a `Boolean` on the branch rather than an entry in the action list — that is what keeps it
      pinned to the end of the block however the author edits around it.
    - A new clause inside a rule block must round-trip through **both** `ui/builder/RuleAstToBuilderMapper.kt`
      and `ui/builder/BuilderToRuleDsl.kt`. The Builder replaces the whole rule text on every edit, so
      anything the mapper drops is deleted from the file.
    - A new construct (a function, node type, operator, clause) gets a **corpus case** in
      `ruleengine-ui/src/jvmTest/resources/corpus/`; `CorpusCompletenessTest` fails until it has one.
    - What the Builder cannot show is a `BuilderOperand.Raw` (**F1**) — kept as written and edited as code —
      never `null` and never a locked rule. Only text that does not parse locks a rule.
    - A new **path segment** (`take` / `takeLast` / `sortBy` are all one) needs: a
      `BuilderPathDecoration` variant plus its accessor and `withXxx` in `ui/builder/model/BuilderPathStep.kt`,
      a branch in `OperandText.pathToDsl` **and** `pathToLabel`, a branch in
      `ui/builder/ValueExpressionMapper.kt`'s `mapPath`, a control in
      `ui/builder/inspector/PathSteps.kt`, and a marker in `ui/builder/outline/RowTokens.kt`. Check
      `BuilderPathStep.withFilters` keeps the new decoration — it rebuilds the list, and what it does
      not know it drops. Only `ui/autocompletion/WhenCompletions.kt` needs the completion by hand;
      highlighting and the aggregate lists derive from `DslFunctions`.

## Validation in the editor

Three passes, and they are not interchangeable:

- **Per keystroke** — `RuleValidationRunner.run` on the open buffer, with
  `RuleEditorState.inheritedVariablesForOpenBuffer()` supplying the variables the manifest files listed
  *before* it publish. Without that, every cross-file `$name` reads as unknown.
- **The Validate button** — `validateOpenEntry()`, which runs core's `EntryValidator` over the whole
  entry and falls back to the per-buffer pass when there is no entry to validate.
- **Underlines** — only diagnostics that pass `ValidationDiagnostic.isAbout(openFile)`. An entry-wide
  result reports every file with lines relative to *its* file, so underlining the lot marks the wrong
  lines. The diagnostics panel shows them all and labels the ones from elsewhere.

## The Builder: two canvases, one selection

The Builder is two renderings of one rule. Adding a third, or changing either, means keeping the
invariants below — they are the reason the pair does not become two half-editors that disagree.

- **`ui.builder.outline`** — the editing canvas: one line per condition, joins as pills on the gutter,
  groups as bracket rails, and the outcome blocks in DSL order. The selected row's editor opens
  **directly under it** (`InlineEditorFrame`); the row itself never moves, and a nested level replaces
  the editor in the same place rather than stacking a second one.
- **`ui.builder.board`** — the run: every rule in evaluation order along the top, then the selected rule
  and three outcome lanes. The rule is the outline's own `RuleHeading`, WHEN box and rows, never a copy:
  `RowSlots` puts the grip where the pick box is, the drop highlight on the row, the drop note under it
  and a remove icon after the edit icon. Choosing a row there switches to the outline, because that is
  where the editor is. Every drag has a keyboard twin: the row's `⠿` grip is also a button whose menu
  (`MoveGrip`, `BoardMoves`) moves up/down, into a neighbouring group or to another branch; the menu
  lists only moves that `validateDrop` and the join rules allow, and a move never changes a join's
  meaning silently (a row joins a group with the group's own join and the label says which). A refused
  hover shows its reason on the target (`DropRefusal`); the dragged item follows the pointer as a ghost.
  Gesture callbacks go through `rememberUpdatedState`: row ids repeat after a re-parse, so a
  `pointerInput(id)` closure would otherwise keep writing back the old rule. The whole board is one
  vertical scroll with a desktop scroll bar, so nothing ends up under the dock.
- **`ui.builder.inspector`** — the editors themselves (`BuilderInspector` and the per-target editors).
  They are rendered under the row by the outline; `InspectorPanel` still hosts them for a selection made
  outside the Visual tab, and adds the vertical scroll there — `BuilderInspector` has none of its own,
  because inside the outline it would be a scroll inside a scroll.
  The same editor must fit both the wide outline and the narrow side Inspector: fields side by side
  go through `EditorFieldsRow`, which stacks them below `ControlDimens.EDITOR_FIELDS_MIN_WIDTH`, and
  side-by-side fields pass one `labelLines` so a wrapping hint never pushes its control down.
  `InspectorField` hints wrap to two lines, then end in "…" with the full text in a tooltip.

### The selection is one value, held where it already was

`InspectorItem.Condition(conditionId, steps)` and `InspectorItem.Statement(branch, statementId, steps)`
*are* the selection store. Both carry a `List<SelectionStep>` — a positional path into the expression
(`Left`, `Argument(2)`, `Segment(1)`, `Filter(0)`, …) — so depth is navigation, not layout.

There is deliberately **no** `BuilderSelectionController`. The dispatch path already existed
(`WorkbenchAction.SelectInspectorItem`), and a second store for node selection would be the same trap
this file already records for rule selection. Canvases dispatch; the Inspector reads; `CanvasSelection.of`
is the one place that decides which of the three pieces a canvas gets.

### The row's DSL form is derived, never toggled

`ui.builder.RowForm` decides whether a row is a *simple condition* or a *value-expression comparison*
from its operands, the way the parser decides it from the text:

- a plain field path (no filters, sort or slice, not a `$var`) against a literal or a list is a simple
  condition — the only form the **named** operators (`contains`, `between`, `in`, `startsWith`, …) exist
  in;
- anything computed is a comparison, and only `== != > >= < <=` can spell it.

`blockedPromotion` refuses, with a reason naming the operator, rather than converting. The button this
replaced was a **one-way door that lost data**: it hard-coded `==`, so `amount >= 300` became
`amount == 300`, and it dropped `valueTo`, `listItems` and `ignoreCase`. Because the Builder regenerates
the whole rule text on every edit, that was data loss on disk. Do not add a "convert to…" action that
cannot round-trip.

### Adding a canvas — the checklist

1. Add the value to `RuleMode`, `ViewMode` and **both** directions of `RuleModeMapping`. The exhaustive
   `when`s in `CenterEditorPanel` will then tell you what is missing.
2. Do **not** add a tab to the area header's `ModeTabs` if the new canvas shows the same rule with the
   same selection. Add it to the Outline/Board switch at the end of the trail (`ContextBar`, a
   **subordinate** `ModeTabs`) instead. The tabs change what the centre panel *is*; a canvas changes how
   one rule is drawn, so its switch sits with the scope it draws, not in the area bar (OQ-3; the area
   bar has no sub-tabs for Diagram: its view tabs, zoom, Expand/Restore and Export PNG live in the diagram
   toolbar, `DiagramToolsBar`). It must never read as a mode tab.
3. Read the selection, never store it. Write it with `SelectInspectorItem`; the editor for it opens under
   the row in the outline, so a canvas does not open the Inspector panel.
4. Render row text through `BuilderToRuleDsl.renderRow` and operands through `OperandText.toDsl`. Two
   renderers drift; one cannot.
5. Every new model state must round-trip through **both** `RuleAstToBuilderMapper` and
   `BuilderToRuleDsl`. Anything the mapper cannot represent is deleted from the file on the next edit.

### Things that must not change

- **`stop` is a `Boolean` on the branch and a badge in the UI**, never a row. A `stop` in the middle of a
  branch does not parse, and a flag cannot drift from the end of its block.
- **State a ribbon group's width from its item count** (`n × card + (n − 1) × gap`), never from an
  intrinsic measurement. The HTML prototype of that ribbon painted cards on top of each other in two of
  three browser engines because each computed a different intrinsic width; `Row` + `horizontalScroll`
  with intrinsic children fails the same way and just as silently.
- **A refused gesture says why.** `blockedRemoval`, `blockedMove`, `blockedPromotion` and
  `validateDrop` all return a reason, and it reaches the status bar and a toast (`ToastHost`, marked as a polite
  live region; Compose Desktop does not announce live regions yet). Every refusal callback ends in
  `RuleEditorState.refuse`, and so do refused commands ("Nothing to copy", "Nothing to save", "No schema
  loaded", "Rule is empty", an unavailable overview export); the status bar keeps the reason after the
  toast is gone. Failures and live validation use `setStatus` only. A drag that springs back silently is
  indistinguishable from a broken drag, and a refusal is where the DSL gets taught.
- **Only a rule earlier in the run publishes a `$variable`.** `VariableFlow` encodes this; a reader whose
  producer runs later is an `orphanReader`, not a reader. That case — a rule that parses, validates, runs
  and can never fire — is the board's one genuine warning, and no single-rule view can see it.

### What the Builder cannot do yet, and why

Core diagnostics cannot be attributed to a **row**. A `ValidationDiagnostic` carries a file and a line;
nothing in the chain — parser AST → `RuleAstToBuilderMapper` → `BuilderRule` → `BuilderEditorState` —
records which line a row came from. Doing it properly means carrying line provenance the whole way
through. Until then the dock's **Checks** tab shows the open file's diagnostics, and
`ui.builder.RowIssues` covers the incomplete-row cases the Builder has complete information about on
its own.

Note what *is* now known, because the older wording said otherwise: the Builder can locate its rule in
the file exactly, via `findRuleBlockRange` in `ui/RuleDslBlocks.kt`. That is what the preview dock's
highlight is built on. The other direction — a row to its ranges — is
`RowTokenRanges.rowRanges` (`ui/builder/code`).

## The rule workspace

The Visual tab of the Rules area (`RuleMode.BUILDER` and `.BOARD`) is three columns: the **navigator**
(`ui.workbench.workspace.RuleNavigator`), the **workspace** (`RuleWorkspaceColumn`: trail, canvas,
drawer) and the **context column** (`RuleContextPanel`, in the shell's right-panel slot). Everything in
`ui.workbench.workspace` is commonMain; `RuleWorkspaceSlots` carries the wired pieces from
`RulesAreaContent` through `CenterEditorPanel` to the canvas.

- **Only the workspace is elastic, and it clips.** The navigator and the context column take the fixed
  widths in `WorkspaceLayout` and never measure their content; the workspace gets `weight(1f)`,
  `clipToBounds()`, and its content scrolls inside it. That is the whole no-overlap guarantee — the HTML
  prototype measured its centre from its content and painted it over the right column below 1920 px.
  `WorkspaceLayoutTest` drives the real app at 1920 × 1080, 1536 × 864 and 1280 × 720 with the complex
  sample rule's condition 2.1 open, and asserts that no node under `WORKSPACE_TAG` overlaps
  `CONTEXT_TAG`. A wide new piece (a pipeline row, a long line) scrolls inside its own box; state its width
  from item counts, as for the ribbon.
- **The context column is not resizable.** `RuleEditor` passes `onRightPanelResize = null` in the
  workspace and `rightPanelWidthOf` returns `WorkspaceLayout.CONTEXT_WIDTH`, so the persisted Inspector
  width is neither applied nor overwritten there. It still folds with the same open state.
- **The trail and `Esc` are one path.** `WorkspaceCrumbs.of` builds the trail (`ContextBar`, C-10) from the
  selection and `upOneLevel` walks it back — out of a nested operand, out of the row into its group, out
  to the rule. Each crumb's target is an `InspectorItem`, never a second selection store. Visual draws the
  trail inside the workspace column, where `Esc` is handled, so only there does it say "Esc to go up";
  the other Rules modes draw it under the area bar. Its end depends on the mode: Outline/Board (Visual),
  "Test target is set below" (Test), "Edit in Visual →" (Code, Diagram, Table).
- **Every jump goes through `WorkbenchNavigator`** (`navigate`, `openRule`, `showArea`, `selectEntry`, …):
  it records the place being left in `LocationHistory`, then gets there through the existing writers. Only
  jumps record — another rule, file, area or entry, or a check link. Row clicks inside the open view, mode
  tabs, caret moves and typing never do. A new link (a usage, a trace node, "Edit in Visual") calls the
  navigator instead of dispatching itself. Row ids change on every re-parse, so a restored row is found
  by id, else by its recorded position only while the row there is still written the same
  (`PositionalSelection`, `RowAnchor`); otherwise the rule is selected. A switch that asks about unsaved
  edits holds the step until the answer (`resumeGuarded`); Cancel puts the place back. Opening, creating
  or loading a sample over a project clears the history (`ProjectWorkspace.replacements`). Alt+←/→ go
  through `AppHistoryController` on the window's `onKeyEvent`, after the content, so a text field keeps
  Alt+arrow for moving by word on macOS.
- **Problems are counted once.** The drawer's Checks tab reads `diagnosticsList`; the trail has no counter
  and the diagnostics strip under the window is not composed in the workspace. Refusal
  reasons still go to the status bar and the toast.
- **What is in scope** comes from `WorkspaceScopes.of`, which reads the `ResolutionScope` the open
  editor resolves against, so the list and the editor's dropdowns cannot differ. Its earlier variables
  (`earlierVariablesFrom`) name their first producer and jump there through `WorkbenchNavigator.openRule`.
- **A run result never outlives an edit.** `RuleEditor` calls `RuleTestController.entryChanged()` when the
  rule, schema, actions or manifest text changes, so neither the context column nor Test mode shows a result
  for rules that are gone. Only the context column's run asks for its refusal as a dialog (`explainRefusal`).
- **The group rail is drawn, not laid out.** `GroupRail` draws its bracket with `drawBehind` instead of a
  `Box` in an `IntrinsicSize.Min` row: a group can now hold an open editor, and an intrinsic pass over it
  measures every control twice, some of which cannot answer an intrinsic query.

## The area header

`ui.components.header.AreaHeader` is the one header above all four editor areas, and it has four slots
in one order: **title** (what this is), **binding chip** (the file it is bound to), **mode tabs** (how it
is being shown), and **actions**, right-aligned. The body underneath is the only thing that differs
between areas. A fifth layout is not an option — that is what this replaced.

- **One vocabulary.** The first tab is always **Visual** and the text tab is always **Code**, in every
  area, from `displayName` on the mode enums in `ui.workbench.model.mode`. `ModeDisplayNamesTest` fails
  the moment an area invents a third word.
- **The mode is workbench state.** It lives in `RuleWorkbenchState` and changes by dispatching
  `SelectRuleMode` / `SelectSchemaMode` / `SelectActionMode` / `SelectManifestMode`. No panel owns its
  own mode, and `YamlModelSync` deliberately does not have one.
- **The area owns its collapse policy.** `tabs` and `subTabs` are slots that receive the measured
  `BarDensity`, and `AreaHeader` takes `fullWidth` / `compactWidth`, because a two-tab header and the
  five-tab Rules one do not need the same room. Measure against the **panel**, not the window: the
  centre panel gives up a rail and usually the Inspector.
- **Rank the actions, never squeeze them.** `ActionEmphasis.PRIMARY` keeps its label at every width and
  never moves into the overflow; `STANDARD` falls back to its glyph and keeps its label in the semantics
  tree; `OVERFLOW` is only ever in the `⋯` menu. The row this replaced shared one line with the tabs,
  and the last button's label wrapped one letter per line.
- **The binding chip is the elastic slot.** It has a ceiling per density and truncates inside it. Do not
  give it a `weight`: a weighted chip in a full row is measured at zero width and disappears, and the
  control naming the open file is the one thing that must not.

## The preview dock

`ui.dock` is one dock under five surfaces — the Builder's two canvases and the Schema, Actions and
Manifest editors — and the reason it is one is that five previews of "the file you are about to write"
would be five things to keep in step. It replaced `OutlineDock`, which was the Builder's alone.

- **`CanvasDockScaffold` lives inside the centre panel, never in `WorkbenchShell`.** Its
  `BoxWithConstraints` is what gives the height clamp the available height exactly; in the shell it
  would have to be inferred by subtracting the intrinsic heights of the top bar, the diagnostics section
  and the status bar, and getting that wrong pushes the status bar off the window.
- **Two clamps, and only one is stored.** `DockController.setHeight` clamps to the constants and
  persists. The scaffold caps the *rendered* height at `maxHeight - MIN_CANVAS_HEIGHT` and never writes
  that back, so a small window borrows height instead of overwriting a preference set on a large one.
  The right panel's `MAX_WIDTH` is an absolute constant and has the bug this avoids.
- **`Usages` and `Checks` are tabs of the dock, never modes of an area.** They used to be
  `SchemaMode.USAGES`, `ActionMode.USAGES` and `ManifestMode.CHECKS`, so looking at which rules read a
  field replaced the field being edited. The mode values are deleted; do not add them back. A mode
  replaces the canvas, and everything about the open file that is *not* the file belongs beside it.
- **A check names its subject rather than describing it.** Every `SchemaIssue` carries the path, action
  name or entry id it is about, which is what lets a `CheckList` row select it. A check whose text
  describes the row in prose cannot be clicked, and that was the whole difference between reporting a
  problem and going to it.
- **A highlight sets `background` and nothing else.** The syntax highlighters set `color`, weight, style
  and decoration and never `background`, which is the only reason the two layers compose. `OutlineDock`
  set `color = PrimaryBlue` too, so the one line the reader was looking at was the one line that lost
  its syntax colours.
  One exception: the focused occurrence (`DockHighlightKind.OCCURRENCE`, the design's `mark`) also sets
  `BrandColors.MARK_INK`, because the dark theme's pale syntax colours are unreadable on `MARK_BG`.
- **Memoize an `annotate` call on `ThemeController.isDark`.** A colour read inside `remember` does not
  subscribe to the theme — see the note in `Theme.kt` — so without it the preview keeps the previous
  theme's colours until its text next changes.
- **`DockSurface` has four entries for five surfaces.** Outline and Board are one rule file with one
  selection, and whether the dock starts open is a property of the area. Giving the canvases separate
  identities is how switching canvas starts closing the dock.
- **History stores snapshots, not selection.** `LocationHistory` keeps places (area, rule, row anchor) and
  restores them through the existing writers; it is never the source of the current selection.
- **The default open state lives on `DockSurface.openByDefault`**, not at the call sites. It is open for
  `RULES` — seeing the DSL a row generates is how the Builder teaches the language — and closed for the
  other three. This reverses `OutlineDock`'s "collapsed by default, it is reference material not the
  work", which was written when the dock showed only the generated rule and could not be resized.
- **Ranges belong in tested functions, not in the renderer.** `findRuleBlockRange` / `RowTokenRanges.rowRanges`
  (`ui/RuleDslBlocks.kt`) and `schemaFieldRange` / `actionRange` / `manifestEntryRange`
  (`ui/dock/YamlRanges.kt`). The YAML ones encode the bridges' layout, so their tests drive the **real
  bridges** — a writer that changes its indentation then fails a test instead of silently moving a
  highlight.

## The Inspector and the right panel

Two invariants here are easy to break by adding code that looks correct in isolation.

- **The Inspector's rule selection is derived, not dispatched.** There are three separate notions of
  "selected rule": `RuleWorkbenchState.selectedRuleId` (what the Inspector reads),
  `BuilderRulesController.selectedId` (what every view highlights) and `TestInputState.selectedRuleId`
  (which rule to *run*, where blank means all). The live one is the second. `RuleEditor` reads it once —
  via `inspectorSelectionFor` — and dispatches `SelectRule` from a single `LaunchedEffect`, so a new way
  of choosing a rule cannot forget to update the panel. Do not add a `SelectRule` dispatch at a click
  site; make the click reach `BuilderRulesController` and the panel follows.
  The effect is guarded on `appArea == RULES` so a field or action selected in the Schema or Actions
  area survives until the user returns to the rules.
- **`RightPanelController` is the only writer of the panel's open state, tab and width**, because all
  three are persisted through `RightPanelPersistence`. Flipping `RuleEditorState.rightPanelExpanded` or
  `rightPanelWidth` directly is what makes the stored value drift from the one on screen. The width in
  particular is clamped inside `setWidth` and again in `RightPanelPersistence.loadWidth`, so a value
  saved on a wide display cannot come back as a layout with the drag handle off the edge.
- **Every user test-plan item is an automated flow test first.** Before a card goes to the user for
  testing, each item of its test plan exists as a Compose UI test that drives the real editor (like
  `WorkspaceLayoutTest`) on a shipped sample: the same steps (type in Code, switch to Visual, click a
  row, apply) and the same visible result. Unit tests of single pieces do not count; the bugs users
  found lived in the switches between them. Only what needs eyes (spacing, colour, animation) stays
  manual.
- **Tests never touch the real UI settings.** The `jvmTest` task sets `java.util.prefs.PreferencesFactory`
  to the test-only `ui.settings.InMemoryPreferencesFactory`, so every `Preferences.userRoot()` in the test
  JVM is memory (`PreferencesIsolationTest` guards it). Values live for the whole run: a test that needs a
  first-launch layout calls `InMemoryPreferencesFactory.resetUserRoot()`. New persisted settings keep
  using `Preferences.userRoot()` and are covered automatically.

`InspectorPanel` takes `builderState` *and* `ruleStates` and they are not interchangeable: the condition
branch needs the open builder state, because that is where the inspected row lives, while the rule branch
needs the selected rule's own — in code mode the caret can sit in a rule the builder does not hold open,
and reading `builderState` there reports one rule's id with another rule's counts.

The 36 dp `ⓘ` button convention is **gone**, along with the tables it was a workaround for. It existed
because every cell of a schema or action row was a text field, so a row-wide click target would have
fought the editing under it. The canvases have no editing controls, so the whole row is the target and
the selection carries the **dotted path**.

## The three canvases

`ui.schema.canvas.SchemaCanvas`, `ui.actions.canvas.ActionsCanvas` and `ui.manifest.canvas.ManifestCanvas`
are the same shape as `ui.builder.outline`: one line per declaration, read-only, with the Inspector doing
the writing. The rules that are easy to break by adding something that looks right in isolation:

- **A row carries no editing control.** The controls that appear on the selected row are structural —
  add a member, remove — exactly as `OutlineRows.RowActions` is. Put an editor on a row and the area
  stops being readable, which is the whole defect the tables had.
- **A short label is `softWrap = false`.** The token `FlowRow` wraps between parts; a part never wraps
  inside itself. Without this, `integer` renders as `inte` / `ger` as soon as the Inspector is dragged
  wide enough to squeeze the canvas — measured in the HTML prototype, and it will happen again.
- **A nested structure is a bracket rail with `Modifier.height(IntrinsicSize.Min)`.** Without the
  intrinsic height the rail `Box` has none of its own and collapses, leaving the group with no bracket.
  Same requirement, same reason, as the Builder's condition groups.
- **A schema rail's caption folds it.** The folds live in `RuleEditorState.schemaFold` (`SchemaFoldModel`,
  memory, cleared per entry), not in the canvas, which leaves composition with its area. A new selection
  inside a folded structure unfolds it (`RevealSelection`), once: `revealedFor` remembers the selection
  already revealed, so a fold made over the selected field survives reopening the area.
- **A refused gesture says why.** `SchemaCanvasGuards.blockedRemoval` and `ActionCanvasGuards` refuse to
  delete a field a rule reads or an action a rule emits, naming the rules, and the reason reaches the
  status bar and the toast. Readers are counted over the whole entry (`entryRuleFiles`), never the open
  file only — that let a field read in another file be deleted. A structure counts its members' readers.
  The count never fails open: a file that does not parse counts its last good parse, else its saved
  text (`readingRulesOf`); if neither parses, every field removal is refused ("Fix the rule text first").
- **Issues come from `SchemaIssues` / `ActionIssues`, never computed in the renderer.** The row shows the
  first non-note issue and the dock's Checks tab lists them all; two implementations would be two
  answers, and the row is the one people would trust. A `NOTE` is not a row issue — "no rule reads this"
  is already said by the `unread` tag on the same line.
- **The manifest's paths are navigation.** It is the one file whose whole job is to point at the other
  three, so clicking a path opens that area.
- **A rule file's row says what it publishes and what it reads.** `ManifestVariableFlow` answers it, and
  it is built on `VariableFlow.of` + `RibbonModel.groups` — the board's own derivation — precisely so the
  two surfaces cannot give different answers about the same files. It is shown for the **active entry
  only**: the loaded rules are that entry's rules, and a sibling may list the same files in another
  order, which is exactly what changes the answer.
- **The active entry is the session's.** `session.activeEntryId` and
  `RuleEditorState.selectedManifestEntry` are two notions of the same thing, and nothing observed them
  into agreement — so renaming the active entry left the editor looking up an id the manifest no longer
  had, and the next `loadRuleFiles` wrote an empty map over the working copy. `ProjectWorkspace`
  adopts the session's entry on every apply and every save; `ManifestSessionSyncTest` is the invariant.
- **The active entry falls back to the first.** A sample has no `ProjectSession`, so
  `session.activeEntryId` is null and the sole entry would otherwise be labelled "not the entry being
  edited". `RuleEditorState.activeScope` already makes the same fallback, and so does the CLI for a
  manifest without `--entry`.

## The Inspector is the writer

The Schema, Actions and Manifest inspectors used to be read-only summaries while the tables beside them
did the editing. That is now reversed, and three invariants keep it that way.

- **One model, held above both.** `RuleEditorState.schemaEditor` and `.actionEditor` are
  `YamlModelSync` holders — the panel draws them and the Inspector writes them, so they cannot disagree
  about what the schema currently is. They used to be `remember`ed inside `SchemaEditorPanel`, which put
  them out of the Inspector's reach entirely.
- **The sync effects live in `RuleEditor`, not in the area.** The Inspector can edit a field while
  another area is on screen, and an effect that is not composed cannot push that edit to the YAML.
- **A model with a blank or duplicate key is not serialized.** `SyncModelAndYaml` skips the push, because
  the writers drop such entries — pushing would delete the row the author is still typing. This is why
  the model rather than the YAML is the in-memory source of truth, and why the dock labels the Schema and
  Actions previews *(last valid)* when the model has not been publishable.

**Two lists in the schema format are ordered, and both were rendered as sets.** `normalizers` is a chain
applied left to right; `argTypes` holds at most `ActionDefinition.MAX_ARGUMENTS` (one) entry, because
the rule language passes at most one argument to an action. Use `OrderedListEditor` for both
(`maxItems` caps `argTypes`; `allowDuplicates` only matters for normalizers). Do not put either back
behind a chip row: a chip cannot hold an order, and it cannot hold the same value twice.

**A path is typed first and picked second.** `PathField` is a text box with a `Choose…` button beside
it, never a button alone: a manifest path is frequently one that does not exist yet, because the saver
creates `rules/` and `schemas/`, and no dialog can offer a file nobody has written. The picker returns a
path **relative to the manifest**, relativized by `ProjectWorkspace` — the Inspector is `commonMain` and
has no business knowing where the project lives. Before the first save the button is disabled and
`ProjectWorkspace.chosenPathBlockedReason` says why, shown both on hover and as a line under the field;
`choosePathForManifest` refuses in that state too, so a caller that ignores the reason still cannot write
an absolute path into a file that addresses everything relatively.

**A value the engine forbids stays visible.** `ReasonedChipRow` renders it dashed, prints the reason, and
leaves it clickable *while it is selected* so it can be removed. Hiding it would let the editor silently
disagree with the file on disk; disabling it would leave the YAML tab as the only repair.

**A field is reached by its dotted path**, never by leaf name — `ui.schema.findByPath` /
`updateAtPath` / `removeAtPath`. A leaf name is not unique, and `EditableFieldPathsTest` pins that with
a `lender` under three different parents.

## The project session and the manifest entry

There are **three** separate notions of "the selected entry", and mixing them up has caused the same
bug twice.

| store | authoritative for |
|---|---|
| `ProjectSession.activeEntryId` | the project on disk: the save target, the linked-file chips, the status bar |
| `RuleEditorState.selectedManifestEntry` | everything read from the parsed manifest: rule files, scope, diagrams, export |
| `TestInputState.selectedRuleId` | which rule to *run* (blank means all) — unrelated, do not reuse |

Nothing observes them into agreement; sync is imperative and funnels through
`ProjectWorkspace.performSelectEntry`. So:

- **Anything that replaces what is on screen must go through `ProjectWorkspace`,** not just
  `RuleEditorState`. `applySample` writing only the editor state is what left the session — and with it
  the save target — describing the project a sample had just replaced. `ProjectWorkspace.loadSample`
  takes the editor write as a lambda for exactly this reason: it cannot be called without the clearing.
- **A load that clears buffers must clear the dirty baselines too** (`ProjectLoader.load` does;
  `applySample` did not). Dirtiness is a comparison against the last thing read from disk, so stale
  baselines make "unsaved" a claim about the wrong files.
- **Do not invent a `ProjectSession` for something with no location on disk.** `root` is a real `Path`;
  a null session means scratch, and the first save asks where to put it.
- **Read entry state through `manifestEntrySelection`**, not off the session directly — the session is
  null for a sample, and the parsed manifest is the source that always describes what is on screen.

- **Unsaved work is every rule file of the working copy plus the manifest.** `ProjectWorkspace.isDirty`
  asks `ProjectDirtyTracker`, which compares each `inMemoryRuleFiles` entry against its baseline
  (`ProjectLoader` baselines every file it reads) and the session against the last saved one; `ProjectSaver` stashes the open buffer and writes every
  changed rule file of the active entry. An edited "All files" buffer cannot be written back and is
  refused; opening a single file from it asks first (`pendingRuleFileSwitch`).
- **No baseline means "never read": never overwrite such a file unasked.** `ProjectSaver` raises a
  `DiskConflict` for it, and Save As checks its copies before writing anything.
  Save As copies nothing until every question is answered; a Save As that does not end in `Saved`
  restores the baselines (`ProjectDirtyState.snapshot` / `restore`) and the buffers' old links.
- **Write files through `AtomicFiles`** (sibling temp file, then an atomic move), never `Files.writeString`
  / `File.writeBytes` directly.

`ManifestSessionSyncTest` asserts `session.activeEntryId == state.selectedManifestEntry` after open,
rename, add and switch; a reload after a disk conflict (`onReloadConflict`) goes back to the
entry that was open. Any new path that changes the active entry needs a case there.

## When to also read core instructions

Also read `ruleengine-core.md` when a UI change touches or depends on:

- DSL tokens
- operators
- field types
- parser behavior
- validation behavior
- evaluation behavior
- syntax highlighting derived from core lexer output
