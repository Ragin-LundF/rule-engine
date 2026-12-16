package ui.workbench.workspace

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import ui.AppCloseController
import ui.AppTheme
import ui.Bg
import ui.RuleEditor
import ui.settings.InMemoryPreferencesFactory
import ui.workbench.RightPanelPersistence
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The columns of the rule workspace: their widths from the window (design-tokens §4.8), and that the centre
 * never paints over the context column at the window sizes the app is verified at.
 *
 * The no-overlap check is the review finding the redesign was approved on: the HTML prototype measured its
 * centre column from its content and, below 1920 px, painted it over the right-hand column. So the test
 * drives the real app into the widest thing the workspace shows — the complex sample rule, its nested
 * condition 2.1 selected, and the computed value's editor open under it — and checks every node in the
 * centre column against the context column's bounds.
 *
 * `boundsInRoot` is clipped by every ancestor, which is what makes this the right check: it is the area a
 * node can actually paint into. A centre column that stopped clipping would report content running past
 * its edge, and that is the overlap a reader sees.
 *
 * Below 1140 dp the context column overlays the centre by design; that case has its own test.
 */
@OptIn(ExperimentalTestApi::class)
class WorkspaceLayoutTest {

    @Test
    fun `at 1920 x 1080 the columns have the token widths and do not overlap`() {
        assertColumns(
            width = 1_920,
            height = 1_080,
            expected = ColumnWidths(rail = 84f, navigator = 318f, centre = 1_153f, aside = 365f),
        )
    }

    @Test
    fun `at 1536 x 864 the columns have the token widths and do not overlap`() {
        assertColumns(
            width = 1_536,
            height = 864,
            expected = ColumnWidths(rail = 84f, navigator = 291.84f, centre = 822.24f, aside = 337.92f),
        )
    }

    @Test
    fun `at 1280 x 720 the columns have the token widths and do not overlap`() {
        assertColumns(
            width = 1_280,
            height = 720,
            expected = ColumnWidths(rail = 72f, navigator = 243.2f, centre = 682.8f, aside = 282f),
        )
    }

    @Test
    fun `in a narrow window the context column starts closed and opens over the centre`() {
        runWorkspace(width = NARROW_WIDTH, height = 720, storedOpen = true) {
            assertTrue(
                actual = onAllNodes(matcher = hasTestTag(testTag = WorkspaceLayout.CONTEXT_TAG))
                    .fetchSemanticsNodes().isEmpty(),
                message = "a stored open panel must start closed below 1140 dp",
            )
            val closedCentre = boundsOf(tag = WorkspaceLayout.WORKSPACE_TAG)
            assertTrue(
                actual = RightPanelPersistence.loadExpanded(),
                message = "starting closed in a narrow window must not overwrite the stored open state",
            )

            openContextColumn()

            val root = onRoot().fetchSemanticsNode().boundsInRoot
            val context = boundsOf(tag = WorkspaceLayout.CONTEXT_TAG)
            val centre = boundsOf(tag = WorkspaceLayout.WORKSPACE_TAG)
            // 0.22 × 1100 = 242 → clamped to the 282 minimum; the tagged node sits after the 1 dp line.
            assertNear(expected = 282f - BORDER, actual = context.width, what = "overlay width")
            assertNear(expected = root.right, actual = context.right, what = "overlay end")
            assertNear(expected = closedCentre.width, actual = centre.width, what = "centre width under the overlay")
        }
    }

    private fun assertColumns(width: Int, height: Int, expected: ColumnWidths) {
        runWorkspace(width = width, height = height) {
            openContextColumn()

            val root = onRoot().fetchSemanticsNode().boundsInRoot
            val navigator = boundsOf(tag = WorkspaceLayout.NAVIGATOR_TAG)
            val centre = boundsOf(tag = WorkspaceLayout.WORKSPACE_TAG)
            val context = boundsOf(tag = WorkspaceLayout.CONTEXT_TAG)
            val size = "${width}x$height"

            // Each width counts its 1 dp line (`box-sizing: border-box`): the navigator's line sits after it,
            // the aside's before the tagged context panel.
            assertNear(expected = expected.rail, actual = navigator.left - root.left, what = "$size rail")
            assertNear(expected = expected.navigator, actual = centre.left - navigator.left, what = "$size navigator")
            assertNear(expected = expected.centre, actual = centre.width, what = "$size centre")
            assertNear(expected = expected.aside, actual = context.width + BORDER, what = "$size aside")
            assertNear(expected = root.right, actual = context.right, what = "$size aside end")

            assertNoOverlap(context = context, centre = centre, size = size)
        }
    }

    private fun DesktopComposeUiTest.assertNoOverlap(context: Rect, centre: Rect, size: String) {
        assertTrue(
            actual = centre.width > 0f && !centre.overlaps(other = context),
            message = "at $size the workspace $centre overlaps the context column $context",
        )
        val offenders = onAllNodes(
            matcher = hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.WORKSPACE_TAG)),
            useUnmergedTree = true,
        ).fetchSemanticsNodes()
            .filter { node -> node.boundsInRoot.isPainted() && node.boundsInRoot.overlaps(other = context) }
        assertTrue(
            actual = offenders.isEmpty(),
            message = "at $size ${offenders.size} workspace node(s) overlap the context column " +
                "$context, e.g. ${offenders.take(n = 3).map { node -> node.boundsInRoot }}",
        )
    }

    /** The complex rule open in Visual, from a clean in-memory preferences store (build.gradle). */
    private fun runWorkspace(
        width: Int,
        height: Int,
        storedOpen: Boolean = false,
        block: DesktopComposeUiTest.() -> Unit,
    ) {
        InMemoryPreferencesFactory.resetUserRoot()
        RightPanelPersistence.saveExpanded(expanded = storedOpen)
        runDesktopComposeUiTest(width = width, height = height) {
            setContent {
                AppTheme {
                    Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                        RuleEditor(
                            closeController = AppCloseController(),
                            launchWindowWidth = Dp(value = width.toFloat()),
                        )
                    }
                }
            }
            loadSample(name = COMPLEX_SAMPLE_NAME)
            openComplexCondition()
            block()
        }
        InMemoryPreferencesFactory.resetUserRoot()
    }

    /** D-7: a hidden context column has no strip; the app bar's Inspector toggle opens it. */
    private fun DesktopComposeUiTest.openContextColumn() {
        onNodeWithText(text = "Inspector").performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.boundsOf(tag: String): Rect {
        return onNodeWithTag(testTag = tag).fetchSemanticsNode().boundsInRoot
    }

    private fun assertNear(expected: Float, actual: Float, what: String) {
        assertTrue(actual = abs(expected - actual) <= TOLERANCE, message = "$what: expected $expected, was $actual")
    }

    private fun Rect.isPainted(): Boolean {
        return width > 0f && height > 0f
    }

    /** One row of the §4.8 table, in dp (the test density is 1). */
    private data class ColumnWidths(val rail: Float, val navigator: Float, val centre: Float, val aside: Float)

    private companion object {
        const val NARROW_WIDTH = 1_100
        const val BORDER = 1f

        /** Layout rounds each width to whole pixels. */
        const val TOLERANCE = 1f
    }
}
