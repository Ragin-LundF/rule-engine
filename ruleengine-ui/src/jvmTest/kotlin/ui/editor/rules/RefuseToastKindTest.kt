package ui.editor.rules

import kotlinx.coroutines.CoroutineScope
import ui.components.feedback.ToastKind
import ui.editor.rules.model.StatusKind
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals

class RefuseToastKindTest {

    private val state = RuleEditorState(scope = CoroutineScope(EmptyCoroutineContext))

    @Test
    fun `a refusal shows a warning toast`() {
        state.refuse(msg = "Field is read by 2 rules", kind = StatusKind.IDLE)

        assertEquals(expected = ToastKind.WARNING, actual = state.toast.kind)
    }

    @Test
    fun `an error refusal shows an error toast`() {
        state.refuse(msg = "Sample not loaded", kind = StatusKind.ERROR)

        assertEquals(expected = ToastKind.ERROR, actual = state.toast.kind)
    }
}
