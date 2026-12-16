package ui.builder.outline

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ruleengine.dsl.parser.Parser
import ui.AppTheme
import ui.builder.BuilderRulesController
import ui.builder.RuleAstToBuilderMapper
import ui.builder.model.BuilderRule
import ui.editor.rules.RuleEditorState
import ui.theme.LocalWindowSize
import ui.workbench.openRuleIds
import kotlin.test.Test
import kotlin.test.assertEquals

/** C-11 / C-27: the heading's edit icon, the rename dialog, and what reaches the rule text. */
@OptIn(ExperimentalTestApi::class)
class RenameRuleDialogTest {

    @Test
    fun `Enter in the id field renames the header only and returns focus to the edit icon`() {
        runHeading(text = TWO_RULES) { buffer ->
            openDialog()
            typeInto(label = RULE_ID_LABEL, text = "renamed-rule")
            pressEnterIn(label = RULE_ID_LABEL)

            assertEquals(expected = TWO_RULES.replace("rule \"first\"", "rule \"renamed-rule\""), actual = buffer())
            onAllNodesWithText(text = DIALOG_TITLE).assertCountEquals(expectedSize = 0)
            onNodeWithText(text = "renamed-rule").assertExists()
            onNodeWithContentDescription(label = EDIT_RULE_LABEL).assertIsFocused()
        }
    }

    @Test
    fun `Esc cancels without touching the text and returns focus to the edit icon`() {
        runHeading(text = TWO_RULES) { buffer ->
            openDialog()
            typeInto(label = RULE_ID_LABEL, text = "never-applied")
            onNodeWithContentDescription(label = RULE_ID_LABEL).performKeyInput { pressKey(key = Key.Escape) }
            waitForIdle()

            assertEquals(expected = TWO_RULES, actual = buffer())
            onAllNodesWithText(text = DIALOG_TITLE).assertCountEquals(expectedSize = 0)
            onNodeWithContentDescription(label = EDIT_RULE_LABEL).assertIsFocused()
        }
    }

    @Test
    fun `an id that would break the rule text is refused with a reason`() {
        val refusals = mapOf(
            "" to "Enter a rule ID.",
            """has"quote""" to """A rule ID cannot contain ", \ or line breaks.""",
            """back\slash""" to """A rule ID cannot contain ", \ or line breaks.""",
            "bell\u0007char" to "A rule ID cannot contain \", \\ or line breaks.",
            "second" to "Another rule already uses this ID.",
        )
        runHeading(text = TWO_RULES) { buffer ->
            openDialog()
            refusals.forEach { (id, reason) ->
                typeInto(label = RULE_ID_LABEL, text = id)
                pressEnterIn(label = RULE_ID_LABEL)

                onNodeWithText(text = reason).assertExists()
                onNodeWithText(text = "Apply").assertIsNotEnabled()
                assertEquals(expected = TWO_RULES, actual = buffer(), message = "id <$id> must not be applied")
            }
        }
    }

    @Test
    fun `a description with quotes and backslashes is escaped and reads back as typed`() {
        val typed = """pays "twice" via C:\path\"""
        runHeading(text = TWO_RULES) { buffer ->
            openDialog()
            typeInto(label = RULE_ID_LABEL, text = "with-description")
            typeInto(label = DESCRIPTION_LABEL, text = typed)
            pressEnterIn(label = DESCRIPTION_LABEL)

            val rules = Parser(input = buffer()).parseRules()
            assertEquals(expected = listOf("with-description", "second"), actual = rules.map { rule -> rule.id })
            assertEquals(expected = typed, actual = rules.first().description)
        }
    }

    @Test
    fun `renaming a code-only rule changes only its header and offers no description field`() {
        runHeading(text = TWO_RULES, locked = true) { buffer ->
            openDialog()
            onAllNodesWithContentDescription(label = DESCRIPTION_LABEL).assertCountEquals(expectedSize = 0)
            typeInto(label = RULE_ID_LABEL, text = "still-code-only")
            onNodeWithText(text = "Apply").performClick()
            waitForIdle()

            assertEquals(
                expected = TWO_RULES.replace("rule \"first\"", "rule \"still-code-only\""),
                actual = buffer(),
            )
        }
    }

    @Test
    fun `a description-only edit keeps the id and changes only the description`() {
        runHeading(text = TWO_RULES) { buffer ->
            openDialog()
            typeInto(label = DESCRIPTION_LABEL, text = "Only the words change")
            pressEnterIn(label = DESCRIPTION_LABEL)

            val rules = Parser(input = buffer()).parseRules()
            assertEquals(expected = listOf("first", "second"), actual = rules.map { rule -> rule.id })
            assertEquals(expected = "Only the words change", actual = rules.first().description)
            onAllNodesWithText(text = DIALOG_TITLE).assertCountEquals(expectedSize = 0)
        }
    }

    /** The id list follows the open text: a freed id is free at once, and the position stays shown. */
    @Test
    fun `after a rename the old id is free and the new one is taken`() {
        runHeading(text = TWO_RULES) { buffer ->
            openDialog()
            typeInto(label = RULE_ID_LABEL, text = "third")
            pressEnterIn(label = RULE_ID_LABEL)
            onNodeWithText(text = "01 of 2").assertExists()

            openDialog()
            typeInto(label = RULE_ID_LABEL, text = "second")
            onNodeWithText(text = "Another rule already uses this ID.").assertExists()
            typeInto(label = RULE_ID_LABEL, text = "first")
            pressEnterIn(label = RULE_ID_LABEL)

            assertEquals(expected = TWO_RULES, actual = buffer())
        }
    }

    /** An id list behind the text lets a taken id through the dialog; the controller's refusal must show. */
    @Test
    fun `an id the text already has is refused visibly even when the list misses it`() {
        runHeading(text = TWO_RULES, listedIds = listOf("first")) { buffer ->
            openDialog()
            typeInto(label = RULE_ID_LABEL, text = "second")
            typeInto(label = DESCRIPTION_LABEL, text = "never written")
            pressEnterIn(label = RULE_ID_LABEL)

            assertEquals(expected = TWO_RULES, actual = buffer())
            onNodeWithText(text = DIALOG_TITLE).assertExists()
            onNodeWithText(text = "Another rule already uses the ID \"second\".").assertExists()
            onNodeWithContentDescription(label = RULE_ID_LABEL)
                .assert(matcher = SemanticsMatcher.keyIsDefined(key = SemanticsProperties.Error))
        }
    }

    @Test
    fun `line breaks and control characters are refused`() {
        listOf("two\nlines", "tab\there", "nul\u0000").forEach { id ->
            assertEquals(
                expected = "A rule ID cannot contain \", \\ or line breaks.",
                actual = ruleIdProblem(id = id, currentId = "first", takenIds = emptyList()),
                message = "id <$id>",
            )
        }
    }

    private fun ComposeUiTest.openDialog() {
        onNodeWithContentDescription(label = EDIT_RULE_LABEL).performClick()
        waitForIdle()
        onNodeWithText(text = DIALOG_TITLE).assertExists()
    }

    private fun ComposeUiTest.typeInto(label: String, text: String) {
        onNodeWithContentDescription(label = label).performTextReplacement(text = text)
        waitForIdle()
    }

    private fun ComposeUiTest.pressEnterIn(label: String) {
        val field = onNodeWithContentDescription(label = label)
        field.requestFocus()
        field.performKeyInput { pressKey(key = Key.Enter) }
        waitForIdle()
    }

    /**
     * The outline for the selected rule of [text], wired like the Rules area: the buffer is a [RuleEditorState]'s
     * open text, ids come from [openRuleIds] as in `CenterEditorPanel`, edits go through a
     * [BuilderRulesController], and every buffer change is parsed again. [locked] maps every rule as one the
     * Builder cannot render; [listedIds] replaces the id list, to stand for a list that is behind the text.
     */
    private fun runHeading(
        text: String,
        locked: Boolean = false,
        listedIds: List<String>? = null,
        block: ComposeUiTest.(buffer: () -> String) -> Unit,
    ) {
        lateinit var editor: RuleEditorState
        val controller = BuilderRulesController(
            ruleText = { editor.ruleValue.value.text },
            onRuleTextChange = { new -> editor.ruleValue.value = TextFieldValue(text = new) },
        )

        runDesktopComposeUiTest(width = WINDOW_WIDTH, height = WINDOW_HEIGHT) {
            setContent {
                val scope = rememberCoroutineScope()
                editor = remember {
                    RuleEditorState(scope = scope).also { state -> state.ruleValue.value = TextFieldValue(text = text) }
                }
                val buffer = editor.ruleValue.value.text
                val asts = remember(buffer) { Parser(input = buffer).parseRules() }
                val rules = asts.map { ast ->
                    if (locked) lockedRule(id = ast.id) else RuleAstToBuilderMapper.map(rule = ast)
                }
                controller.rebuildStateMap(rules = rules)
                controller.syncSelection(rules = rules, preferredId = null)
                val state = controller.activeState()
                CompositionLocalProvider(LocalWindowSize provides DpSize(width = 1_536.dp, height = 864.dp)) {
                    AppTheme {
                        OutlineCanvas(
                            state = state,
                            catalogActions = emptyList(),
                            selectedNodeId = null,
                            selectedStatementId = null,
                            selectedSteps = null,
                            onSelectNode = { _, _ -> },
                            onSelectStatement = { _, _ -> },
                            onDslChange = { dsl -> controller.applyDsl(ruleId = state.ruleId, newDsl = dsl) },
                            onMessage = {},
                            onRenameRule = { oldId, newId, description ->
                                controller.rename(oldId = oldId, newId = newId, description = description)
                            },
                            ruleIds = listedIds ?: remember(buffer) { editor.openRuleIds() },
                        )
                    }
                }
            }
            waitForIdle()
            block { editor.ruleValue.value.text }
        }
    }

    private fun lockedRule(id: String): BuilderRule {
        return BuilderRule.Unsupported(
            id = id,
            reason = "synthetic lock",
            reads = emptyList(),
            writes = emptyList(),
            ownResolvedReads = emptyList(),
        )
    }

    private companion object {
        const val DIALOG_TITLE = "Edit rule"
        const val WINDOW_WIDTH = 1_280
        const val WINDOW_HEIGHT = 720
        val TWO_RULES = """
            rule "first" {
              when
                amount > 100
              then
                flag "big"
            }

            rule "second" {
              when
                amount < 5
              then
                flag "small"
            }
        """.trimIndent()
    }
}
