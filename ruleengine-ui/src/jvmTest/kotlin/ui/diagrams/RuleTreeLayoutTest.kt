package ui.diagrams

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import ruleengine.dsl.parser.Parser
import ui.AppTheme
import ui.diagrams.render.SingleRuleDiagram
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** C-29's container query: a tree narrower than 495 dp stacks its routes, a wider one lays them side by side. */
@OptIn(ExperimentalTestApi::class)
class RuleTreeLayoutTest {

    @Test
    fun `a tree of 494 dp stacks its routes in one column`() {
        val (then, otherwise) = routeBadges(treeWidth = 494)

        assertEquals(expected = then.left, actual = otherwise.left)
        assertTrue(actual = otherwise.top > then.top)
    }

    @Test
    fun `a tree from 495 dp up puts its routes side by side`() {
        val (then, otherwise) = routeBadges(treeWidth = 495)

        assertEquals(expected = then.top, actual = otherwise.top)
        assertTrue(actual = otherwise.left > then.left)
    }

    private fun routeBadges(treeWidth: Int): Pair<DpRect, DpRect> {
        val rule = Parser(input = TIERED).parseRules().single()
        var bounds: Pair<DpRect, DpRect>? = null
        runDesktopComposeUiTest(width = 900, height = 900) {
            setContent {
                AppTheme {
                    Box(modifier = Modifier.width(width = treeWidth.dp)) {
                        SingleRuleDiagram(rule = rule, number = 1, chosen = false)
                    }
                }
            }
            bounds = onNodeWithText(text = "THEN").getBoundsInRoot() to onNodeWithText(text = "ELSE").getBoundsInRoot()
        }
        return checkNotNull(value = bounds)
    }
}

private const val TIERED = """
rule "tier" {
  when
    amount >= 1000
  then
    label "high"
  else
    label "low"
}
"""
