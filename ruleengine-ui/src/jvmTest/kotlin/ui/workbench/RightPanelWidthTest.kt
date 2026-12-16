package ui.workbench

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ui.settings.InMemoryPreferencesFactory
import ui.theme.dimens.ResponsiveDimens
import ui.theme.dimens.ShellDimens
import ui.workbench.model.RuleWorkbenchState
import java.util.prefs.Preferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The right panel's width, and the clamp that keeps a dragged one usable.
 *
 * The clamp is the whole reason [RightPanelController.setWidth] exists rather than the splitter writing
 * the state itself: a drag produces an unbounded stream of deltas, and a width outside the range is a
 * layout the user cannot drag their way out of — past the maximum the centre canvas is the narrow one,
 * and below the minimum the Inspector's own labels wrap until it stops being readable.
 */
class RightPanelWidthTest {

    // The savers are injected — the seam `RightPanelController` provides for exactly this — so the clamp
    // is asserted without writing the developer's, or the CI runner's, real preferences node. Written
    // there, a width from one test becomes the next run's startup layout on that machine, and the suite
    // stops meaning the same thing twice.
    private fun controllerWith(width: Float? = null): Pair<RightPanelController, () -> Float?> {
        val state = mutableStateOf<Float?>(value = width)
        val controller = RightPanelController(
            expanded = mutableStateOf(value = true),
            width = state,
            viewModel = RuleWorkbenchViewModel(initialState = RuleWorkbenchState.Empty),
            saveExpanded = {},
            saveWidth = {},
            saveTab = {},
        )
        return controller to { state.value }
    }

    @Test
    fun `a width inside the range is taken as given`() {
        val (controller, read) = controllerWith()

        controller.setWidth(value = 420f)

        assertEquals(expected = 420f, actual = read())
        assertEquals(expected = 420f, actual = controller.widthDp)
    }

    @Test
    fun `dragging past the maximum stops at the maximum`() {
        val (controller, read) = controllerWith()

        controller.setWidth(value = 5_000f)

        assertEquals(expected = RightPanelPersistence.MAX_WIDTH, actual = read())
    }

    @Test
    fun `dragging past the minimum stops at the minimum`() {
        val (controller, read) = controllerWith()

        controller.setWidth(value = 0f)

        assertEquals(expected = RightPanelPersistence.MIN_WIDTH, actual = read())
    }

    @Test
    fun `a negative width cannot invert the panel`() {
        val (controller, read) = controllerWith()

        controller.setWidth(value = -800f)

        assertEquals(expected = RightPanelPersistence.MIN_WIDTH, actual = read())
    }

    @Test
    fun `the window default sits inside the range a dragged width is clamped to`() {
        // D-8: until the user drags, the panel is `asideWidth` of the window. A default outside the drag range
        // would jump on the first drag step, which looks like the handle slipping.
        listOf(ShellDimens.MIN_WINDOW_WIDTH, 1_280.dp, 1_536.dp, 1_920.dp, 4_000.dp).forEach { width ->
            val default = ResponsiveDimens.asideWidth(window = DpSize(width = width, height = 900.dp)).value
            assertTrue(
                actual = default in RightPanelPersistence.MIN_WIDTH..RightPanelPersistence.MAX_WIDTH,
                message = "asideWidth at $width is $default, outside the drag range",
            )
        }
    }

    @Test
    fun `no stored width means the window default`() {
        InMemoryPreferencesFactory.resetUserRoot()

        assertNull(actual = RightPanelPersistence.loadWidth())
    }

    @Test
    fun `a stored width from a wider display is clamped when it is read back`() {
        // Clamped on read as well as on write: a width saved on a large monitor would otherwise leave
        // nothing for the centre panel on a laptop, with the handle off the edge and no way to drag back.
        // The preferences store is the in-memory one of the test JVM (build.gradle).
        InMemoryPreferencesFactory.resetUserRoot()
        Preferences.userRoot().node("rule-engine-ui").putFloat("rightPanelWidth", 5_000f)

        val restored = RightPanelPersistence.loadWidth()
        InMemoryPreferencesFactory.resetUserRoot()

        assertEquals(expected = RightPanelPersistence.MAX_WIDTH, actual = restored)
    }
}
