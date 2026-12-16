# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## 1.16.0

### Added
- **The Schema canvas folds a structure's members.** The `PATH MEMBERS` caption of an object or collection with
  members is a fold button (mouse and keyboard; its name says expanded or collapsed). A fold lasts for the
  session across selections and areas, and selecting a member of a folded structure unfolds it.

### Changed
- **Dependencies updated to their latest stable versions.**
    - Gradle wrapper 9.8.2 → 9.9.4
    - Kotlin 2.4.21 → 2.5.0. The IntelliJ plugin compiles against Kotlin API 2.4, because it runs on the IDE's
      own stdlib (2.4.21 in 2026.3). Without that, every exhaustive `when` used a 2.5-only stdlib class, which
      the Plugin Verifier reported 57 times as a possible `NoClassDefFoundError`. The deprecated
      `-Xjvm-default=all` is now `-jvm-default=no-compatibility`, and the compiler warnings Kotlin 2.5 and the
      IDE APIs reported (unused results, a redundant `else`, needless `?.`, deprecated file-chooser,
      open-file, read-action and daemon-restart calls) are fixed.
    - Compose Multiplatform 1.12.2 → 1.13.0. Every text field now uses the state-based `BasicTextField` /
      `OutlinedTextField` (`TextFieldState`), as the value-based ones are deprecated. The documents stay
      `TextFieldValue` and strings; one shared bridge keeps the two in step. Highlighting is an
      `OutputTransformation`. The stray shortcut space and the `}` dedent are an `InputTransformation`.
      Enter, Tab and completions edit the field directly, so a key pressed right after typing never works
      on the text from before. Text loaded from outside (another file, a Builder edit) clears the field's
      undo history, so undo cannot bring back another document's text. The UI tests are free of compiler
      warnings too.
    - Dokka 2.3.0 → 2.3.1
    - IntelliJ Platform Gradle Plugin 2.20.0 → 2.20.1
    - detekt 2.0.0-alpha.6 → 2.0.0-alpha.8. Its new default rule `StringShouldBeRawString` is followed:
      strings with several escapes are raw strings now (`"""…"""`, multi-line text with `trimIndent()`).
      Text that interpolates a value spanning lines, or that keeps trailing spaces, is joined line by line
      instead, so its content stays exactly as before.
    - Jackson stays on 3.2.4: in 3.3 the `BlackbirdModule` needs the jar's Java 25 classes, which the IDE's
      plugin class loader does not see, so no schema loaded in the IntelliJ plugin.

- **A release is uploaded to Maven Central as one deployment.** JReleaser now runs only in the root
  project: `ruleengine-model`, `ruleengine-core` and `ruleengine-ui` are staged into the root
  `build/staging-deploy` and sent in a single upload, instead of one deployment per module. The release
  workflow is unchanged (`publish`, then `jreleaserDeploy`).

### Fixed
- **An action declaring more than one argument type is reported.** The rule language takes at most one
  argument per action, so such an action could never be used. The schema still loads; the `Validator`
  reports the action ("Action 'x' declares 2 argument types, but the rule language allows at most 1
  argument per action"), the editor's action checks show it as an error, the action Inspector offers only
  one argument, and the IntelliJ plugin's JSON schema limits `argTypes` to one item.
  `ActionDefinition.MAX_ARGUMENTS` holds the limit.
- **A field read only through its alias counts as read.** `FieldUsage.fieldsOf(rule, schema, scope)` resolves
  names as the compiler does (aliases, flat dotted fields, filter names against the collection's members and
  then the document) and reports a scoped entry's member reads under their collection. The editor no longer
  lets such a field be deleted, and its usage counts and the field flow diagram include those rules. While a rule file does not parse, deleting an action is refused
  like deleting a field ("Fix the rule text first").
- **The visual rule editor never changes or hides what the DSL says.**
  - No rule is locked any more. Parts the Builder cannot edit visually yet (`joinByKey`, a nested list
    inside a filter, nested lists, list action arguments) are shown as their exact DSL text with a "Code only"
    tag and written back unchanged; the rest of the rule stays editable. A code-only value is edited as code
    in Visual, and so are lists a plain row cannot hold and list action arguments: the text is read back in
    its place on Enter or Apply, and text that does not read as one value is refused with the reason while
    the rule keeps the old text.
  - A rule the Builder still cannot map is shown read-only in Visual with the reason, an "Open Code" button
    and its whole block as written.
  - Quoted values keep their quotes (`code == "100"`, `["100", "true", "$x"]`, `"$abc"`), also in action
    arguments and `set`/`add` values. A value typed into the Builder is quoted by the schema type of its field.
  - `ignoreCase` inside a filter is kept; its toggle is offered only for `==` and `!=`.
  - A filter with `and`, `or` and `not` (`[a == 1 and (b == 2 or not c == 3)]`) is edited part by part: each
    part opens its own filter editor, and its join, NOT and brackets are changed as in the rule's conditions,
    with the meaning stated the way the engine reads it (`and` before `or`). "+ and" / "+ or" add a part,
    × removes one (down to one part the filter is a simple filter again), and a switched join is grouped at
    once as the engine reads it.
  - `not not` on a condition row or in a filter keeps both negations (shown as `not (not …)`).
  - Comments inside a rule block move above the block instead of being deleted on a visual edit.
  - Renaming a rule keeps its description, branches, `set`/`add` and `stop`, and changes only the rule's own
    header (not mentions in comments). A visual edit can no longer append a duplicate copy of a rule.
  - The board, its warnings and the manifest variable flow show every variable a rule reads or sets, including
    reads in filters, action arguments and `set`/`add` values, and for rules shown read-only.
  - A rule that reads a variable it set itself in an earlier `set` of the same branch no longer gets a false ⚠
    on the board, the navigator or the manifest flow. A read in the condition, before the rule's own `set`, or
    in a branch that does not set it still warns.
  - A rule that guards its own `add` (`not $topics contains "x"` … `add "x" to topics`) no longer gets a
    false ⚠ or a "resolves to null on every run" message, as in the support-triage sample: a missing list
    reads as empty, so the guard holds. `set load = $load + 1` without an earlier producer still warns.
- **Rendered conditions read back as the same condition.** The catalog's technical condition, trace
  labels and diagram texts now keep the parentheses of nested `and`/`or` and `not (…)`, write
  `ignoreCase`, and quote date bounds of `between`. Before, `(a or b) and c` was shown as `a or b and c`.

## 1.15.0

### Added
- **IntelliJ plugin (`ruleengine-intellij`), installed without the JetBrains Marketplace.** Highlighting,
  completion and a single-rule diagram for `.rule` files, Ctrl/Cmd+click into the field and action
  schemas, and completion and validation in manifest, schema and action YAML. A rule is linked to the
  manifest that lists it, without loading the other rules. Each GitHub release carries the plugin zip
  and an `updatePlugins.xml` for automatic updates. Needs IntelliJ IDEA 2026.3 or later; see
  `ruleengine-intellij/README.md`.
- **`orEmpty(path)` — a missing collection read as empty, in one rule.** It yields the collection when
  the record carries it, and an empty one when the collection, or any object on the way to it, is absent
  or `null`: `sum(orEmpty(fees.rows)[period in periods].amount)` is `0` when `fees.rows` is missing. It is
  part of the path, so filters, projections, `every` / `any`, `in` and keyed-join sources work on it, and
  it accepts a `string_set`. Rejected at load time on a single value, an `object`, a variable and a
  `sumByKey` / `joinByKey` result.
- **`default(value, fallback)`** returns `fallback` when `value` is missing (or unreadable as its
  declared type): `default(account.limit, 0) >= 500`. `value` must be a single value and `fallback` of the
  same kind; both are checked at load time.
- **`isMissing(x)` / `isPresent(x)`** name the states `isAvailable` / `isEmpty` only tell apart in
  combination: present is "carried, empty or not". Both always answer `true` or `false`.
  `isPresent(fees) and sum(orEmpty(fees.rows).amount) ...` keeps a parent strict and a child lenient.
- **`optional` on a `sumByKey` / `joinByKey` source.** `sumByKey("period", a.count, optional b.count)`
  and `joinByKey("period", credit: credits.amount, optional debit: debits.amount)` let that one source be
  missing; it then contributes nothing. Anywhere else `optional` is a load-time error.
- **`missing: empty` on a `collection`, `string_set` or `object` schema field.** Every rule sees `[]` /
  `{}` when the record does not carry the field; the members of an object follow their own settings.
  Any other type or value fails to load. The schema editor has a toggle for it and keeps the key.
- **`missingCollections: empty` on a manifest entry — a transition aid.** Once the root of a path is
  present, any step inside it the record does not carry reads as empty for a collection-valued path —
  `account.orders` with `account` present but no `orders`, or `account.profile.tags` with no `profile`.
  An absent root stays missing, and so does a `sumByKey` / `joinByKey` source under an absent root. It
  hides real gaps in the data; prefer `orEmpty`, `optional` or `missing: empty`. Read by
  `RuleEngineBuilder`, the `--manifest` CLIs and the UI tester; the manifest editor keeps and completes
  it.
- The rule editor highlights and completes `orEmpty`, `default`, `isMissing`, `isPresent` and
  `optional`, and the visual Builder keeps `orEmpty` and `optional` when it rewrites a rule. Catalog
  exports describe each of them in plain language.

### Changed
- **A manifest with an unknown key fails to load (breaking for manifests with stray or misspelt
  keys).** Unknown keys at the top level or in an entry used to be ignored silently, so a typo such as
  `scop:` or `missingCollection:` loaded and did nothing. The message names the entry, the key and the
  closest known key. Schemas, action schemas and input data still ignore unknown keys.
- **New entries in the public enums `AggregateFunctionName` (`DEFAULT`) and `CollectionFunctionName`
  (`IS_MISSING`, `IS_PRESENT`) in `ruleengine-model`.** Client code with an exhaustive `when` over either
  enum no longer compiles; add the new entries or an `else` branch.
- **`FieldDefinition` has a new property `missingAsEmpty`** (default `false`). Source compatible for
  callers using named or default arguments; the constructor signature changed, so recompile.
- New defaulted parameters, source compatible but changing signatures: `FieldAccessAst.optional`,
  `ManifestEntry.missingCollections`, `LoadedRuleEngine.missingCollectionsAsEmpty`, and
  `missingCollectionsAsEmpty` on `PreparedRuleContext.prepare` and `ScopedEvaluation.evaluate`. The new
  path segment `OrEmptySegmentAst` makes an exhaustive `when` over `PathSegmentAst` incomplete.
- Constructor changes, source compatible through defaulted parameters: `PreparedRuleContext` gains
  `missingCollectionsAsEmpty`, `FieldAccessCompiledValueExpression` gains `missingAsEmpty`.
- **The function-call nodes moved to `ruleengine.evaluator.compiled.value.function`**:
  `FunctionCallCompiledValueExpression`, `CollectionEmptyCompiledValueExpression`,
  `CollectionPredicateCompiledValueExpression` and `KeyedSumCompiledValueExpression` (the new
  `PresenceCompiledValueExpression` lives there too). Only code importing them directly has to update
  its imports.

### Fixed
- **An aggregate no longer turns missing when its path selects exactly one unreadable element.**
  `sum(fees.rows[period == "P1"].amount)` over a single P1 row with `"amount": "abc"` was missing (the
  rule undecided), while the same row next to others was skipped. It is now skipped either way: `sum` /
  `subtract` give `0`, `count` counts it, `avg` / `median` / `max` / `min` are missing as for an empty
  selection. A plain comparison against that value, and an aggregate over a declared scalar field, are
  unchanged.
- **Catalog export: `isEmpty(x)` reads "x is empty".** It used to read "at least one of x".
- **Editor: picking an operator or a value no longer writes the field twice.** After `amount ` the
  operator suggestions inserted `amount >= 0`, which gave `amount amount >= 0`; after `amount gte ` the
  value suggestion repeated field and operator. They now insert only what follows the typed text.

## 1.14.0

### Added
- **`joinByKey` — a per-key check across collections in one rule.**
  `joinByKey("period", credit: credits.amount, debit: debits.amount)` joins two or more collections on a
  key and yields one row per key, holding the key and each source's total under its alias. The rows are
  a collection, so filters, `count`, `every` / `any`, `isEmpty` / `isAvailable`, `take` / `takeLast`,
  `sortBy` and member reads work on them unchanged:
  `count(joinByKey(...)[period in periods and credit > debit]) >= count(periods) * 0.5`.
  This replaces the workaround of one helper rule per position, with no upper limit on keys.
  - Outer join with `0` for a key a source does not mention, duplicate keys summed, first-seen row
    order — the same summing `sumByKey` uses.
  - A missing source makes the join missing (undecided → `else` / `not_exists`); an empty source gives
    `0` in every row.
  - Checked at load time: fewer than two sources, no key literal, an unknown or non-numeric value
    member, key types that disagree, and an alias that repeats, equals the key's name or equals a schema
    field. A source without `alias:` is a parse error. The filter's `[` must be on the line the join's
    `)` closes on, as for every path.
  - The DSL gains the `:` token for the `alias:` spelling. The editor highlights and completes
    `joinByKey`; the visual Builder locks a rule that uses it and leaves its text untouched. Catalog
    exports describe it as "the rows joined by … of … as …".

### Changed
- **The AST classes moved into subpackages of `ruleengine.dsl.ast` (source-breaking for code using them).**
  Each sealed hierarchy now has its own package (`JoinSegmentAst` and `JoinSourceAst` are new in this
  release). Rule files, the engine API
  and evaluation are unchanged — only code that imports AST classes must update its imports:

  | New package (all formerly `ruleengine.dsl.ast`) | Classes |
  |---|---|
  | `ruleengine.dsl.ast.condition` | `ExpressionAst`, `AndAst`, `OrAst`, `NotAst`, `ConditionAst`, `ComparisonExpressionAst`, `ComparisonOperatorAst` |
  | `ruleengine.dsl.ast.value` | `ValueExpressionAst`, `FieldAccessAst`, `FunctionCallValueAst`, `ArithmeticValueAst`, `ArithmeticOperatorAst`, `LiteralValueAst`, `VariableRefAst` |
  | `ruleengine.dsl.ast.literal` | `LiteralAst`, `StringLiteral`, `NumberLiteral`, `BooleanLiteral`, `ListLiteral`, `BetweenLiteral`, `VariableRefLiteral`, `ExtractionRefLiteral` |
  | `ruleengine.dsl.ast.path` | `PathSegmentAst`, `FieldSegmentAst`, `FilterSegmentAst`, `SliceSegmentAst`, `SortSegmentAst`, `JoinSegmentAst`, `JoinSourceAst` |
  | `ruleengine.dsl.ast.rule` | `RuleAst`, `ActionAst`, `ExtractionAst`, `VariableAssignmentAst`, `AssignmentKindAst` |

  `ValueExpressionRenderer` stays in `ruleengine.dsl.ast`.
  - *Who is affected:* code that imports AST classes, typically through `Parser.parseRules()` results.
  - *How to adapt:* replace the imports as in the table; nothing else changes.
- **A collection nested in a present object reads as missing when the object does not carry it.**
  With `account` present but holding no `orders`, `account.orders` used to read as an empty collection:
  `count` / `sum` gave `0`, `every` gave `true`, `isEmpty` gave `true`. It now reads as missing, as
  RULE-SPEC §5.9 always documented and as an absent root already did: `count`, `sum`, `every` and `any`
  are missing (the comparison is undecided), `isEmpty` is `false`, `isAvailable` stays `false`. An empty
  `orders: []` is unchanged, and so is a projection past a collection (`orders.tags` over orders with no
  tags is still empty).
  - *Who is affected:* rules reading `object.collection` (or a nested `string_set`) for records where the
    object is present but the collection key is absent.
  - *How to adapt:* such a rule now takes its `not_exists` branch, or `else` when it has none, instead of
    passing on a fake `0`. If absent should really count as empty, ask for it explicitly:
    `not isAvailable(account.orders)` is true for both an absent and an empty collection.
- **`sumByKey` over a missing source is missing.** It used to treat a source the record does not carry
  as contributing nothing, so `count(sumByKey(...)) == 0` held for a record with no data at all. The
  result is now missing as soon as any source is missing; empty sources still give no keys.
  - *Who is affected:* rules with `sumByKey` where a source collection can be absent from the input.
  - *How to adapt:* as above — the rule now lands in `not_exists` / `else`; supply the source as `[]`
    when absent should mean "no amounts".
- **A number that cannot be read as its declared type is undecided.** The engine converted input
  numbers loosely: `17.9` in an `integer` field became `17`, an integer above `Long.MAX_VALUE` wrapped to
  a negative number, and a value whose exponent lies outside ±1000 (such as `1e999999999`) was accepted
  and could stall evaluation for minutes once arithmetic expanded it. All three are now unreadable — the
  condition is undecided, as RULE-SPEC §5.12 documents for a value not readable as its type — and an
  aggregate or `sumByKey` skips such an element. In return, whole-valued text such as `"17.0"` or
  `"1e3"` in an `integer` field is now read as that integer; it used to be unreadable.
  - *Who is affected:* integrations sending fractional values to `integer` fields, very large integers,
    or numbers with extreme exponents. Rules over well-formed data are unchanged.
- **A structure in a `text` field is undecided.** A map or list where text is declared used to be
  compared as its `toString()` (`{first=Ann}`); the field now reads as unreadable, so the condition is
  undecided. Other scalars (numbers, booleans, ids) are still read as their text.
  - *Who is affected:* records that put an object or array into a field declared `text`.
- **`regex` tests the whole value, however long, and stops a runaway pattern after 200 ms.** The old
  10,000-character cap answered `false` for a longer value, so padding a value past the limit slipped it
  past a blocklist pattern and made `not ... regex` true. The cap is gone: a padded value is matched in
  full, so padding no longer changes the result. Instead each value gets a 200 ms budget; a pattern that
  backtracks exponentially (such as `^(\w+\s?)*\1$` on a long word followed by `!`) used to block the
  evaluating thread and is now stopped; so is a pattern whose recursion overflows the stack (such as
  `^(a|b)*$` on a very long value), which used to throw `StackOverflowError` out of `evaluate`. Its
  condition is undecided — a rule with a `not_exists` branch
  takes it for both `regex` and `not ... regex`; a rule without one still reads `not <undecided>` as
  true, as for any missing value. `extract … regex(…)` gives no value (`null`) when it runs out of time
  or stack.
  - *Who is affected:* rules using `regex` or `extract` on fields that can hold very long text, and rules
    with patterns that backtrack heavily.
- **`==`, `!=` and field-to-field comparisons on `date_time` fields keep the time of day.** The
  value-expression path read a `date_time` as its calendar day, so `bookedAt < registeredAt` was false
  for 09:00 against 17:00 on the same day, and `bookedAt == "2024-06-15T09:30:00"` was undecided while
  `bookedAt equals "…"` was true. A text literal compared with a declared `date` / `date_time` field is
  now read under the field's declaration — ISO or its `format` — as the named operators always did, so
  `invoiceDate == "31.01.2024"` (with `format: dd.MM.yyyy`) works too. Two `date_time` values compare at
  time precision; as soon as one side is a `date`, the comparison is by calendar day, as before. A
  date-only literal on a `date_time` field without a `format` (`bookedAt == "2024-06-15"`) still compares
  by calendar day.
  - *Who is affected:* rules comparing `date_time` fields with each other or with `==` / `!=`, and `==` /
    `!=` on formatted date fields. Such rules used to be undecided or compared by day; they now answer at
    time precision as RULE-SPEC documents.
- **A date literal compared with `==` / `!=`, or written left of a comparison, that does not parse under
  the field's declaration is a load-time error.** `dueDate == "2024-01-31"` on a field with
  `format: dd.MM.yyyy` used to be read as an ISO date and compared; it is now rejected by validation with
  the message the named form gives
  (`Invalid date '2024-01-31' for field 'dueDate'; expected format 'dd.MM.yyyy' (e.g. "31.01.2024")`).
  A literal that is no date at all (`createdAt == "tomorrow"`) used to load and never decide; it is
  rejected too. A date-only literal on a `date_time` field without a `format` (`bookedAt == "2024-06-15"`)
  stays valid and compares by calendar day. A literal inside a filter predicate is not affected: the
  element is read as written there, so its literal stays text.
  - *Who is affected:* rule files with such a literal — they **stop loading**.
  - *How to adapt:* write the literal in the field's `format` (or ISO when it declares none).
- **A date-only literal on a `date_time` field is accepted by every operator.** `bookedAt lt "2024-06-16"`,
  `bookedAt >= "2024-06-15"`, `bookedAt between "2024-06-01" "2024-06-30"` and `bookedAt in ["2024-06-15"]`
  were rejected at load time (the message asked for `YYYY-MM-DDTHH:MM:SS`), while `bookedAt == "2024-06-15"`
  was accepted. All spellings now accept it and compare by calendar day: `bookedAt lt "2024-06-16"` is true
  for 23:59 on the 15th. A field with a `format` still accepts only literals in that format.
  - *Who is affected:* rule files with such a literal — they failed to load and now load.
- **Inside a string, only `\"` and `\\` are escapes.** Every other backslash used to swallow itself, so
  `regex "^DE\d{20}$"` tested `^DEd{20}$`. It is now kept as written; `"^DE\\d{20}$"` still means the same.
  The editor writes strings it generates with both escapes, so they read back unchanged.
  - *Who is affected:* rules with a backslash before any character other than `"` or `\` in a string —
    almost always a regex that silently matched something else. Such a rule now tests the pattern as
    written, so its result can change.
- **`sum`, `avg`, `median`, `min`, `max` and `subtract` read numeric text.** A collection member arrives
  as the text the record held; `orders: [{amount: "10"}, {amount: "20"}]` summed to `0` and averaged to
  missing, while `sumByKey` read `30`. All aggregates now read members the way `sumByKey` and declared
  fields do: `"10"` is `10`; text that is no number is still skipped.
  - *Who is affected:* integrations sending numbers as JSON strings inside collections.
- **A division that divides evenly is exact.** `0.123456789012 / 2` gave `0.0617283945` (always ten
  places); it now gives `0.061728394506`, and `10 / 4` gives `2.5` instead of `2.5000000000`, as RULE-SPEC
  §5.9 documents. A division that does not terminate is still rounded to ten places, half-up.
  - *Who is affected:* rules comparing a quotient against a literal with more than ten places, and
    consumers reading a quotient from `variables` or an action argument (its text no longer carries
    trailing zeros).
- **A manifest may reference files above its own folder.** `../shared/schema.yaml` used to fail with
  "escapes base directory" in the engine and for rule files in the editor, while the editor accepted it
  for schema and action links. Engine and editor now resolve every path the same way: `../` is allowed
  for schema, action and rule files, on the filesystem and on the classpath (down to the classpath
  root), and an absolute filesystem path is used as it is. See *Security*.
  - *Who is affected:* manifests that share files between projects — they now load. Save As in the editor
    does not copy a rule file outside the project.
- **Editor: the project is unsaved while any rule file or the manifest has unsaved changes.** The Save
  button, Cmd+S and the close prompt used to look only at the file on screen, the schema and the
  actions. An entry added, renamed or relinked, or a rule file edited and then left for another file,
  now counts too. Showing "All files" without editing it no longer counts as a change. Switching entries
  still asks only about edited files, since manifest changes travel with the switch.
  - *Who is affected:* editor users working with several rule files or manifest entries.

### Fixed
- **Editor: Save wrote only the rule file on screen.** Editing `a.rule`, switching to `b.rule` and saving
  wrote `b.rule`, reported "Saved", and lost the edit to `a.rule` on close. Save now writes every rule
  file of the active entry whose working copy differs from what was last read or written. An edit made in
  the joined "All files" view cannot be attributed to its files; Save now refuses it with "Switch to a
  single file to save" instead of reporting success.
  - *Who is affected:* editor users with entries of more than one rule file.
- **Editor: "Reload" after a disk conflict could write one entry's content into another's files.** The
  reload read the project back with its first entry on screen while the save target stayed on the entry
  that was open. It now keeps the session in step and returns to that entry; a project that can no
  longer be read shows an error instead of silently keeping stale buffers.
  - *Who is affected:* editor users answering a disk conflict with "Reload" on any entry but the first.
- **A JSON number that overflows a double no longer fails evaluation.** `1e400` arrives from Jackson as
  infinity, and reading it threw `NumberFormatException` out of `evaluate`. It is now unreadable like any
  other value that is not a number.
  - *Who is affected:* integrations whose input can carry out-of-range numbers.
- **An ISO timestamp string on a field without a `format` is readable.** `"2024-06-15T09:00:00"` on a
  `date` field was unreadable, though RULE-SPEC says a value carrying a time is cut to its date; and
  `"2024-06-15T09:00:00Z"` on a `date_time` field was unreadable while the same `Instant` worked. Both
  are now read — an offset is resolved at UTC first. Literals in rules keep their strict spelling.
  - *Who is affected:* integrations sending ISO timestamps as strings; such conditions used to be undecided.
- **`1.2.3` is a syntax error with its line.** It passed validation and then failed compilation with a
  bare `NumberFormatException`. A number now ends at its second dot, and the parser reports the position.
- **Catalog exports name `take`, `takeLast` and `sortBy` outside an aggregate.**
  `take(priorityCustomerIds, 1) contains "acme"` was described as if it read every id; it now reads
  "the first 1 priorityCustomerIds includes "acme"". A slice or sort also marks where the measured member
  starts, so `count(take(customer.orders, 3))` names `customer.orders` instead of splitting it.
- **Markdown export: rule text renders literally, and the glance table lists the missing-data outcome.**
  `` \ ` * _ [ ] < > `` in descriptions and condition sentences are escaped, so `regex "^A*B*$"` no longer
  turns into emphasis and `"<b>"` into HTML. The "At a glance" outcome cell now includes "when missing …"
  outcomes, as the Word export already did; both share one helper.
- **Editor: Save and Save As no longer replace a file this session never read.** Save As into a folder
  holding another project's `rules/pricing.rule` replaced it silently, and two entries whose ids slug to
  the same default path (`eu` / `EU`) wrote the same `schemas/eu-schema.yaml`. Both now ask with the
  "Changed on disk" dialog before overwriting. Save As copies nothing until every question is answered,
  and a Save As that is cancelled or fails leaves the open project as it was, with nothing unsaved that
  was saved before.
- **Editor: a save waiting for an answer creates no folders.** Save and Save As created empty `rules/` and
  `schemas/` folders before asking; folders are now created only when a file is written into them.
- **Editor: Save As copies the schema and actions of every entry.** Only the open entry's were written to
  the new folder, so the new manifest named the other entries' `schemas/…` files without them existing.
- **Editor: a link that leaves the project through `..` later in its path counts as shared.**
  `rules/../../shared/x.rule`, `./../x.rule` and `..\x.rule` were treated as inside the project: Save As
  copied them outside the new folder and Save wrote them without asking.
- **Editor: saving through a symbolic link keeps the link.** The atomic write replaced the link with a
  plain file; it now writes the file at the end of the link chain, creating it if it does not exist yet.
  Save As writes its copies the same way.
- **Editor: Save As asks before replacing a shared file that changed on disk.** A rule, schema or actions
  file linked from outside the project lost the version it was read with, so after approving the
  "outside the project" question Save As wrote the old content over a teammate's change. It now shows
  "Changed on disk" first, as Save does.
- **Editor: an answer given for one save is not reused by the next.** Approving an overwrite and then
  cancelling the following question kept the approval, so a later Save replaced the file without asking
  even after it changed again on disk. Cancelling a question or a failed save now forgets the answers.
- **Editor: Save As re-points rule files linked from outside the project.** `../shared/x.rule` kept its
  old relative path and broke at the new depth; it is now rewritten like schema and action links.
- **Editor: files are written atomically.** Project files, exported shared files, rule overviews and
  PNGs go to a hidden sibling first and are then moved into place, so a failed write leaves the old file
  intact.
- **Editor: removing an entry compares paths, not text.** With `rules/common.rule` in one entry and
  `./rules/common.rule` in another, removing the first deleted the second's file.
- **Editor: a failed manifest write after removing an entry is reported.** It used to show "Removed …"
  while the manifest on disk still named the entry; it now shows "Manifest not updated".
- **Editor: the rule overview export reads the saved files.** It read the working copy despite saying it
  excluded unsaved edits, and a file that did not parse silently dropped its rules; the export now reads
  from disk and refuses with "<file> does not parse", or with "<file> is not saved yet" for a file the
  manifest names that is not on disk. After a save or Save As, files are read from the project's new
  location.
- **Editor: cancelling the PNG export no longer reports "Diagram exported as PNG".**
- **Editor: saving a sample writes its rule files and leaves it clean.** Only the schema, actions and
  manifest were written, and the sample stayed "unsaved".
- **Editor: leaving an edited "All files" view asks first.** Opening a single file dropped the edit
  silently; the editor now asks to discard it or stay.
- **Editor: a string with escapes is highlighted up to its closing quote.**
- **An aggregate over document data inside a filter is computed once.**
  `transactions[amount > avg(transactions.amount) * 3]` recomputed the average for every element, which
  made the filter quadratic in the collection's size. Such an aggregate is now shared by all elements;
  results are unchanged.
  - *Who is affected:* rules filtering large collections against an aggregate of the same data.

### Security
- **A runaway `regex` no longer blocks the evaluating thread (ReDoS).** A rule-authored pattern that
  backtracks exponentially could hold a thread for minutes on a short value. Each `regex` test and
  `extract … regex(…)` now has a 200 ms budget; past it the condition is undecided and the extraction
  gives no value. See *Changed*.
- **Manifests can reference any file the process can read.** With `../` and absolute paths allowed, a
  manifest decides which files the engine and the editor read (and the editor writes, on save). Load
  manifests only from trusted sources — never from user uploads or other untrusted input.
  `ManifestPathResolver.resolveWithinBase` remains for callers that want to check containment themselves.
  - *Who is affected:* applications that loaded manifests from untrusted sources and relied on the old
    "escapes base directory" check.

## 1.13.0

### Changed
- **Dependencies updated to their latest stable versions.**
    - Gradle wrapper 9.7.0 → 9.8.2
    - Kotlin 2.4.10 → 2.4.21 (`settings.gradle` had still pinned 2.3.21 and is now aligned with the version catalog)
    - Compose Multiplatform 1.11.1 → 1.12.2
    - Jackson 3.2.2 → 3.2.4
    - JReleaser 1.25.0 → 1.26.0

- **The Rules area's Visual tab is a three-column workspace, and the editor opens under the row.**
  This is the first part of the rule builder redesign for complex rules. Specifically:
  - **Navigator.** The file-and-rule tree is replaced by the run order: every rule of the entry numbered
    across files, each carrying `↓ reads`, `↑ publishes` and `stops run`, derived the way the board
    derives them. A read with no earlier publisher is shown in the warning colour.
  - **Context bar.** One bar above the canvas holds a clickable trail — file › rule › group ›
    condition › side › nested level — the current editing mode with `Esc` to go up one level, and a
    single checks counter that opens the drawer's Checks tab. It replaces the **formula bar**, which is
    removed, and the diagnostics strip under the window, which is no longer shown in this tab.
  - **Edit in place.** Clicking a condition, a part of it, a group or an outcome row opens its editor
    directly under that row instead of in the right-hand Inspector. Nested levels open in the same place.
    Choosing a row on the board opens it in the outline.
  - **Context column.** In this tab the right-hand panel is the context: a test record with Run, what the
    selected rule did with it (its lane, its outputs, each condition's answer), and the names that can be
    used at the current selection — the record's fields and earlier rules' variables, or the members of
    the element inside a `where`.
  - **No overlap at any window size.** Only the middle column is elastic; the navigator and the context
    column have fixed widths, and the workspace clips and scrolls inside itself. `WorkspaceLayoutTest`
    checks it at 1920 × 1080, 1536 × 864 and 1280 × 720.
  - **Drawer.** The dock under the canvas is titled "Rule text" and sits under the workspace only.
- The Loan Decisioning sample has a new rule, `refer-concentrated-debt`, with a computed comparison
  inside a group — the shape the redesign is aimed at.

### Fixed
- **A row with a named operator no longer shows a warning it does not have.** Opening a valid row such
  as `purpose contains "rent"` showed "'contains' only exists as a named operator on a plain field …",
  which read as a validation error. The reason belongs to the Aggregate, Calculation and Function kinds,
  which stay unavailable while the operator is `contains`; it is now shown only when one of them is
  clicked.

## 1.12.0

### Changed
- **Every editor area now has the same top bar, and the application bar fits a small window.**
  The four areas had four different headers: the Rules area put a "Rule Editor" title over a bordered,
  icon-led mode toggle with a *second* row of buttons underneath; the Schema and Actions areas put a
  full-width linked-file bar over a filled-pill tab strip and offered no actions at all; the Manifest
  area had only the strip. They also named the same two modes three different ways — Builder / Code,
  Visual / YAML, Builder / YAML.

  There is now one `AreaHeader` with four slots in one order — **title · the file it is bound to ·
  Visual / Code tabs · actions** — and the panel underneath is the only thing that differs between
  areas. Specifically:
  - **One vocabulary.** The model-editing tab is **Visual** and the text tab is **Code**, everywhere.
    "Code" rather than "YAML" because the Rules area's text is the rule DSL, and a word that works for
    three areas out of four is what produced the drift in the first place. The enum constants are
    unchanged; only the display names moved, onto the enums themselves.
  - **A binding chip replaces three controls.** The Rules area's unlabelled `☰` file menu, the Schema
    and Actions areas' full-width `LinkedFileHeader`, and the Manifest area's nothing at all are one
    chip in one position: `FILE fraud-detection.rule ▾`, with `SHARED` / `NOT FOUND` as badges and
    link / change / unlink in its menu. Schema and Actions get a row of vertical space back.
  - **Actions are ranked instead of squeezed.** The primary verb keeps its label at every width, the
    secondary ones fall back to their glyphs while keeping their accessible names, and the rare ones —
    the two rule-overview export formats, the per-area *Save … As…* — live in a `⋯` menu. The row this
    replaces shared one line with the fixed-width tabs, so every shortfall came out of the buttons and
    the last label wrapped one letter per line.
  - **The Outline / Board switch moved off the canvas** into the header beside the tabs, styled as a
    subordinate pair: every view switch in the app is now in one strip, and `subordinate` styling is
    what keeps it from reading as a sixth mode tab. The diagram-view picker sits in the same slot in
    Diagram mode, for the same reason.
  - **The mode is workbench state.** `RuleWorkbenchState` already had `schemaMode`, `actionMode` and
    `manifestMode`, but nothing read them: the real mode lived in `YamlModelSync` for two areas and in
    a `remember` for the third, while the view model held three decoy fields. Now all four modes are
    dispatched and read from one place, and `YamlModelSync` has no mode at all.
  - **The application bar collapses instead of overflowing.** Eight text buttons in a fixed row — New /
    Open / Save / Save As / Save Schema As / Save Actions As / Inspector / theme — became a `Project`
    menu and a `Save` split button whose caret holds *Save Project As…* and the two shared-file
    exports. Save is the one accent-coloured control in the bar, and an `UNSAVED` badge carries what
    the `•` on its label used to. Below 1300 px the wordmark goes, below 1100 px the badge and the
    button labels go; nothing is dropped and nothing overflows.
  - **The bars are labelled in words, not glyphs.** At 12 sp every download / open / expand arrow in
    the available fonts (`⤓ ↧ ⇩ ⤒ ⤢`) renders as a hairline, so the application bar now reads
    *Project ▼ · Save ▼ · Inspector · ☀*, and a header action with no legible glyph moves into the `⋯`
    menu when the bar is short instead of shrinking to a symbol nobody can read. Menu carets are `▼`
    rather than the smaller `▾`, which was a smudge at this size — and the caret is the only thing
    saying a control opens. The pictograms that stayed are the ones that survive the size: the theme
    toggle's sun and moon, the tab marks (`⊞ { } ⬡ ▷ ▦`), `✓` and `⋯`.
  - **A selected tab is legible in both themes.** The mode tabs drew their selected label in the theme's
    primary text colour on a fixed accent fill, which in light mode was near-black on blue.

  `ViewModeToggle`, `CanvasSwitch`, `LinkedFileHeader`, `ExportOverviewButton` and the three
  `*ModeTabs` wrappers are gone; four copies of the dropdown-menu styling became one `HeaderMenu`.

### Added
- **Every editor now shows the file it is about to write, under the canvas, without leaving the canvas.**
  A resizable, read-only, syntax-highlighted preview dock sits beneath the Builder's two canvases and the
  Schema, Actions and Manifest editors. It shows the **whole file** with the current selection
  highlighted — the open rule as a block and the selected condition row as a line inside it, or the
  selected field, action or manifest entry and everything under it — plus a Checks tab whose count is on
  the tab, so a problem is visible before the panel is opened rather than after the edit is saved.

  Drag its top edge to resize it, double-click to reset; the height is remembered and shared across
  areas, while whether it is open is remembered per area. It starts open in the Builder, because seeing
  the DSL a row generates is how the Builder teaches the language, and closed elsewhere.

  Three things this replaces or fills in:
  - the Builder's old `GENERATED DSL` strip, which showed only the generated rule, was collapsed by
    default, was not highlighted, could not be resized, and matched the selected row by trimmed text —
    so an identical row in another rule lit up alongside the real one. The mark is now a character range
    scoped to the rule's own block;
  - the **board canvas had no such panel at all**, and now shares the Builder's;
  - the **Manifest YAML tab was the only YAML in the app shown as plain, unhighlighted text**, although
    it is the file that decides what runs in what order. `YamlEditorType` gained `PROJECT_MANIFEST`, and
    the highlighter now colours entry ids, file references and `scope` — which also put the `editorType`
    its list-item styling had been ignoring to use.

- **A manifest path can be chosen from a file dialog instead of typed.** `Choose…` sits beside every path
  field in the Inspector — the two schema files and each rule file — and writes the chosen file **relative
  to the manifest**, which is how a manifest addresses its files and what keeps a project portable when
  it moves.

  Typing stays the primary control: a path in a manifest is often one that does not exist yet (the saver
  creates `rules/` and `schemas/`), and a dialog cannot offer a file nobody has written. Rule-file rows
  were in fact the worse case before this — they had **no editor at all** and nothing to offer as an
  option, so a mistyped path could only be removed and added again.

  Before the project's first save the button is greyed out and says why, on hover and again under the
  field: a manifest path is relative to the manifest file, and a project that has never been saved has no
  manifest file for it to be relative to. Writing the absolute path instead would produce an entry that
  resolves on one machine and nowhere else.

- **The manifest now shows what its file order actually decides.** Each rule file's row carries what it
  publishes (`↑$tier`) and what it reads (`↓$tier`), and a read no earlier file publishes is marked on
  the row and named in Checks: *"reads `$tier` before any file publishes it, so it resolves to null on
  every run."* This is the one property of a manifest that no single-file view can see, because it is a
  property of the **order** — the same two files in the other order turn a working entry into one where a
  rule parses, validates, runs, and silently never fires. It sits beside the reordering control, and is
  computed by the same `VariableFlow` derivation the board uses, so the two cannot give different
  answers.

### Fixed
- **Two ordered declarations were being edited as unordered sets, and the control could not express what
  the file means.** Both are now edited in the Inspector as ordered lists, with move and remove per
  position:

  - an action's `argTypes` is a **positional parameter list** — `Validator` checks the argument count and
    then the type at each index. Rendered as a row of tick-boxes, `audit(string, integer)` and
    `audit(integer, string)` were indistinguishable, `audit(string, string)` was **unreachable**, and
    unticking then re-ticking a chip silently rewrote the signature;
  - a field's `normalizers` is a **chain** applied left to right. `NormalizerRegistry.applyAll`
    documents the counter-example: `trim` then `lowercase` is not the same chain as the other way round
    once `collapse_whitespace` is between them. The order was whatever order the boxes happened to be
    clicked in, invisible and unsettable — and the compiler and `PreparedRuleContext` both apply exactly
    that chain, so getting it wrong stops a rule matching its own data.

  Both are covered by round-trip tests through the real bridges and the real loaders.

- **Renaming the active manifest entry no longer empties the working copy.** The session and the editor
  each hold their own idea of which entry is selected, and nothing kept them in step: renaming the entry
  moved the session's but not the editor's, so the next lookup asked the manifest for an id it no longer
  had, found no rule files, and wrote an empty map over the rules in memory. The editor now adopts the
  session's entry whenever the manifest is applied or saved, and the invariant has a test of its own —
  which was verified by reverting the fix and watching it fail with the empty list.

- **An operator the field's type forbids now says why, and can be removed.** It used to be appended to
  the row with a bare warning glyph and no explanation. It stays visible — it may be in the file
  legitimately, or the type may have changed under it — and clicking it removes it, so a schema can be
  repaired without going to the YAML tab.

- **A nested schema member can be inspected.** The info button was offered on top-level rows only,
  because the Inspector resolved a field by top-level id; it now walks the dotted path segment by
  segment, which is also what keeps `existingLoans.lender` and `applicant.lender` apart.

### Changed
- **The Schema, Actions and Manifest editors are now outlines, not tables.** One line per declaration,
  read rather than edited; the Inspector does the editing. `FieldSchemaTable` drew `Path / Alias / Type /
  Normalizers / Operators` column headers and then, beneath them, a bordered **card** per field holding
  three text fields, a dropdown and two buttons on its first line plus Format, Normalizers and Operators
  lines under it — so the headers described columns that did not exist, a field cost three to five rows,
  and because every cell was a live text box the schema could only be edited, never read. Twelve fields
  used to be two screens; it is now twelve lines.

  What each line says is what the file will say: the path, the alias a rule may use, the declared type,
  the normalizer chain **as a chain** (`trim → lowercase`), and the operators. An action is shown as the
  call a rule makes — `audit(string, integer)` — because arity and order are the declaration. A manifest
  entry's properties sit on one rail with its rule files numbered in run order, and its two paths are
  **links**: clicking `schema.yaml` opens the Schema area.

  Nested schema members use the Builder's bracket-rail geometry, coloured per depth, so nesting is read
  rather than counted — and **the whole row is the click target**. The 36 dp `ⓘ` button existed for a
  stated reason, "every cell is a text field, so a row-wide target would fight the editing under it",
  and that reason went with the text fields.

  Also new on every row: how many loaded rules read a field or emit an action, with `unread` / `unused`
  called out; and per-row issues where the declaration is made. Deleting a field a rule reads, or an
  action a rule emits, is **refused with the reason** — the same rule the Builder already applies, for
  the same reason: a gesture that springs back silently is indistinguishable from a broken one.

  Removed with them: `NormalizerSelector`, `OperatorSelector`, `ToggleChip`, `HeaderCell` and
  `PathListEditor`, which nothing else used. `PathListEditor` is worth naming — it is the component whose
  inability to reorder *was* the manifest defect, and `OrderedListEditor` replaced it.

- **Looking at usages no longer hides what you are working on.** `Usages` was a *mode* of the Schema and
  Actions areas and `Checks` a mode of the Manifest, so seeing which rules read a field replaced the
  field you were editing. All three are now tabs of the dock, beside the file preview and under the
  canvas that stays on screen — which is what they were always for. `SchemaMode.USAGES`,
  `ActionMode.USAGES` and `ManifestMode.CHECKS` are gone, along with the two "shown here in a later
  phase" placeholders that stood in when the platform supplied no diagram.

  A check is no longer a sentence, either: each one carries the declaration it is about, so the row is
  clickable and selects it. The manifest's checks moved to the same shape, which is how the entry that a
  duplicate id or an unresolved read belongs to became something you can click rather than read.

- **Picking a scope moved to the Inspector**, which is where writing happens. The canvas shows the scope
  and the engine's verdict on it; the Inspector offers the collections the schema declares, keeps an
  off-list value visible and marked rather than silently swapping it, and says when there is no schema to
  check a name against at all.

- **The Inspector edits; the area panels no longer own their model.** `FieldInspector`,
  `ActionInspector` and `ManifestInspector` were read-only summaries sitting beside tables where every
  cell was a live text box — the wrong way round in both directions. The schema and action models are
  hoisted out of their panels into one holder each, so the panel and the Inspector read the same object
  and cannot disagree; the Inspector is now the only writer. The manifest's **rule files are reorderable
  for the first time** — their order is the run order, and a `$variable` is visible only to the files
  after the one that sets it, so this was the one thing in the file that changes behaviour and the one
  thing that could not be edited as what it is.

- **The visual builder no longer rewrites your operator when you build a computed condition.** The
  "make it a computed comparison" action was a one-way door with no inverse, and it hard-coded `==` — so
  `amount >= 300` came back as `amount == 300`. It also silently dropped `between`'s upper bound, the
  list behind `in` / `containsAny` / `containsAll`, and `ignoreCase`. Because the builder regenerates the
  whole rule text on every edit, that was data loss in the rule file rather than only on screen.

  A row's form is now *derived* from its operands, the way the parser derives it from the text: a plain
  field path against a literal or a list is a simple condition — the only form the named operators exist
  in — and anything computed is a value-expression comparison. There is no action to convert between
  them, because choosing a computed operand *is* the conversion. Where a named operator has no computed
  spelling, the builder refuses with a reason naming the operator instead of reinterpreting the
  condition.

- **Switching one side of a condition to a different kind keeps the path it was built on.** It returned
  the schema's first field instead, so switching `abs(sum(invoices.amount) - …)` to a plain field lost
  `invoices.amount` and offered something unrelated. The path is now carried through from wherever it was
  buried — an aggregate's path, a call's field argument, a calculation's first field term — so a kind
  switch is reversible however deep the operand was.

- **Renaming a rule is back on the rule's own id** in the builder, committing on Enter or on losing
  focus.

### Added
- **The rule builder has two canvases over one rule**, switched on the canvas itself rather than in the
  mode tabs, because both show the same rule with the same selection and the same inspector.

  The **outline** reads the whole rule top to bottom at one line per condition, with `AND` / `OR` on the
  gutter and groups as bracket rails. Every part of a row is a click target, so a sub-expression four
  levels down is one click from being edited — and because editing happens in the inspector, the row
  being worked on never moves or changes height. This replaces a stack of bordered cards in which a rule
  with all three branches was five cards, so `when` scrolled out of sight while its outcome was edited.

  The **board** shows every rule in evaluation order along the top, grouped by file, with what each rule
  reads and sets and whether it halts the run; then this rule as nested condition rails and three
  outcome lanes side by side. Conditions are grouped by dragging one row onto another, and an action or
  assignment is moved between branches by dragging its card between lanes. A refused drop says why.

- **`$variable` flow across rules.** Clicking a variable chip on the board lights up every rule that sets
  it and every rule that reads it. Only a rule earlier in the run publishes to a later one, so a rule
  reading a variable that nothing before it sets is called out explicitly — that rule parses, validates,
  runs, and can never fire, and nothing in the tool could say so before.

- **A formula bar over both canvases.** The selected condition appears as editable text; type
  `count(invoices) > 2` and the row rebuilds. It is validated as you type and applied on Enter, and
  nothing is applied unless it parses. It reuses the engine's own parser rather than a second one, so an
  expression the bar accepts is one the engine accepts.

- **The generated DSL under the outline**, collapsible, with the selected row's line highlighted, plus
  the open file's diagnostics. Previously the only way to see what the builder was about to write was to
  switch to the code view — by which point it was already written.

- **Incomplete condition rows say what they still need**, inline, recursing into arguments and terms so a
  hole several levels down is named. A row that is half-filled generates text that does not parse, and
  the builder now says so while it is being written rather than after the file has been rewritten.

- **The right panel can be dragged wider.** A handle sits in the gap between the centre panel and the
  right panel; the width it is set to is remembered between launches, and clamped so neither panel can be
  squeezed to the point where the drag handle itself is unreachable. The Inspector's default width is
  unchanged — this is for the cases where a deep expression needs more room than the default gives it.

### Changed
- Sections are separated by a rule with real space around them, in the builder's outline, on the board,
  and inside the inspector. At the old spacing the parts of a rule — the condition and the up-to-three
  outcomes — read as one continuous list of boxes, which is the wrong reading: they answer different
  questions.

- The inspector's breadcrumb sits on its own labelled surface, separated from the editor below it, so
  what moves you and what edits the rule are visually distinct. Going back up a level is now a named
  button — "← back to comparison" — in its own fixed position rather than the leftmost of a row of
  identical crumbs, which moved as the trail grew.

- A rule's missing `else` / `not_exists` branches are offered as one compact row rather than two
  placeholder sections, so the empty part of a rule no longer takes more room on screen than the part
  carrying its logic.

- The inspector is now the builder's single editing surface. Operands were previously edited in panels
  that expanded underneath the row, one at a time, which pushed the row being edited off screen for a
  deep expression and made two sub-expressions impossible to compare. Depth is now navigation — a trail
  in the panel header, with one click back — instead of layout.

- Path segments show their `where` filters, ordering and `first`/`last` bound on separate cards, all
  visible at once, instead of behind a drawer on a pill. A silent filter, or a silent truncation that
  decides which elements the filter then sees, is exactly what should not need a click to discover.

## Release 1.11.0

### Added
- **`isAvailable` now answers `false` for a collection that arrived empty.** It asked only whether the
  value was missing, and a whole collection or string set read by name arrives as an empty list rather
  than as nothing — so `isAvailable(transactions)` was `true` for `transactions: []`, while the same
  question asked of a nested path, `isAvailable(account.transactions)`, was `false`. Both now agree, and
  both match what the language reference has always promised: an absent field, a `null` and an empty
  collection are the same answer to *does the record carry this at all*.

- **`isEmpty` asks the narrower question.** With `isAvailable` answering `false` to both, nothing could
  tell a collection that arrived empty from one that did not arrive. `isEmpty` is `true` only for a
  collection the record actually carries and that holds no elements, so the two together name all three
  states:

  | the record carries | `isAvailable` | `isEmpty` |
  |---|---|---|
  | nothing at all | `false` | `false` |
  | an empty collection | `false` | `true` |
  | one or more elements | `true` | `false` |

  ```
  rule "no-transactions-on-file" {
    description "The account exists but carries no transactions."
    when
      isEmpty(transactions)
    then
      flag "empty-statement"
  }
  ```

  It accepts a decorated path too, so `isEmpty(orders[total > 100])` asks whether the filter selected
  nothing. Unlike `count(orders) == 0` it is *decided* for a collection the record does not carry,
  which is what lets it guard a rule — see the propagation rule under **Changed**.

- **`ignoreCase` can be written on a symbolic comparison.** It was readable only after a named
  operator, so `purpose contains "rent" ignoreCase` worked while `$topic == "Billing" ignoreCase` was a
  parse error. The gap mattered: a variable and an aggregate *always* take the value-expression path,
  and a normalizer declared on a field cannot reach a value a rule computed — so there was no way to
  compare one case-insensitively at all.

  Both operands are folded once before any operator reads them, so `==`, `!=`, `contains` — as a
  substring test and as a membership test — and `in` all honour it. Non-text operands are untouched.
  The Builder offers the toggle on a comparison row again; it used to emit the word into text the
  parser then rejected, which produced a rule file that would not reopen.

- **`in` works on every scalar type, not only on text.** `statusCode in [401, 403]` — the obvious way
  to write a set-membership test against a number — was rejected by the validator and threw in the
  compiler; `integer`, `decimal`, `date` and `date_time` now accept it alongside the comparisons they
  already shared. List items are written in the same spelling a single literal for that field would
  use, so a date list is read under the field's declared `format`, and a decimal matches by value:
  `amount in [1, 2]` finds `2.0`.

  ```
  rule "auth-failure" {
    description "The request was rejected for an authentication reason."
    when
      statusCode in [401, 403]
    then
      flag "auth-failure"
  }
  ```

  The editor offers it wherever the engine allows it, and its completion snippet is now typed like the
  field — it used to insert `["a", "b"]` on a numeric field, which the validator then rejected.

### Changed
- **A missing value now propagates as undecided through every expression.** `count` answered `0` for a
  collection the record did not carry, `subtract` answered `0`, `every` was vacuously `true` and `any`
  was `false` — each inventing an answer for data that never arrived, so a rule could not tell
  *counted nothing* from *had nothing to count*. One rule now holds throughout the language:

  > A missing value propagates as undecided through every expression. `isAvailable()` and `isEmpty()`
  > are the only two that consume it and answer a plain boolean.

  A collection that arrived **empty** is unaffected — it is data, and each function still reduces it to
  its identity: `count`, `sum` and `subtract` answer `0`, `every` is vacuously true, `any` is false,
  and `avg` / `median` / `min` / `max` have no identity so they stay undecided.

  **What this changes for existing rules.** A rule that declares **no** `not_exists` branch behaves
  exactly as before: an undecided condition takes `else`, which is where a false one already went. A
  rule that **does** declare one now routes an aggregate over a missing collection to `not_exists`
  instead of `else` — it reports "no data" rather than "no match", which is what the branch is for.
  Inside such a rule, `not count(x) > 0` becomes undecided rather than true.

  Two idioms need attention. An unconditional guard written as `count(x) >= 0` is no longer
  unconditionally true — use `isAvailable(x)` or `isEmpty(x)`, the two that are always decided. And
  `count(x) == 0` is now a *correct* emptiness test rather than one that also matched a record with no
  collection at all.

- **`sum` over an empty collection is `0` however the path is spelled.** `sum(transactions)` answered
  `0` while `sum(transactions.amount)` was undecided, because a projection over zero elements selected
  nothing and collapsed to the same value an absent field produces. The two spellings now agree.

### Fixed
- **A comparison that cannot be read is now undecided rather than false.** Two operands that are both
  present and still not comparable — a number against a text, two lists, an ordering over text — used
  to answer `false`. For `!=` that was the wrong way round: `count(orders) != "abc"` claimed the two
  were equal. Each is now undecided, the same answer a missing operand already gave, so a rule with a
  `not_exists` branch can see it. `contains` and `in` are unchanged: "not among these values" is a
  decided answer.

- **`contains` no longer changes meaning with the size of a collection.** A path that selects exactly
  one element collapses to a scalar, and `contains` read that as text — so
  `orders[paid == true].tag contains "prem"` was a membership test for a record with two matching
  orders and a *substring* test for a record with one, matching `"premium"` only in the second. The
  compiled path now carries its declared shape, and a collection-valued operand always means
  membership.

- **A field's declared `operators:` list now narrows the type's defaults instead of replacing them.**
  A schema could name an operator its type has no compile branch for, and the failure arrived as a
  `CompilationException` at load time instead of a diagnostic. Two cases reached evaluation instead: a
  `boolean` field compiled every declared operator to equality, and a `string_set` compiled
  `containsAll "x"` as `containsAny`. Declaring an unsupported operator is now a validation error
  naming the field, the type and what the type does support. `!=` stays legal to declare — the parser
  routes symbolic inequality through the expression engine, so no type's set names it.

- **`==` and `!=` now honour a field's declared `operators:` list.** Both are always routed through the
  expression path, where the whitelist was never applied — so a field declaring `operators: [contains]`
  still accepted `status == "x"`. Declaring `equals` continues to admit `!=`, since inequality is
  equality negated.


## Release 1.10.0

### Added

- **A collection can be put in order, with `sortBy`.** Until now element order was whatever the input
  happened to iterate in, which left the two order-sensitive constructs the language already had —
  `take` and `takeLast` — usable only against data the caller had pre-sorted. So the question rules are
  most often asked to answer could not be written at all: *the three largest orders* was only ever
  *the first three that arrived*.

  ```
  rule "large-order-concentration" {
    description "The three largest orders account for more than half the total."
    when
      sum(take(sortBy(orders, "total", desc), 3).total) > sum(orders.total) * 0.5
    then
      flag "concentrated"
  }
  ```

  `sortBy(path, asc|desc)` orders a collection of values or a `string_set` by the values themselves;
  `sortBy(path, "member", asc|desc)` orders a collection of objects by one of their members. The
  direction is required and a member name is always quoted, which is what keeps the two forms apart.

  Like `take`, it is written as a call but is **part of the path**, so projection, filtering, slicing
  and aggregation continue from it and the position is the meaning:
  `take(sortBy(orders, "total", desc), 3)` is the three largest orders, while
  `sortBy(take(orders, 3), "total", desc)` is the first three, put in order.

  Numbers order numerically, dates chronologically, text alphabetically, `false` before `true`; values
  of different kinds group by kind rather than ordering arbitrarily. The sort is stable, so ties keep
  their source order and a `take` after one is deterministic. Elements with nothing to order by — an
  absent member, a `null`, a nested structure — go **last in both directions**, so a descending order
  cannot promote a row that carries no value.

  Validation rejects what cannot work at load time: ordering something that is not a `collection` or a
  `string_set`, a member name given for a collection of plain values, a member omitted for a collection
  of objects, and a member the collection does not declare (with a "did you mean" suggestion) or that is
  itself a structure. `RULE-SPEC.md` §5.9 and
  [docs/expressions.md](docs/expressions.md#5c-ordering--sortby) document the contract.

- **The visual editor covers `sortBy` end to end.** An **order by** control in the path segment's
  drawer, with a member dropdown fed from the schema and an ascending/descending selector, pinned above
  the first/last bound because that is the composition an author almost always means; an ordering badge
  on the segment pill so it stays visible while the drawer is closed; highlighting and a completion in
  the code editor; and a round trip through the Builder's mapper and renderer, so editing a rule that
  contains an ordering no longer risks losing it when the rule text is regenerated.

### Fixed

- **Editing a path segment's filters no longer drops what sits beside them.** `BuilderPathStep.withFilters`
  rebuilt the decoration list by locating a slice by index, so any other decoration on the same segment
  was silently discarded. It now walks the list and substitutes only the filters, which is what lets an
  ordering and a bound coexist on one segment.

- **A path carrying only an ordering now takes the value-expression path.** `Parser.isModernExpression`
  recognised a filter and a slice as making a path multi-valued but not a sort, so
  `sortBy(tags, asc) contains "billing"` would have fallen back to the legacy named-operator path and
  been reported as an unknown field.

## 1.9.0

### Added

- **A rule can react to data a record does not carry, through a `not_exists` branch.** Until now a
  condition over an absent field was simply false, so `else` had to stand for both "the amount is too
  low" and "there is no amount" — and a rule set that needed to report the second could only leave the
  check out:

  ```
  rule "order-tier" {
    description "A large order is priority, a small one standard, an order with no amount neither."
    when
      amount >= 1000
    then
      label "priority"
    else
      label "standard"
    not_exists
      label "unknown"
      flag "no-amount"
  }
  ```

  Condition evaluation is now three-valued (`ConditionVerdict.TRUE` / `FALSE` / `UNKNOWN`) with Kleene
  propagation, so an undecided read only decides the rule when nothing else settles it:
  `false and unknown` is still `false`, `true or unknown` still `true`. `RuleMatch.branch` reports the
  new `RuleBranch.NOT_EXISTS`, and the trace records both the verdict and the branch the rule took.

  **Nothing existing changes.** A rule that declares no `not_exists` block reads an undecided condition
  as false exactly as before — including inside `not`, which is the one operator where the two readings
  differ, and which is why the documented guarded-accumulator pattern (`not $topics contains "x"` on a
  list nothing has filled yet) still fires. `RULE-SPEC.md` §5.12 and
  [docs/rules.md](docs/rules.md#missing-data--the-not_exists-branch) document the contract, including the
  one case to keep apart: a rule that guards on an accumulator should not declare `not_exists`.

- **The visual editor covers the new branch end to end.** A NOT EXISTS card next to THEN and ELSE, with
  the same row editors and the same add/drop behaviour; `not_exists` in the code editor's highlighting,
  block indentation and completions (offered after `then` and `else`, and not inside itself, matching
  where the parser accepts it); a **not exists** status in the test panel with its own filter and count,
  coloured orange because the rule produced output without deciding; undecided trace rows marked orange
  so a run can be read back to the field that was missing; and a *Not-exists actions* row in the
  inspector.

- **An action schema can declare that an argument is a variable**, with the new `variable_string` and
  `variable_list` argument types. Passing a variable to an action has always worked and is unchanged —
  `label $why` is still accepted for an action declared `argTypes: [string]`, unchecked — so this is
  opt-in metadata rather than a new requirement. Declaring it turns the argument into a checked
  contract: a literal is rejected, and so is a variable written with the wrong clause (`add` where
  `variable_string` was declared, or `set` where `variable_list` was, which the engine can tell apart
  because a name is either a plain value or a list). The editor reads the declaration too — the visual
  Builder edits such an argument with a dropdown of the variables of the right kind instead of a
  free-text box, and the code editor completes only those. No compiler or evaluator change was needed:
  a `variable_list` argument already arrived as a `List`, and an unpublished one as `null`.

- **`isAvailable(value)`** answers whether a record carries something at all — `true` or `false`, never
  undecided — so a rule can guard on availability without the guard itself becoming undecidable. It
  accepts a field, a nested path, a whole `object` or `collection`, an aggregate or a variable, and is
  the explicit form of the question a `not_exists` branch answers implicitly. One limit worth knowing:
  a value expression reduces an absent collection and an **empty** one to the same nothing, so
  `isAvailable(orders)` is `false` for `orders: []` — ask `count(orders) == 0` to test for emptiness.

- **`RULE-SPEC.md` now tells an assistant to validate its own output** (§10): how to add the dependency,
  which CLI mode to use, what the exit codes and JSON diagnostics mean, and to evaluate a record before
  handing anything over. The document has always been able to generate artifacts nobody had loaded.

- **`ValidatorCli` can validate a manifest entry**, with `--manifest <file> [--entry <id>]`, and
  directory mode gained `--actions`. Only the new mode covers what a manifest adds: the action schema,
  the file order that decides which variables are in scope where, and rule ids repeated across files —
  none of which the `--schema` + `--rules` mode can see. Every diagnostic names the rule file it came
  from, with a line relative to that file. `EntryValidator` is the same thing as a library entry point,
  for a tool that has to show a problem rather than just refuse to start.

  The README's CLI Quick Start was wrong and has been rewritten: `./gradlew run -PmainClass=…` resolved
  to `:ruleengine-ui:run` and started the desktop app instead of validating anything. The CLIs are
  ordinary `main` classes on the library's classpath — run them from a project that has the dependency.

- **The visual editor validates the whole project.** With a manifest open, **Validate** now checks every
  rule file of the entry in manifest order rather than the file on screen. A diagnostics row names the
  file it belongs to and opens it on click; editor underlines still come only from the open file, since
  another file's line numbers are not this file's.

- **The CLIs are runnable from this repository**, with `./gradlew :ruleengine-core:validateRules` and
  `:evaluateRules`, both taking `--args="…"`. They run from the repository root, so a relative path in
  the arguments means what it does at the prompt. `ValidatorCli`'s text output is now one diagnostic per
  line — `[SEVERITY] file:line:column message → suggestion` — instead of a single line of
  `ValidationDiagnostic(...)` for the whole entry, which was unreadable the moment there was more than
  one problem. A passing run also prints its warnings, which nothing else would ever surface.

- **The Inspector describes the rule you have selected, and there is now a way to open it.** The right
  panel's Inspector tab has been in the workbench for a long time, and for a long time it showed
  nothing but *"Select a field, action, rule, or condition to see details."* Not a regression — the
  selection it reads was never dispatched from anywhere. `SelectRule`, `SelectField` and `SelectAction`
  existed in the view model and had zero callers outside the tests, so four of the panel's five branches
  were unreachable code; only a condition row in Builder mode ever filled it, and Builder is not the
  default mode.

  The selection is now derived from the one value every view already highlights —
  `BuilderRulesController.selectedId` — rather than dispatched at each click site, so the rule tree, the
  table, the builder's header, a rename, an added rule, a loaded sample and a switch of manifest file
  all reach the panel through the same path, and a new path cannot forget to. Code mode has no rule
  selection on screen, so there the **caret** is the selection: putting the cursor in a rule block
  inspects that rule, and a caret between blocks keeps the last one rather than blanking the panel.

  Two things it used to get wrong are fixed in the same pass. The counts came from the *open builder
  rule* rather than from the rule the panel names, which in code mode meant reporting one rule's id
  beside another rule's conditions and actions; they now come from the selected rule's own state. And
  the diagnostics list was the whole buffer's, so every rule claimed its neighbours' errors — it is now
  narrowed to the rule's own lines. `UiDiagnostic` carries no file, so a diagnostic from another file of
  the entry can still land inside those line numbers: this is narrower, not exact.

- **A `ⓘ Inspector` button in the top bar**, next to the theme toggle, which opens the panel on the
  Inspector tab and closes it again when it is already showing — previously the only way in was to
  notice the 56 dp strip on the right edge and click it. The strip itself now carries the same glyph, so
  it says what it holds before the rotated label is read. The panel's open state and its tab are
  persisted the way the theme choice is, so a panel left open comes back open.

- **Field and action rows carry a `ⓘ` button that inspects them**, which is what makes `FieldInspector`
  and `ActionInspector` reachable at all. A button rather than a click on the row: every cell in those
  tables is a text field, and a row-wide click target would fight the editing it sits on top of. Offered
  on top-level field rows only — the inspector's field catalog is built from the schema's top-level
  entries, so a nested member's path would resolve to nothing.

- **"Usages" is a real count.** `FieldInspector` and `ActionInspector` both hardcoded `"0 rules"` behind
  a `// TODO`, which nobody could see while the panels were unreachable. Both now count the rules that
  read the field or emit the action, over the rules currently loaded, using the same `FieldUsage`
  analysis the field-flow diagram runs on. A rule naming a field twice counts once, a read through a
  `set` expression counts, and a rule emitting an action from both `then` and `else` counts once —
  only one branch of a rule ever runs.

  The panel's four dead buttons — *Duplicate*, *Delete*, *Edit field*, *Edit action*, every one of them
  an empty `onClick` — are gone rather than disabled. Nobody could reach them before; leaving them in
  would have made this change ship four broken buttons.

### Fixed

- **Loading a sample left the project it replaced behind it.** The top bar's `Entry: … ▾` picker went on
  naming the *previous* project's entry, because the sample path wrote only `RuleEditorState` and never
  touched `ProjectWorkspace.session` — `SamplesAreaContent` was not even given the workspace. That split
  the two stores of "the active entry": `selectedManifestEntry` described the sample, and the session,
  which is what the picker read, still described the project.

  The picker was the visible half. The session also stayed the **save target**, and `applySample` never
  cleared the dirty baselines the way `ProjectLoader` does — so the sample read as unsaved work against
  the old project's baselines, and **Save Project wrote the sample's schema and actions into that
  project's directory and rewrote its manifest.** The rule buffer escaped only incidentally, because the
  saver skips rule writes while `showAllRules` is set, which a sample happens to leave set.

  A sample now loads through `ProjectWorkspace.loadSample`, which clears the session, the dirty baselines
  and the scratch links before applying it — a sample has no location on disk, so it has no session, and
  `ProjectSession.root` is a real path that cannot honestly be invented. Saving one therefore asks where
  to put it instead of silently choosing. A provenance flag backs that up: a session arriving from
  anywhere else is not accepted as the save target for buffers that never came out of it.

- **The entry picker now reads the manifest, not just the session**, so it names the entry of a loaded
  sample rather than showing nothing. It is a read-only indicator in that state, without the `▾`: both
  operations behind the menu — switching entries and adding one — return early without a session, so a
  menu there would offer two controls that do nothing. Every bundled sample declares a single entry, so
  there is nothing to switch between today.

- **The outcome map ignored every branch but `then`.** The view groups rules by the value they can decide
  and labels each bucket with how many rules decide it — so a rule producing `assessment "RED"` from an
  `else` was missing from that bucket, and the count next to it was wrong in exactly the case the view
  exists to catch. All branches are now grouped, with a badge naming the non-`then` ones; a rule reaching
  one bucket from two of its own branches still counts once, because only one branch of a rule runs.
  The grouping is `internal` rather than private now, so a test asserts it directly — the test that
  covered this before rebuilt the grouping by hand and therefore agreed with the bug.

- **The editor validated one rule file of a manifest as if the others did not exist.** A `$name` whose
  `set` or `add` lived in an earlier file of the same entry was reported as
  `reads unknown variable`, so a final rule file whose whole job is to read what the files before it
  accumulated could never be made to validate — while the very same files loaded cleanly through
  `RuleEngineBuilder`, which validates an entry as one unit. `Validator.validate` now takes an optional
  `inheritedVariables` map naming what earlier rules publish, and the editor fills it from the files
  listed before the open one, unsaved edits included. A forward reference is still an error: a `set` in
  a file listed *after* the open one is not in scope there either.

## 1.8.1

### Added

- **A field `alias` now works on its own at any nesting depth.** `alias:` was only a synonym for the
  segment it was declared on, so an alias on a nested field could only be written in its path position
  (`reports.income.TRANSACTION_HISTORY_DAYS`) — the bare spelling the documentation advertised returned
  `Unknown field`. A bare alias now resolves to the path it stands for, unless that path reads through a
  `collection`, which is reported as the usual "yields one value per element" error naming the collection.
  Resolution order is declared name → top-level alias → dotted path → bare alias, so no existing schema
  changes meaning. `RULE-SPEC.md` §3.6 documents the contract with legal and illegal examples.

### Fixed

- **An alias inside a filter predicate or an aggregate projection read the wrong key, silently.**
  `sum(orders.orderTotal)` and `orders[ACCOUNT_TYPE == "CHECKING"]` validated clean, compiled a segment
  named after the alias and then found no such key in the input — producing a missing value or a false
  negative with no diagnostic at all. Both now resolve every segment against the members it is looked up
  in, matching what the validator already accepted.
- **Duplicate aliases were only detected among top-level fields.** The documented load-time uniqueness
  guarantee did not apply to any alias declared inside an `object` or `collection`. Uniqueness is now
  checked across the whole tree as an ERROR, and an alias that collides with a declared field name or
  dotted path is a WARNING — the declared name wins, so such an alias can never be used.
- **`alias: ""` is rejected when the schema loads** instead of quietly declaring a second name nothing
  can write.
- **The visual Builder ignored aliases entirely.** `alias` was not carried across the engine → Builder
  boundary, so an alias-authored condition row matched no field, fell back to `text` and offered the
  wrong operators. The field dropdown now offers the alias next to the canonical path, path breadcrumbs
  accept an alias segment, and the code editor's completions and highlighting cover nested paths and
  nested aliases.

## 1.8.0

### Added

- **Rules can be loaded from the classpath, so they may ship inside a jar.** A manifest is named by a
  location string, and a `classpath:` prefix is what selects the classpath — the same entry points
  (`RuleEngineBuilder.fromManifest` / `fromManifestEntry`, `RuleCatalogBuilder.fromManifest`) read
  both places:

  ```kotlin
  // src/main/resources/rules/{manifest.yaml,schema.yaml,actions.yaml,rules/*.rule}
  val packaged = RuleEngineBuilder.fromManifestEntry(
      manifestLocation = "classpath:rules/manifest.yaml",
      entryId = "transactions"
  )
  val onDisk = RuleEngineBuilder.fromManifestEntry(
      manifestLocation = "/etc/app/rules/manifest.yaml",
      entryId = "transactions"
  )
  ```

  Previously the only entry points were typed on `java.nio.file.Path` and therefore could never read
  rules packaged inside an application. A resource under `BOOT-INF/classes` of a Spring Boot executable
  jar resolves to a `jar:nested:/app.jar/!BOOT-INF/classes/!/…` URL (Boot 3.2+) or a
  `jar:file:/app.jar!/BOOT-INF/classes!/…` URL, and the JDK ships no `FileSystemProvider` for either
  nested form — so no `Path` exists at all. Rules under `BOOT-INF/lib/*.jar` are a jar inside a jar and
  have the same problem.

  The classpath route reads through `ClassLoader.getResourceAsStream` and nothing else, which is why an
  exploded build directory, a plain library jar, a Boot executable jar and a nested jar all behave
  identically. Nothing is scanned — a manifest already enumerates every file it uses — so no reflection
  or classpath-scanning dependency was added. The default loader is the thread context class loader, so
  the application's own resources are still found under `spring-boot-devtools`.

  The prefix lives in one place, `ManifestSource` (`ruleengine.manifest.source`), which turns a location
  into the manifest plus the resolver that serves its files. The `Path` overloads of `fromManifest` and
  `fromManifestEntry` are unchanged, for callers that already hold one.

  The documented Spring Boot example previously used `Path.of("config/rules/manifest.yaml")`, which
  resolves against the process working directory: it worked under `bootRun` and broke wherever the jar
  was started from another directory. `docs/integration-guide.md` now shows a `classpath:` location and
  keeps a filesystem one only for rules deliberately kept outside the jar.

- **`ManifestFileResolver` — a public seam for rules that live somewhere else entirely.** Implement it
  to serve a manifest's files from a database, an object store or a config server without reassembling
  the load pipeline by hand; both builders accept any implementation. `ManifestFile` describes what a
  resolver returns (`OnDisk`, `InMemory`, `Unavailable`), and the two built-in implementations are
  `FileSystemManifestFileResolver` and `ClasspathManifestFileResolver`.

  A resolver must reject a path that leaves the manifest's own location. Both built-in ones do, including
  the classpath resolver — `getResourceAsStream` happens to return `null` for `rules/../x` inside a jar,
  but on an exploded classpath the same name resolves, which would otherwise have read outside the
  manifest's directory.

  `FileInputSupport.readBoundedText` gained an `InputStream` overload so classpath content keeps the
  25 MB size guard. It decodes UTF-8 strictly, matching the `Path` variant.

## 1.7.0

### Added

- **Filter predicates take full expressions on both sides.** A `[...]` predicate used to be a flat
  `member op literal` row. Both sides are now value expressions, so a filter may hold whatever a
  comparison may:

  ```
  count(orders[count(items) > 2]) > 0            # an aggregate over the element's own collection
  count(orders[total * 2 > 100]) > 0             # arithmetic
  count(orders[items[price > 0].sku == "x"]) > 0 # a path that filters again
  count(orders[total > sum(items.price)]) > 0    # a computed right-hand side
  ```

  All four already evaluated correctly; what changes is that the visual Builder can now represent
  them, so such a rule is editable instead of read-only. `BuilderFilter` carries two
  `BuilderOperand`s in place of `field`/`value`/`listItems`/`valueIsPath`, and the new
  `BuilderOperand.ListLiteral` is what lets `[status in ["paid", "sent"]]` survive as a list rather
  than collapsing to one literal.

- **`and`, `or` and `not` inside a filter predicate.** These parsed and validated but then failed to
  compile, so a rule that had passed every check broke at load time.

  ```
  count(parcels[origin.hub == "HAM" and origin.scans > 2]) > 0
  count(parcels[origin.hub == "HAM" or origin.scans > 2]) > 0
  ```

  Chaining filters — `[a][b]` — still works and still means `and`. It was the documented workaround,
  and it never had an `or` equivalent.

- **`contains` inside a filter predicate.** It has a comparison operator to compile to, so rejecting
  it was arbitrary. `count(parcels[origin.hub contains "AM"]) > 0` now works.

- **Regex extractions are editable in the Builder.** `extract iban regex("DE(\\d+)", 1) tag $1` used
  to lock the whole rule out of Builder mode, because `BuilderAction` had nowhere to keep a pattern
  and regenerating the DSL without it would have deleted it from the file. Actions now carry a
  `BuilderExtraction`, and the action row grows an `extract … regex(…)` line with a source-field
  picker, a pattern box and a capture-group box.

- **Membership filters — `in` against a named source.** A collection filter can test an element's
  member against a `string_set`, a projection across another collection, or a list variable.

  ```
  sum(invoices[customerId in priorityCustomerIds].amount) > 10000
  ```

  Both sides are matched under the declared normalizers, and an empty or missing source selects
  nothing. A literal list — `country in ["de", "at"]` — is unchanged: it stays a plain field
  comparison and keeps enforcing the field's declared `operators:` list.

  Filters can now also name **document-level fields**. `customerId` belongs to the invoice and
  `priorityCustomerIds` to the document, and both have to resolve inside one predicate, so a filter
  reads through to the context the collection was read from. The element still wins.

- **Slicing — `take(path, n)` and `takeLast(path, n)`.** A bounded prefix or suffix of a collection
  in source order, composing with projection, filtering and aggregation.

  ```
  sum(take(orders, 3).total) > 5000
  count(takeLast(loginEvents, 10)[successful == false]) >= 3
  ```

  Order matters and is preserved: the second example counts failures among the last ten events, not
  the last ten failures.

- **Collection predicates — `every` and `any`.** True when every / at least one element satisfies a
  condition, short-circuiting as soon as the answer is decided. Over an empty or missing collection
  `every` is true and `any` is false.

  ```
  every(lineItems[quantity >= 1]) and not any(alerts[severity == "high"])
  ```

- **Keyed joins — `sumByKey`.** Aligns two or more collections on a shared member and returns one
  total per key: an outer join, missing values counted as zero, duplicates within a source summed,
  keys in first-seen order.

  ```
  min(sumByKey("month", salesByMonth.amount, refundsByMonth.amount)) >= 0
  ```

- **Date arithmetic — `daysBetween(from, to)`.** Signed whole calendar days, reading `date` and
  `date_time` fields and ISO-8601 literals. A missing or unreadable operand yields a missing result
  rather than an exception.

- **Absolute value — `abs(value)`.** Over a field, an aggregate, an arithmetic expression or a
  variable, preserving integer and decimal precision.

- **Per-member evaluation — `scope` in a manifest entry.** An entry may declare
  `scope: <collection>` to run its rules once per member instead of once per document. Rules are
  written from the member's point of view and fall back to the document for anything the member does
  not carry.

  `EvaluationResult` gains `members: List<MemberEvaluation>` and `RuleMatch` gains
  `scopeMember: String?`, both defaulted — an unscoped evaluation is unchanged, and so is its CLI
  output. Rejected at load time when the scope names no field or names a non-collection.

- **Field-to-field comparisons.** `amount > limit` and `orders[quantity >= threshold]` now parse. A
  legacy condition's right-hand side is a literal, so a path there previously failed with
  "Expected literal" pointing at the second field name.

- **The visual Builder edits every new form.** A `Function` operand kind covers `abs`,
  `daysBetween`, `every`, `any` and `sumByKey`, with one row per argument and each argument an
  operand in its own right — so `abs(sum(a) - sum(b))` is editable at every level. A path segment's
  drawer gained a *first / last n* control for `take` / `takeLast`, and its `where` rows accept `in`
  against a written-out list or the name of another field. Path decorations are held in order,
  because `take(orders, 3)[paid == true]` and `take(orders[paid == true], 3)` select different
  orders.

- **New sample: `subscription-billing`.** One rule set evaluated once per account, with a rule for
  each of the features above. It ships in the gallery and is executed by
  `SubscriptionBillingIntegrationTest` rather than only displayed.

### Fixed

- **Two spellings of one comparison disagreed, because only one normalized its literal.** On a field
  declaring `lowercase`, with the stored value `"paid"`:

  | Predicate | Matched before | Matches now |
  |---|---|---|
  | `orders[status equals "PAID"]` | yes | yes |
  | `orders[status == "PAID"]` | **no** | yes |

  `Compiler.compileFilterCondition` ran the literal through the field's declared normalizers;
  `ValueExpressionCompiler.compileLiteral` emitted it raw. So the symbolic spelling compared a
  normalized field value against an unnormalized literal and quietly failed to match — the same
  divergence at the top level, since it is the same literal compiler.

  A comparison now matches a text literal under the normalizers declared by the field on the other
  side, which is what the named-operator path has always done. A written-out list normalizes each item.
  Only text is affected: numbers, booleans, dates and variable reads are unchanged, and a comparison
  with no field operand has no normalizers to apply.

  **This changes which rules match.** A rule written `== "ACME"` against a `lowercase` field matched
  nothing before and matches now. If any rule depended on that non-match, it will start firing.
  `RULE-SPEC.md` and `docs/field-schema.md` documented the old behaviour as a reason to prefer the
  named operator; that advice now rests only on the declared `operators:` list, which `==` still skips.

- **A filter predicate naming a nested member silently matched nothing.** `parcels[origin.scans > 2]`
  compiled the dotted name into a *single* path segment, so the engine looked for a member literally
  called `origin.scans`, found none, and answered false for every element — after parsing, validating
  and compiling without complaint. The name is now walked one segment at a time, exactly as the same
  path is on a modern comparison. A schema that declares `origin.scans` as one flat member keeps
  resolving that way.

  This only affected the predicate spellings the parser routes through its legacy path, i.e. every
  operator except `==` and `!=`.

- **Filter predicates were barely validated.** `ValueExpressionValidator` inspected only the outermost
  node of a predicate and returned for anything else, so an unknown member went unreported for every
  operator but `==`/`!=`, and an `and`/`or`/`not` predicate was skipped entirely — including its
  modern half, which is checked everywhere else. The predicate is now walked like any other expression
  tree.

  **This can newly fail rules that previously loaded.** A misspelled member inside a filter is now an
  error rather than a predicate that quietly matched nothing. `ignoreCase` and operators with no
  comparison form (`between`, `startsWith`, `endsWith`, `regex`, `containsAny`, `containsAll`) are
  reported as diagnostics instead of only throwing at compile time.

- **Documentation claimed working filter spellings were rejected.** `RULE-SPEC.md`,
  `docs/expressions.md` and `docs/rules.md` all listed `equals` and `contains` as invalid inside
  `[...]`, and told authors to write `==` instead. `equals` has always worked there. The filter
  operator tables now match what the engine accepts.

- **An aggregate inside a filter was computed once for the whole collection.** The evaluation cache
  is keyed by the compiled node alone and was shared with the per-element contexts, so
  `orders[count(items) > 2]` answered every order with the first order's item count. Each element
  context now owns its cache.

- **A reused context served stale values.** `RuleEngine.evaluate` reset the variables but not the
  cache, so evaluating the same context twice — which the documented lifecycle allows — could return
  the first run's memoized aggregates.

- **Normalizers were not applied to nested or collection members.** Only a top-level field read its
  declared `normalizers:`; a member reached through a path compared raw text, so
  `invoices[customerId == "acme"]` did not match `"  ACME  "` even with `trim` and `lowercase`
  declared. Declared normalizers now travel with the compiled path and are applied on both sides of
  a filter comparison. **This changes evaluation** for rules whose nested or collection members
  declare normalizers — those rules now match what the same field would match at the top level.

- **Dates were unreachable from value expressions.** A `date` or `date_time` reaching a value
  expression became a missing value, so no comparison against one could hold. Dates now flow through
  as values, are compared at calendar-day precision, and serialize as ISO-8601 strings, which keeps
  result output unchanged.

## 1.6.0

### Added

- **List variables — the `add` clause and `contains`.** A `set` publishes one value; `add` collects
  several across rules, and `contains` reads the list back.

  ```
  rule "billing-from-refund" {
    description "A refund request is a billing matter."
    when
      not $topics contains "billing"
      and purpose contains "refund"
    then
      label "billing"
      add "billing" to topics
  }
  ```

  Written for labelling: many rules producing the same outcome from different evidence, where the
  expensive part of each rule is the text matching. A rule guards itself on the list, so once the
  outcome is recorded the rest stop before doing that work again — and the outcome is produced once
  instead of once per rule that could have reached it.
    - **The guard is cheap by construction.** `and` stops at its first false condition, and the engine
      evaluates the cheapest condition of an `and` first, so the list lookup runs before the text
      search whichever order they are written in. `or` is unaffected — a false first operand still
      lets the second decide.
    - **Set semantics.** Adding a value the list already holds changes nothing. Insertion order is
      kept, and the value arrives as a `List<Any?>` in `EvaluationResult.variables`.
    - **A rule may read the list it writes.** Unlike `set`, an `add` publishes its name in time for
      its own rule's condition — which is what lets the first rule of a guarded set guard itself. An
      unassigned list reads as missing, `contains` on missing is false, and `not` of that is true, so
      the first rule correctly fires. `set total = $total + amount` has no such starting point, so
      reading a `set` variable before it is assigned remains an error.
    - `contains` reads a list as membership and a text value as a substring. It is the one named
      operator a variable accepts; `field contains "literal"` is unchanged and still takes the
      named-operator path, with the field's declared `operators:` list enforced and its normalizers
      applied.
    - Several rules adding to one name is expected and produces no warning, unlike two rules `set`ting
      one name. A name written by both a `set` and an `add` is an error: a variable is either a plain
      value or a list.
    - Supported in the visual Builder — an assignment row switches between `set` and `add`, and a list
      variable offers `contains` — and in the editor's autocomplete and syntax highlighting.
    - New **Support Triage** sample demonstrating the pattern end to end.

- **An optional `else` branch on a rule.** A rule's `then` block says what to produce when its condition
  holds; an `else` block after it says what to produce when the condition is false.

  ```
  rule "order-tier" {
    description "An order of at least 1000 gets priority handling, anything smaller the standard path."
    when
      amount >= 1000
    then
      label "priority"
      set tierLevel = 2
    else
      label "standard"
      set tierLevel = 1
  }
  ```

  Use it where a business statement has two outcomes over one threshold. Expressing that without `else`
  takes two rules with the boundary written twice, and the two drift apart the first time someone changes
  only one of them.
    - The `else` block takes **exactly** what a `then` block takes — actions, `extract` clauses and `set`
      clauses — because it is parsed by the same code. A `set` in `else` publishes to the following rules
      just like one in `then`.
    - Optional, at most once per rule, and never empty: `else` with nothing in it is a parse error rather
      than a silent no-op, since it would be indistinguishable from having no `else` at all.
    - Exactly one branch produces output per record. Never both, never neither.
    - Validated at load time on both branches: an unknown action, a wrong argument type, a bad extraction
      pattern or a `$name` with no earlier `set` is reported in an `else` block exactly as in a `then`
      block. Two rules assigning the same variable is still a warning; **one rule** assigning it in both
      of its own branches is not, since only one of them ever runs.
    - `else` is now a keyword, so an action may not be named `else`. An action schema that declares one is
      reported as an error naming the declaration, not every rule that uses it.

- **The else branch in the editor.** `else` is highlighted as structure, autocompleted after a `then`
  block, and offers the same action and `set` completions inside it. In the visual Builder, **+ Else
  branch** under the THEN card adds the block and its first action; from there the ELSE card behaves like
  THEN, with its own **+ Action** and **+ Variable**. Removing the last else row drops the branch — an
  empty `else` is not a legal spelling of "absent", so the Builder does not pretend it is.

- **`stop` — a branch can end the run.** Written as the last statement of a `then` or `else` block, it
  means: collect this rule's output, then evaluate no rule declared after it.

  ```
  rule "blocked-country" {
    description "A payment to a sanctioned country is rejected outright; nothing else applies."
    when
      country in ["xx", "yy"]
    then
      label "rejected"
      stop
  }
  ```

  This is the first construct in the DSL by which one rule suppresses another. Use it for a guard whose
  verdict makes every rule below it inapplicable — a sanctioned counterparty, a missing mandatory field.
    - `stop` belongs to a **branch**, not a rule, so a rule can halt on one verdict and carry on with the
      other. An `else` block holding nothing but `stop` is valid: "halt when this condition does not hold".
    - It must be the block's **last** statement. Anything after it is a parse error — those lines would in
      fact still run, since a branch's output resolves before the halt, and a block with `stop` in the
      middle would read as if half of it were dead.
    - Reaches across rule files: an entry's files are one ordered list at runtime.
    - Compatible with variables. A variable published before the `stop` is in the result; the rules that
      would have read it are simply never reached.
    - `stop` is now a keyword, so an action may not be named `stop` — an action schema declaring one is
      reported as an error naming the declaration.
    - `EvaluationResult.stoppedBy` names the rule that halted the run, or is `null` when every rule ran.
      Without it a consumer cannot tell *"no further rule matched"* from *"no further rule ran"*.
      `EvaluateCli` emits it as `stoppedBy` when a rule halted.

- **`stop` in the Builder is a badge, not a typed word.** Each branch card has a **+ Stop** button; once
  added, `stop` shows as a removable badge pinned to the end of that branch. It is held as a flag rather
  than a row, so adding more actions or variables afterwards cannot push output below it — the generated
  DSL always writes `stop` last, which is what the parser requires. **+ Stop** disappears while the branch
  already has one.

- The Test panel reports the rules after a `stop` as **not evaluated**, with their own filter and count,
  rather than as *no match* — the run never tested them, so nothing is known about whether they would
  have fired.

- **A KYC onboarding sample (Germany).** Customer due diligence on a business customer, modelled on the
  obligations of the Geldwäschegesetz: identify the company and its representative, identify beneficial
  owners above the 25 % threshold, check the Transparenzregister, screen for sanctions and politically
  exposed persons, classify the risk. It is built to show the difference between the two constructs —
  `stop` appears exactly twice, where nothing the customer can upload would help (the order was never
  submitted, or there is a sanctions hit), while every requirement check uses an `else` branch and
  deliberately does *not* stop, so one run reports every outstanding document at once. That is what lets a
  frontend render "11 of 15 done" with the open items named, instead of repeating "further documents
  required" after each upload. `KycSampleBehaviourTest` pins that property.

- **Branch examples in the existing samples**, placed where the rules were already asking for one. Four
  turned out to fix real contradictions rather than illustrate a feature:
    - `access-control` — a blocklisted **admin** previously collected both `deny "ip-blocklist"` and
      `allow "full-access"`. The block list now ends the run, and `ip-filter.rule` moved ahead of the role
      rules. Its rate-limit rule also gained an `else` for the public default.
    - `product-recommendation` — an out-of-stock luxury item was both excluded *and* recommended to the
      premium shelf; the stock check now runs first and stops.
    - `loan-decisioning` — an applicant in arrears with good ratios got `decision "approve"` *and*
      `decision "decline"`, then was priced. The arrears knock-out now runs first and stops, as its own
      description always claimed it did.
    - `log-filter` — `suppress` did not suppress: a slow DEBUG entry was dropped *and* paged the SRE team
      at p1. The suppression rule moved to the severity file, first, and stops.
    - `financial-transactions` — a `payment-cadence` rule shows the plainest `else`: one boolean, two labels.

### Changed

- **`add` is now a reserved action name.** It is a `then`-block keyword, so an action schema declaring
  an action called `add` is rejected at load time with a rename suggestion (`append`), the same way
  `else` and `stop` already were. Unlike those two, an existing rule set *can* have been using this
  name — rename the action and the rules that write it.

- `EvaluationResult.matches` now means **every rule that produced output**, and `RuleMatch` carries a
  `branch: RuleBranch` (`THEN` / `ELSE`) saying why. A rule without an `else` block can only ever report
  `THEN`, which is the default, so nothing changes for a rule set that uses no branches. Code that reads
  `matches` as "the rules whose condition held" should filter:

  ```kotlin
  val conditionHeld = result.matches.filter { match -> match.branch == RuleBranch.THEN }
  ```

- `DecisionTree.matchedRules` keeps its existing meaning and lists **only** the rules whose condition
  held. A rule whose `else` branch fired is not in it — the trace answers "did the condition hold", which
  the `result` flag on that rule's own node already reports.
- **The documentation no longer claims rules are independent.** They are checked independently and all
  matches are returned, but evaluation order is a *guarantee* the engine makes and two constructs depend
  on it: `set` publishes only to the rules after it, and `stop` ends the run at its own position. The
  claim is corrected in `RULE-SPEC.md` §1 and §5.1, `docs/rules.md`, `docs/manifest.md` and
  `docs/performance.md` — and in the exported rule overviews, which stated it to the business reader.
- `EvaluateCli` emits `"branch": "then"|"else"` per match. Without it the JSON would read as if every
  entry were a rule whose condition held.
- Exported rule overviews (Markdown and Word) gain an *Otherwise* section per branching rule, list its
  else outcomes in the at-a-glance row as an alternative rather than a peer, and include them in the
  outcome summary. The explanatory note about branching rules is written only for a rule set that has one.
- The test panel reports an else result as its own **else** status, with its own filter and count. It
  previously had no way to express this: the roster derived "matched" from mere presence in
  `EvaluationResult.matches`, so an else-fired rule would have been reported as having matched.

### Fixed

- **The Builder corrupted a rule containing a quoted action argument.** `OperandText.quote` wrapped a value
  in quotes without escaping the ones inside it, so a `message "use the format \"HRB 123456\""` was
  re-emitted with the string ending mid-word and the rest of the rule unparseable. Because the Builder
  replaces the whole rule text on every edit, this corrupted the file rather than only rendering wrongly.
  Backslashes are escaped too.
- **A sample loaded after a project showed the project's rules against the sample's schema.** `applySample`
  never reset the project buffers, so `entryRuleSources` and All-files mode survived the switch and the
  workbench kept rendering the previous rule set — against the new schema, which made every field in it
  read as undeclared.
- **Samples now behave like projects in the workbench.** They carry their manifest into the editor, so the
  manifest run diagram has an entry to draw, and their rule files are registered in memory under the same
  manifest-relative paths a project uses. Everything that resolves a rule file by path — switching to a
  single file in the rule tree, the All-files view, every diagram, the rule-overview export — read from
  disk and silently produced nothing for a sample: switching files reported "Manifest base directory is
  not set", and All-files came up empty, which the diagrams rendered as "No valid rules to display".
- **`financial-transactions` shipped without two of its five rule files.** The gallery loaded it from a
  registry list that had drifted from the manifest, so the aggregate and boolean/date rules never appeared.
  `SampleRegistryTest` now pins the registry against each manifest, for the file list and the order.

### Removed

- **`shortCircuitByOutput` is gone** — removed from `RuleEngine`, from both `RuleEngineBuilder` entry
  points, and from the docs. **This is a breaking change** for any caller that passed it.

  The flag grouped rules by static output and closed each group at its first match. It was already
  incompatible with every feature added since 1.5.0 — variables (1.5.1), and now `else` and `stop` all
  failed the build when combined with it — because all three depend on declaration order, which grouping
  by output discards. Its own documentation noted that it was inert on the common rule set, where every
  rule emits a distinct value.

  There is no drop-in replacement, and `stop` is not one: `stop` halts the whole run, while the flag
  skipped rules within a single output group and kept evaluating the others. What replaces it in practice
  is ordering plus `stop` — put the cheap decisive guards first and the expensive rules behind them, and
  the expensive ones never run on records that were already settled.

  In exchange, `matches` is now **unconditionally** in declaration order, and `RuleEngine` lost the
  grouping path entirely.

## 1.5.1

### Added

- **Rule output variables.** A rule's `then` block can publish a named value with `set name = <value
  expression>`, and the rules after it read it as `$name`. Use it when several rules need the same
  computed value: express it once, refer to it by name.
    - The right-hand side is a full value expression — field, literal, aggregate, arithmetic, or another
      variable — so nothing new had to be added to the expression grammar. A `$name` is likewise usable
      wherever a value expression can stand, including inside a filter predicate and as an action
      argument (`score $turnover`).
    - Scope is one manifest entry and one evaluation. A variable reaches only the rules declared after
      the one that sets it (manifest file order, then in-file order), and only if that rule matched.
      Reading a variable nothing set yields a missing value, so the condition is `false` — evaluation
      never fails on it. Variables never touch the input data and never carry to the next record.
    - Validated at load time: a `$name` with no earlier `set` is an error with a "did you mean"
      suggestion, as is a variable named like a schema field; two rules assigning the same name is a
      warning.
    - **`shortCircuitByOutput` cannot be combined with variables** — it evaluates rules by output group
      rather than in declaration order. `RuleEngineBuilder` now fails the build with an explicit message
      instead of producing an order-dependent result.
    - `EvaluationResult.variables` carries the final value of each variable, and `RuleMatch.assignments`
      says which rule published what.
    - Exported rule overviews (Markdown and Word) list what each rule publishes, and state the ordering
      caveat — but only for a rule set that actually uses variables.
- **Variables in the visual editor.** The THEN block has a `+ Variable` row whose right-hand side is
  the same operand chip a condition row uses; in-scope variables appear as `$name` in every operand
  picker and in code-mode autocompletion, alongside the `set` keyword. The rule inspector lists what a
  rule publishes, and the test panel shows the value each variable took for the input you ran.
- The `warehouse-shipments` sample now computes the shipment weight once in `shipment-totals.rule` and
  reads it back as `$totalWeightKg` / `$fragileWeightKg`.

- **Three diagrams beside the existing rule tree, picked in the Diagram toolbar.** The per-rule
  condition tree is unchanged and stays the default.
  - **Manifest run** — the selected manifest entry as the single connected unit the engine actually
    runs: every rule of every listed `.rule` file on one spine, numbered in evaluation order
    (manifest file order, then in-file source order), ending in the `EvaluationResult` that collects
    them. File names are shown as quiet provenance bands labelled *grouping only — no runtime
    boundary*, because `RuleEngineBuilder` flattens an entry's files into one list and validates and
    compiles them as one set.
  - **Outcome map** — rules grouped by the output they produce. Draws the display family
    (`assessment:transit`) and the real `RuleEngine.staticOutputKeys` bucket
    (`assessment:transit:green`) as separate layers, and states each bucket's size, so it is visible
    when `shortCircuitByOutput` would have no effect on a rule set.
  - **Field flow** — schema field → rule → outcome, with selection isolating everything on a path
    through a node. Reports schema fields no rule reads, which no other view can show. Field paths
    written inside a collection filter resolve against that collection, so
    `parcels[origin.hub == "HAM"]` counts as a use of `parcels.origin.hub`.
- **Trace diagram** in Test mode, beside the existing results list. Renders each rule's recorded
  decision tree with its nesting instead of a flat condition list, coloured by result with the
  actual value beside the expected one. A false `and` is annotated with where evaluation stopped:
  `AndExpression` returns on the first false child without calling the trace collector for the rest,
  so a condition that was never evaluated is absent from the tree rather than present and undecided.
- `RuleResult.traceTree` (`ui.tester`) — the rule's decision tree as `TraceNode` / `TraceNodeType`,
  a `commonMain` mirror of the core's JVM-only `DecisionNode`. The existing flat `traceRows` is now
  derived from it in the same walk, so the two cannot disagree about what was evaluated.
- The **Usages** tabs of the schema and action editors, previously placeholders reading *"will be
  shown here in a later phase"*, now render the field flow and the outcome map respectively.

- **An optional `description` clause on a rule.** One sentence, written for a human rather than for
  the engine, placed directly after the opening `{` and before `when`:

  ```
  rule "insurance-required" {
    description "A valuable shipment needs a cover note."

    when
      shipment.declaredValue between 1000 25000
    then
      assessment "insurance:required"
  }
  ```

  It has no effect on matching and may appear at most once per rule. Omitting it produces a
  `Severity.WARNING` diagnostic, never an error, so every existing rule file keeps loading,
  compiling and evaluating unchanged. A `#` comment is not a substitute: comments are stripped by
  the lexer and never reach the engine, so they cannot appear in an export. Documented in
  `RULE-SPEC.md` §5.2 and `docs/rules.md`, and carried by every sample rule set.

- **Rule overview export, as Markdown for a wiki or as a Word document for a customer.** *Export
  Overview* in the Rule Editor toolbar writes the whole selected manifest entry — not just the open
  file — as a document for someone who has never seen the DSL: an index of every rule linked to its
  section, a table of the outcomes the rule set can produce, then one section per rule file. Each
  rule leads with its `description`, restates its condition as sentences, and shows the exact
  rule-language condition underneath for whoever has to verify it.

  The `.docx` is written directly as OOXML and zipped with `java.util.zip`, so this adds **no new
  dependency** to either module; Word, LibreOffice and Google Docs do all layout and pagination, and
  a PDF is one File → Export away. Both renderers are pure functions of their input — no timestamp
  in the Markdown, fixed ZIP entry times in the `.docx` — so regenerating an unchanged rule set
  produces byte-identical output and a wiki page shows no edit.

  The export reads the entry's rule files from disk, so unsaved edits in the open file are not
  included; the status line says so rather than letting an author hand over a version they believe
  contains their change.

- **`ruleengine.export`** — the model and renderers behind that export, usable without the UI:
  `RuleCatalogBuilder.fromManifest(path, entryId)` builds a `RuleCatalog` (in `ruleengine.export.dto`)
  from a manifest, `MarkdownCatalogRenderer` and `DocxCatalogWriter` render it. `PlainLanguageRenderer`
  restates a condition as a `PlainCondition` tree — `PlainAll` / `PlainAny` / `PlainNot` / `PlainLeaf`
  — rather than as finished text, so each output format can render the boolean structure its own way.

  The wording is deliberately literal and never infers intent: `> total * 0.25` becomes *"more than
  … multiplied by 0.25"*, not *"more than a quarter of …"*. Saying what a rule is **for** is the
  author's job, in the `description` clause. Field paths are labelled from the schema, preferring a
  declared `alias` and otherwise deriving one (`shipment.customer.tier` → *Customer › Tier*), and
  date comparisons read as points in time rather than quantities (`gte` → *"is on or after"*, and
  *"at"* instead of *"on"* for a `date_time`, whose comparison keeps the time).

- **`ValueExpressionRenderer`** (`ruleengine.dsl.ast`) — renders a parsed expression back to DSL-like
  text, used to label traced conditions, to display them in the UI diagram views and to print the
  rule-language line in an export. What it writes parses: a `BetweenLiteral` renders as
  `between 1000 25000` rather than as a `1000..25000` range the DSL does not accept.

- `DecisionNode.actual` — the value a condition actually found, alongside the `expected` it was
  compared against. Omitted from the JSON on nodes that do not report one, so existing trace output
  is unchanged for them.

- **A new `ruleengine-model` module** holding the shared vocabulary — the field and action model and
  `OperatorNames` — with **zero dependencies**, so a consumer that only needs to describe a schema
  does not pull in the engine. `ruleengine-core` exposes it as an `api` dependency, so it arrives
  transitively and an existing build needs no new coordinate. See the package move under *Changed*.

- **`OperatorNames`** (`ruleengine.core.domain`) — every operator name the engine understands, in one
  place: the canonical names, the symbolic and legacy spellings, and the alias table
  `OperatorUtils.normalizeOperator` reads. The names are shared vocabulary between the parser, the
  validator, the compiler, the trace, the export and the visual editor, and spelled as literals at
  each of those sites they drift.

- **A project is opened and saved as one thing.** The workbench treated the manifest, the schema, the
  actions and each rule file as unrelated buffers behind six independent load/save buttons: a loaded
  schema had no on-disk identity and could not be written back, a save wrote only `manifest.yaml`,
  and a second manifest could not be opened at all — the first one's rules stayed on screen while the
  base directory silently pointed at the new file. *Open Project…* now reads a manifest and
  everything it references; *Save Project* writes the rule files, the schema, the actions and the
  manifest together, with the manifest written **last** so a save that fails part-way never leaves an
  index naming files that were not written; *Save Project As…* copies the project to a new folder and
  rewrites its links for the new depth. Before anything is overwritten the workbench asks: about
  unsaved work, about writing to a file shared with other projects, and about a file that changed on
  disk since it was opened — dirtiness being a comparison against what was last read or written, so
  it can tell *edited* from *edited back to what it was*.

- **A light theme, and the workbench remembers which one you chose.** The colours were fixed
  constants, so the app was dark and that was that. `ui.theme` now defines an `AppPalette` with a
  `DarkPalette` and a `LightPalette` behind it, `ThemeController` switches between them, and every
  colour in `ui.Theme` reads from the active palette rather than from a literal — so a component
  cannot stay dark because someone spelled a hex value inline. The ☀/☾ button in the top bar
  toggles it, and `ThemePersistence` writes the choice to the OS user preferences, so it survives a
  restart instead of resetting to dark on every launch.

- **The side panels collapse, and say what they are while collapsed.** The right inspector/simulate
  panel and the Builder's rule tree each fold down to a narrow strip with their title rotated onto
  it, so the editor takes the width back on a small window without the user losing track of what was
  there or how to bring it back. The diagnostics list starts collapsed — it should not compete with
  the center panel for height on first launch — while its severity badges stay in the header, so a
  collapsed panel never hides that there are errors. The split between the schema panel and the
  editor is draggable.

- **A rule tree down the left of Builder mode** — every rule of the selected manifest entry, grouped
  under the file it is written in, each marked with its validation status. Picking a rule in another
  file opens that file and selects the rule, so navigating a multi-file entry no longer means going
  through the file dropdown first and then hunting for the rule.

- **The workbench manages every entry of a manifest, not just the first one.** A manifest may declare
  several independent entries — each with its own schema, actions and rule files — and the engine has
  always run them independently, but the editor collapsed a project to `entries.first()`, hid the
  rest, and refused a plain Save rather than silently dropping them. All entries are now held, one is
  active, and the whole workbench follows it.

  - **Pick one.** An entry dropdown sits in the top bar rather than in the Manifest area, because the
    choice governs every other area: the schema, the actions and the rule files on screen all belong
    to the entry named there. Switching replaces every buffer, so it goes through the same
    unsaved-work question as opening a project — and answering it now resumes the switch instead of
    leaving the user to repeat it.
  - **Add one.** *+ New entry…* in the dropdown, or *+ Add entry* in the Manifest area, appends an
    empty entry and makes it active; its name is typed into the entry's card. Nothing is written to
    disk: an entry the user may yet abandon should not litter the project with empty YAML. Whatever
    is then linked or written in the Schema, Actions and Rules areas attaches to that entry.
  - **Remove one.** *Remove…* asks the question that matters — **Delete files** / **Remove from
    manifest** / **Cancel** — and names the files on both sides of it. Only what the entry owns
    exclusively can be deleted: a schema a second entry also references, or one linked from outside
    the project with `../`, is kept regardless and the dialog says so. Either answer rewrites the
    manifest immediately, so the index never names a file that was just erased. The last entry cannot
    be removed, since `entries` is required.

  The Manifest area's Builder tab renders one card per entry, with the id, the schema and action
  paths and the rule-file list editable per entry, and marks the one being edited. Its **Checks** tab
  now reports duplicate entry ids — which `RuleEngineBuilder.selectEntries` rejects outright, and
  which are otherwise invisible enough to happen by accident — and reports the blank-path checks per
  entry rather than for the first one only.

### Changed

- **BREAKING: the domain model moved out of `ruleengine.core.domain` into `…domain.dto` subpackages.**
  Every type, member and default value is untouched — only the package changed, so updating an
  integration is an import rewrite:

  | Types | New package |
  |---|---|
  | `FieldSchema`, `FieldDefinition`, `FieldType` (with its `isStructure` / `isTemporal` extensions), `FieldTypeCategories`, `FieldId` | `ruleengine.core.domain.dto.field` |
  | `ActionSchema`, `ActionDefinition`, `ActionArgType` | `ruleengine.core.domain.dto.action` |
  | `RuleMatch`, `RuleAction`, `EvaluationResult`, `OperatorId`, `NormalizerId` | `ruleengine.core.domain.dto` |

  So `import ruleengine.core.domain.FieldSchema` becomes
  `import ruleengine.core.domain.dto.field.FieldSchema`. `ruleengine.core.domain` keeps the logic
  that operates on the model — `FieldPathResolver`, `FieldPathResolution`, `TemporalFormat` and the
  new `OperatorNames`.

  The two files that previously held all of it, `FieldModels.kt` and `ActionSchema.kt`, declared
  eleven and four types respectively, against the one-declaration-per-file rule the rest of the
  codebase follows; the `dto` subpackage matches `ruleengine.schema.dto`,
  `ruleengine.evaluator.context.dto` and `ruleengine.evaluator.trace.dto`, which were already laid
  out this way.

- Internal packages split so that no source directory holds more than eight files. `Compiler`,
  `Validator` and `ValidationResult` stay in `ruleengine.compiler` — the public entry points are
  unmoved — while its helpers moved to `ruleengine.compiler.support` (`OperatorSupport`,
  `LiteralValidation`, `Suggestions`, `FieldPathMessages`) and `ruleengine.compiler.value`
  (`ValueExpressionCompiler`, `ValueExpressionValidator`). In the evaluator, the `ExpressionValue`
  hierarchy moved to `ruleengine.evaluator.compiled.value.result` and `CompiledPathSegment` to
  `ruleengine.evaluator.compiled.value.path`. `ruleengine.dsl.ast` and
  `ruleengine.evaluator.context.dto` deliberately stay flat: nearly every type in them is a direct
  subclass of a sealed hierarchy, and Kotlin requires those to share a package with their parent.

- `ruleengine-ui` reorganised so every feature package keeps its models and enums in a `model`
  subpackage (`ui.builder.model`, `ui.tester.model`, `ui.project.model`, …), with behaviour grouped
  by role beside it (`ui.workbench.areas`, `ui.builder.view`, `ui.diagrams.render`). UI-internal only.

- `Compiler` internals, with no change in behaviour: the `compileDecimalCondition` /
  `compileIntegerCondition` pass-throughs are inlined into `compileCondition` next to the existing date
  branch, `compileFilterExpression` is private, the `when` over `FieldType` is exhaustive instead of ending
  in a catch-all `else`, and the four `@Suppress` annotations that covered the removed helper and the two
  wrappers are gone.

- **BREAKING for `ruleengine-ui` consumers: `FieldUsage` moved to `ruleengine.export`.** The walk that
  answers *"which field paths does this rule read"* was declared in `ui.diagrams.model` but is not a
  UI concern — the export needs the same answer, and `ruleengine-ui` must not own logic the core
  depends on. Only the package changed; `fieldsOf(rule)` and its behaviour, including resolving a
  filter's paths against the collection it filters, are untouched.

- **The numeric and date operator compilers no longer carry their own alias tables.**
  `IntegerOperator`, `DecimalOperator` and `DateOperator` each matched on `cond.operator.lowercase()`
  against their own list of spellings (`"equals", "==", "=", "eq"`, …), duplicating
  `OperatorUtils.normalizeOperator`, which `Compiler` had already applied. Each now receives the
  canonical name from its caller and matches one `OperatorNames` constant per operator, so a fourth
  spelling of an operator cannot be recognised in one place and missed in another. Behaviour is
  unchanged: the aliases they listed are exactly the ones the canonical table already maps.
  `RuleAstToBuilderMapper` held a fifth copy and now normalises through the engine, translating only
  what the Builder genuinely displays differently (`gt` → `>`).

- **The Rule Editor's action buttons moved onto their own row, under the mode tabs.** Sharing a row
  with the tabs made the two compete for width: the tabs are fixed, so the actions absorbed every
  shortfall, and which actions exist depends on the mode — there is no fixed amount to design
  around.

- **Where an action lives now follows what it acts on.** Linking a schema is no longer a toolbar
  button but a header at the top of the Schema and Actions areas, showing which file is bound and
  badging it *SHARED* when it lives outside the project or *NOT FOUND* when it does not resolve —
  replacing a schema is a statement about *that* file, and the user needs to see what they are
  replacing. The top bar keeps only the project actions, and Save Project carries a dot when there is
  work not yet on disk. Every question the workbench asks goes through one dialog with three answers
  rather than two, because *"unsaved changes"* and *"this file is shared"* both have a safe third
  option — *Discard*, *Copy into project* — that a yes/no dialog forces the user to guess at.

- **A new file the user never named is named after its entry, once a project has more than one.**
  Two entries both defaulting to `schemas/schema.yaml` would have the second overwrite the first, so
  a multi-entry project writes `schemas/<entry>-schema.yaml`, `schemas/<entry>-actions.yaml` and
  `rules/<entry>/<rule-id>.rule`. A single-entry project keeps the plain names it always had — there
  is nothing there to collide with. Paths already written in a manifest are never renamed.

- **The manifest is the session, and the manifest text is a view of it.** The Manifest area edited
  one copy of the manifest while `ProjectSaver` regenerated the file from another, so anything typed
  in that area was silently discarded on the next Save. The project session is now the single source
  of truth: the Manifest area writes onto it, and the YAML buffer and parsed model that feed the
  rule-file picker, the rule tree and the diagrams are produced from it. `ProjectSession` therefore
  carries `entries` and `activeEntryId` instead of one flattened entry; `entryId`, `schemaLink`,
  `actionsLink` and `ruleFiles` remain, as views onto the active entry.

- Every sample rule set — the five bundled in the workbench and the fixtures under
  `ruleengine-core/src/test/resources` — now carries a `description` on each rule, as do the complete
  worked examples in `RULE-SPEC.md` §5.7 and §8. Two `#` comments that had said the same thing as the
  new clause were removed rather than left to drift out of sync with it.

- `Parser` was split into `TokenCursor`, `LiteralParser` and `ThenBlockParser`, which share one read
  position. No grammar change beyond the `set` clause.
- `FieldUsage.fieldsOf` now also walks a rule's `set` expressions, so the field-flow diagram does not
  lose a field when a rule set moves an aggregate into a variable.
- A boolean literal operand in the visual builder is written back unquoted. Previously
  `isActive == true` round-tripped as a comparison against the text `"true"`.
- A `[` opening a path filter must now sit on the same line as the segment it filters, so an action's
  list argument on the line after a `set` clause is no longer read as a filter.

### Fixed

- **A compilation error names the rule it came from.** Every `CompilationException` read
  `Compilation failed for rule <unknown>`, whatever went wrong and however many rules were being compiled.
  The operator layer had always accepted a `ruleId` and passed it on, but `Compiler` fed it a private helper
  that ignored its argument and returned a constant `null`, so the id never left the `RuleAst` and the whole
  plumbing was inert. The rule id is now threaded from `Compiler.compileRule` through every condition,
  action, extraction, filter segment and value expression, so a failure points at the rule to fix instead of
  at the whole file.

- **An equality filter written with a named operator could not compile.**
  `count(parcels[status equals "paid"])` failed with `Operator 'equals' is not supported in filter segments`,
  as did the `eq` and `=` spellings. The filter compiler branches on the canonical name produced by
  `OperatorUtils.normalizeOperator` — which maps `==`, `=` and `eq` to `equals`, and `>` to `gt` — but its
  branches were written against the raw symbols. So `==`, `>`, `>=`, `<`, `<=` and the `greater_than` /
  `less_than_or_equal` aliases were keys the `when` could never receive; only `gt`, `gte`, `lt`, `lte` and
  `!=` ever matched, and `equals` fell through to the error. Every spelling of `equals`, `gt`, `gte`, `lt`
  and `lte` now works in a filter segment.

- **A non-string element of a list action argument became the parser's debug output.** `label ["a", 1]`
  compiled to the arguments `["a", "NumberLiteral(value=1)"]`, because list items were translated with a
  string cast that fell back to the AST node's `toString()`. List items now go through the same literal
  conversion as a top-level argument, at any nesting depth.

- **A boolean action argument was silently dropped.** `extract iban regex("(\d+)", 1) label true` compiled
  the argument to `null`: the translation handled strings, numbers and lists, and let everything else fall
  through to a `null` value. Booleans are translated now, and a literal the compiler genuinely cannot
  translate raises a `CompilationException` naming the action instead of producing a `null` argument.

- **`ignoreCase` in a filter segment was ignored rather than applied.**
  `count(parcels[status equals "paid" ignoreCase])` compiled to a case-*sensitive* comparison and quietly
  returned the wrong count, because the comparison used inside a filter has no case-insensitive mode. The
  modifier is now rejected at compile time with a message naming it, so the rule fails loudly instead of
  evaluating to something other than what it says. A rule that relied on it therefore no longer compiles;
  case-insensitive filtering has to be expressed with a normalizer on the filtered field.

- Conditions whose operand is an expression — an aggregate (`count(...)`, `sum(...)`, `min(...)`),
  arithmetic, or another field — are now recorded in the decision tree. `ComparisonCompiledExpression`
  accepted a `TraceCollector` and never called it, so those conditions were missing entirely and a
  rule built only from them produced a verdict with an empty trace. Filter predicates inside a path
  remain untraced by design: they run once per element, so tracing them would emit one node per row.

- **A filter comparing a nested field locked the Builder.** `count(parcels[origin.hub == "HAM"])` — a rule
  the parser, validator and evaluator all accept, and which the `warehouse-shipments` sample ships — was
  reported as *"Rule uses a function argument the Builder cannot represent"* in both Builder mode and the
  rule table. `RuleAstToBuilderMapper` read the filter's field with `path.singleOrNull()`, so any dotted
  path failed to map, which failed the whole `count(...)` operand and locked the rule. A filter field may
  now be a path of any depth; only a filter nested inside the filtered path stays unsupported, because a
  Builder filter row has no shape for it. The `where` drawer offers nested members by their dotted path, so
  such a filter is editable and not merely displayed.

- **A text value that looks like a number lost its quotes on the way back to DSL.** Editing
  `ip startsWith "10."` in the Builder wrote `ip startsWith 10.`, which the lexer reads back as a number:
  the value silently changed type. The quoting rule used `toDoubleOrNull`, which accepts `10.`, `1e5` and
  `Infinity` — none of them forms the DSL writes for a number. It now matches the canonical integer and
  decimal forms only, and quotes everything else.

- **The editor offered a `description` clause the parser rejected.** `SyntaxHighlighter` coloured
  `description` as a structure keyword and the autocompletion offered `description ""`, but
  `Parser.parseRule` expected `when` immediately after `{`, so accepting that completion produced
  `Expected 'when' block`. `RuleAst.description` had existed since the AST was written and was never
  populated by anything. The clause is now parsed, and the field carries what the author wrote.

- **A manifest entry with no files yet disappeared when the manifest was written.**
  `ManifestYamlBridge.toYaml` dropped any entry whose schema, actions and rules were all blank —
  which is exactly what a freshly added entry is, so it was deleted before it could be given
  anything. An entry is now kept as soon as it has an id.

- **Saving a multi-entry project no longer has to be a Save As.** Plain Save was refused with *"This
  manifest defines several entries. Use 'Save Project As…' to write a single-entry copy"*, because
  the saver rebuilt the manifest from the one entry it had loaded. It writes the buffers of the
  active entry and re-emits every entry, so the ones not on screen survive; *Save Project As…* copies
  the rule files of all of them and relocates each entry's external links.

- **A toolbar button squeezed for width rendered its label one letter per line.** A `Row` of buttons
  narrower than their combined width compresses the last one, and a wrapping caption then reads as a
  column of characters where a button should be — *Validate* was the one that showed it. Button
  captions are single-line and non-wrapping now, and the Rule Editor's action row scrolls instead, so
  a toolbar too full for its window stays usable rather than mangling its last control.

## 1.4.0

### Added

- **`RuleEngineBuilder`** (`ruleengine.builder`) — one call turns a manifest into ready-to-use
  engines: `RuleEngineBuilder.fromManifest(manifestPath)` resolves every referenced file relative to
  the manifest, loads the field and action schema, parses the rule files in manifest order, validates
  and compiles them, and returns a `LoadedRuleEngine` per manifest entry keyed by entry id (pass
  `entryId` to build a single entry). `LoadedRuleEngine` bundles engine, schema, action schema and
  validation warnings, and its `evaluate(input)` performs normalisation and evaluation, so callers no
  longer have to keep the schema in a second variable or wire `RuleContext` /
  `PreparedRuleContext` themselves. Any problem — missing or unreadable file, path escaping the
  manifest directory, unknown entry id, validation error — raises the new `RuleEngineBuildException`
  with a message naming the manifest, the entry, the concrete cause and every diagnostic, so a
  half-initialised engine can never be used. Documented as the quick start in the
  [Integration Guide](docs/integration-guide.md); the manual pipeline is retained as "Advanced Rule
  Engine Preparation".
- **`ManifestPathResolver`** (`ruleengine.manifest`) — moved from the UI module into core; rejects
  manifest paths that escape the manifest's own directory. `RuleEngineBuilder` applies it to every
  referenced schema, action and rule file.

### Changed

- `ManifestLoader.load` now reads through the shared 25 MB bounded reader used by the other loaders,
  so an oversized manifest raises `InputTooLargeException` instead of being read into memory.
- `EvaluateCli` manifest mode delegates to `RuleEngineBuilder`. Load failures (missing schema, broken
  rule file) now report the builder's detailed message and exit with code `2` instead of `3`;
  evaluation output is unchanged.

- **`warehouse-shipments` example bundle** — the documented worked example for nested data
  (`ruleengine-core/src/test/resources/warehouse-shipments`): a `shipment` object read by plain
  conditions plus `parcels` and `checkpoints` collections read by aggregates and filters, with two input
  files and `WarehouseShipmentsIntegrationTest` asserting the full outcome of each. Linked from
  [Field Schema](docs/field-schema.md#nested-data) and available in the UI sample gallery as **Warehouse
  Shipments**.

### Fixed

- **A nested path works in a plain condition.** A field declared through nested `fields:` blocks was only
  reachable from a value expression (`sum(...)`, `count(...)`, `==`, `!=`); a plain comparison such as
  `shipment.transitDays >= 3` or `shipment.customer.tier equals "gold"` failed with
  `Unknown field '<path>' in condition`, because `Validator`, `Compiler` and `PreparedRuleContext` each
  looked the whole dotted name up as a single flat schema key. Path resolution now lives in one place
  (`FieldPathResolver` in `ruleengine.core.domain`) and is shared by all three, so every operator, the
  declared `normalizers:` and a `format:` apply to a member of an `object` exactly as they do to a
  top-level field. A field id that spells out the path itself keeps precedence, so existing flat schemas
  are unaffected. A path that reads through a `collection` — which yields one value per element and
  silently never matched before — is now rejected with a message naming the collection and pointing at
  `count(...)` / `sum(...)` / a filter. Nested paths are also offered by editor autocomplete.

- **Builder mode: filtered and nested paths are editable again.** A path in an aggregate, calculation
  or field operand is now a row of breadcrumb pills, each picked from the members the schema declares
  at that depth, with the restrictions of the selected segment in a `where` drawer titled after it —
  so `count(orders[status == "paid"].items)` no longer needs the code editor. Field names are never
  typed: the free-text fallback that appeared for undeclared segments is gone, and a value the schema
  does not declare — a path whose root is only present in the raw context, which the engine allows
  with a warning — is marked instead of being offered as a valid choice or silently rewritten.
  Repointing a segment now drops the tail that was resolved against the old member, removing a
  segment keeps the tail, and every operand panel echoes the DSL it generates.

## Release 1.3.0

### Added

- **Nested data in the field schema** — two new field types, `collection` (a list of records) and
  `object` (a single nested record), each declaring its members under a recursive nested `fields:`
  block. Declared members are validated at any depth, so `sum(orders[status == "paid"].items.price)`
  is checked segment by segment instead of being assumed numeric. Schemas that do not declare members
  keep working exactly as before.
- **Boolean conditions** — `isActive equals true` now parses, validates, compiles and evaluates.
  Boolean values may arrive as a `Boolean` or as the strings `"true"` / `"false"`.
- **Date support** — `date` fields are usable with `equals`, `gt`, `gte`, `lt`, `lte` and `between`,
  comparing quoted ISO-8601 calendar dates. Input may be a `LocalDate`, `LocalDateTime`, `Instant` or
  ISO string; anything carrying a time is reduced to its date.
- **Implicit AND** — conditions on consecutive lines are joined with `and`, so the keyword is optional.
- **Zero-argument actions** — an action declared `argTypes: []` is written in a rule as the bare name.
  The action schema already supported this; the parser demanded a literal.
- **Advanced expressions in the visual Builder** — aggregates, arithmetic, filtered paths at every
  level, `not` and `ignoreCase` are editable as condition rows instead of showing "Advanced syntax
  detected". Aggregate and calculation operands are gated to numeric comparisons. The schema editor
  edits nested fields as indented child rows.
- **Documentation fidelity test** — every rule example in `RULE-SPEC.md`, `README.md` and `docs/` is
  parsed, validated and compiled by an automated test, so the specification handed to AI assistants
  cannot drift from what the engine accepts.
- **`date_time` field type** (aliases `datetime`, `timestamp`) — a date with a time of day, compared at
  time precision with the same six operators as `date`. Input may be a `LocalDateTime`, a `LocalDate`
  (starting at midnight), an `Instant` (resolved at UTC) or a string.
- **Every field type is offered by "+ Add field"** in the visual schema editor. The menu previously
  hardcoded seven templates and omitted `string_set`, `date` and `date_time`, so those types were
  reachable only by adding a blank field and changing its type afterwards. The list is now derived from
  one place and a test asserts it covers every type.
- **Operator chips are filtered to the field's type** in the schema editor, so a `date` field no longer
  offers `contains` and a `string_set` field no longer offers `between`. An operator already present in a
  loaded schema but invalid for its type is still shown, marked, so it can be removed.
- **Unknown operator names are rejected when the schema loads** — `operators: [greaterThan]` now fails
  with `Unknown operator 'greaterThan' for field 'amount'` instead of silently restricting the field to a
  name no rule can use. `starts_with` / `ends_with` / `startswith` / `matches` are accepted as aliases of
  the canonical names, so schemas written by earlier versions of the editor keep loading — and their
  conditions now work rather than being rejected.
- **Per-field date format** — a `date` / `date_time` field may declare `format: "dd.MM.yyyy"`, a
  `DateTimeFormatter` pattern that governs both the incoming data value and the literal written in every
  rule for that field. Omitting it keeps today's ISO-8601 behaviour, so existing schemas and rules are
  unaffected. A `format` on a non-date field, a malformed pattern, or one that cannot represent a
  complete value is rejected when the schema loads. The schema editor edits the pattern per field, and
  the Builder and autocomplete offer value placeholders in it.

### Fixed

- **RULE-SPEC.md documented three features the engine could not perform** — implicit AND, boolean
  conditions and date fields. All three are now implemented rather than removed from the spec.
- **Rule replacement in the editor** dropped or duplicated rules whose body contained a `}` — most
  often inside a regex pattern such as `"^DE\d{18}$"`. Rule bodies are now located by counting braces
  outside strings and comments instead of by a regex.
- **Filter segments were validated against the top-level schema**, so `sum(transactions[label == "risk"].amount)`
  reported a spurious `Unknown field 'label'`. Filter fields now resolve against the element being
  filtered.
- **Bundled samples did not load.** Five rules used `between 20 and 500`, which the DSL does not accept;
  one used a zero-argument action the parser rejected; one used `between` on a field whose schema
  omitted that operator. All samples are now covered by a test.
- The editor's `between` value placeholder inserted the numeric `0 100` for date fields as well, which
  could never compile; date fields now get a pair of quoted date samples.
- **The schema editor offered operators and normalizers the engine does not have.** `not_equals`,
  `not_contains`, `isEmpty` and `isNotEmpty` were selectable but have no implementation anywhere in the
  engine; `starts_with` / `ends_with` were spelled in a form the validator did not recognise; `regex` was
  missing although text fields support it. The normalizer chips were missing `collapse_whitespace` and
  `remove_punctuation`, and the YAML autocomplete offered `ascii_fold`, which does not exist and produced
  a schema that failed to load.
- Normalizer chips are no longer shown for types the engine never normalizes (anything but `text` and
  `string_set`).
- The YAML `type:` autocomplete was missing `collection` and `object`, and spelled `stringSet` where the
  editor writes `string_set`.
- The rule editor's schema **Example** button inserted `greaterThan` / `lessThan`, which are not engine
  operators, so the example it produced rejected every rule written against it.
- The Builder offered `in` on numeric fields and `contains` on `string_set` fields; the engine allows
  neither.
- `sample-schema.yaml` declared `starts_with` on its `country` field, so `country startsWith "DE"` could
  not be used with the schema the README quick-start points at.

### Updated
- Upgraded `jackson` to `3.2.1`
- Upgraded `kotlin` to `2.4.10`


## Release 1.2.0

### Added

- **Sample Gallery** in the UI workbench — a built-in library of ready-to-run rule sets covering four
  domains: Financial Transactions (fraud detection, VIP classification, rent-payment routing),
  Log Filter (severity routing, slow-request escalation, service alerts), Product Recommendation
  (premium badges, category boosts, discount eligibility), and Access Control (IP filtering,
  role checks, time restrictions). Open a sample to instantly populate the editor with schema,
  actions, and rules without touching the file system.
- **Rule Table view** (`TABLE` tab in the center panel) — a scrollable, structured overview of all
  loaded rules showing conditions, actions, and match status at a glance, complementing the
  existing Code, Diagram, and Test views.
- **Manifest file picker** — a dropdown (☰) in the rule-editor header lets you switch between
  individual rule files within a manifest entry. In Diagram and Test views an additional
  **All files** option loads every rule file of the selected entry in one step.

### Changed

- Upgraded `kotlinx-coroutines-core` to `1.11.0` (explicit override of the older version
  previously pulled in transitively by Compose).

## Release 1.1.0

### Added

- **Output-based short-circuit evaluation** in `RuleEngine`, enabled via the new
  `shortCircuitByOutput` constructor flag (defaults to `false`). When enabled, rules are
  grouped by every static output they produce (`actionName:value`); each group is evaluated
  only until its first matching rule, then evaluation moves to the next group. This avoids
  redundant (and potentially expensive, e.g. regex) evaluations for outputs that are already
  settled — a significant speedup for large rulesets where many rules map to few outputs.
  A rule with multiple static outputs belongs to multiple groups and is reported at most
  once; rules with dynamic outputs (e.g. regex extraction) are always evaluated.

### Changed

- **BREAKING:** Removed the unused `schema` parameter from the `RuleEngine` constructor.
  Update call sites from `RuleEngine(compiledRules = rules, schema = schema)` to
  `RuleEngine(compiledRules = rules)`.
- With `shortCircuitByOutput = true`, matches are returned in output-group order rather than
  rule-declaration order. Default behavior (`false`) preserves full in-order evaluation.

