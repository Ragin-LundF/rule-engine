package ui.components.feedback

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import ui.AppTheme
import ui.theme.dimens.SurfaceDimens
import kotlin.test.Test
import kotlin.test.assertEquals

/** The toast is marked as a polite live region, goes away on time, and never takes focus or clicks. */
@OptIn(ExperimentalTestApi::class)
class ToastHostTest {

    private val politeLiveRegion = SemanticsMatcher.expectValue(
        key = SemanticsProperties.LiveRegion,
        expectedValue = LiveRegionMode.Polite,
    )

    @Test
    fun `a message sits in a polite live region and is gone after the toast duration`() {
        val toast = ToastState()
        runToast(toast = toast) {
            toast.show(message = REASON)
            mainClock.advanceTimeByFrame()

            assertShown(text = REASON)
            mainClock.advanceTimeBy(milliseconds = SurfaceDimens.TOAST_DURATION_MILLIS - ALMOST_EXPIRED)
            assertShown(text = REASON)
            mainClock.advanceTimeBy(milliseconds = ALMOST_EXPIRED + FRAME_SLACK)
            assertGone(text = REASON)
        }
    }

    @Test
    fun `a new message replaces the current one and restarts the timer`() {
        val toast = ToastState()
        runToast(toast = toast) {
            toast.show(message = REASON)
            mainClock.advanceTimeBy(milliseconds = SurfaceDimens.TOAST_DURATION_MILLIS - ALMOST_EXPIRED)
            toast.show(message = OTHER_REASON)
            mainClock.advanceTimeByFrame()

            assertGone(text = REASON)
            // Past the first message's end: only a restarted timer keeps the toast up.
            mainClock.advanceTimeBy(milliseconds = ALMOST_EXPIRED + FRAME_SLACK)
            assertShown(text = OTHER_REASON)
            mainClock.advanceTimeBy(milliseconds = SurfaceDimens.TOAST_DURATION_MILLIS)
            assertGone(text = OTHER_REASON)
        }
    }

    @Test
    fun `the same message again restarts the timer too`() {
        val toast = ToastState()
        runToast(toast = toast) {
            toast.show(message = REASON)
            mainClock.advanceTimeBy(milliseconds = SurfaceDimens.TOAST_DURATION_MILLIS - ALMOST_EXPIRED)
            toast.show(message = REASON)
            mainClock.advanceTimeBy(milliseconds = ALMOST_EXPIRED + FRAME_SLACK)

            assertShown(text = REASON)
        }
    }

    @Test
    fun `showing a message leaves focus where the user is typing`() {
        val toast = ToastState()
        runToast(toast = toast) {
            val field = onNode(matcher = hasSetTextAction())
            field.performClick()
            field.assertIsFocused()

            toast.show(message = REASON)
            mainClock.advanceTimeByFrame()

            assertShown(text = REASON)
            field.assertIsFocused()
        }
    }

    @Test
    fun `clicks on the toast reach what lies under it`() {
        val toast = ToastState()
        var clicks = 0
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                AppTheme {
                    Box(modifier = Modifier.fillMaxSize().clickable { clicks++ }, contentAlignment = Alignment.Center) {
                        ToastHost(state = toast)
                    }
                }
            }
            toast.show(message = REASON)
            waitForIdle()

            onNode(matcher = hasText(text = REASON)).performClick()
            waitForIdle()

            assertEquals(expected = 1, actual = clicks)
        }
    }

    @Test
    fun `an old timer never clears a newer message`() {
        val toast = ToastState()
        toast.show(message = REASON)
        val first = toast.shownCount
        toast.show(message = OTHER_REASON)

        toast.dismiss(shownCount = first)

        assertEquals(expected = OTHER_REASON, actual = toast.message)
        toast.dismiss(shownCount = toast.shownCount)
        assertEquals(expected = null, actual = toast.message)
    }

    private fun runToast(toast: ToastState, block: ComposeUiTest.() -> Unit) {
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            mainClock.autoAdvance = false
            setContent {
                AppTheme {
                    Column {
                        BasicTextField(state = rememberTextFieldState(), modifier = Modifier)
                        ToastHost(state = toast)
                    }
                }
            }
            mainClock.advanceTimeByFrame()
            block()
        }
    }

    private fun ComposeUiTest.assertShown(text: String) {
        val inLiveRegion = hasText(text = text) and hasAnyAncestor(matcher = politeLiveRegion)
        assertEquals(expected = 1, actual = onAllNodes(matcher = inLiveRegion).fetchSemanticsNodes().size)
    }

    private fun ComposeUiTest.assertGone(text: String) {
        assertEquals(expected = 0, actual = onAllNodes(matcher = hasText(text = text)).fetchSemanticsNodes().size)
    }

    private companion object {
        const val WIDTH = 600
        const val HEIGHT = 300
        const val REASON = "Not removed: amount is read by 1 rule."
        const val OTHER_REASON = "Keep at least one condition."
        const val ALMOST_EXPIRED = 200L
        const val FRAME_SLACK = 50L
    }
}
