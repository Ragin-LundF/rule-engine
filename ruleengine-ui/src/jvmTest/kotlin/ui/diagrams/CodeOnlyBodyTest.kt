package ui.diagrams

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import ui.AppTheme
import ui.builder.model.BuilderRule
import ui.diagrams.render.CodeOnlyBody
import kotlin.test.Test

/** A rule the Builder cannot draw is not dropped from the diagram: its reason and its own text are shown. */
@OptIn(ExperimentalTestApi::class)
class CodeOnlyBodyTest {

    @Test
    fun `a code-only rule shows why and its own block, not the rules around it`() {
        val rule = BuilderRule.Unsupported(
            id = "odd",
            reason = "uses syntax the Builder does not know",
            reads = emptyList(),
            writes = emptyList(),
            ownResolvedReads = emptyList(),
        )
        val text = "rule \"other\" {\n  when a == 1\n  then mark \"x\"\n}\n\n" +
            "rule \"odd\" {\n  when strange(1)\n  then mark \"y\"\n}\n"

        runDesktopComposeUiTest {
            setContent { AppTheme { CodeOnlyBody(rule = rule, ruleText = text) } }

            onNodeWithText(text = "⚠ uses syntax the Builder does not know").assertExists()
            onNodeWithText(text = "rule \"odd\"", substring = true).assertExists()
            onNodeWithText(text = "rule \"other\"", substring = true).assertDoesNotExist()
        }
    }
}
