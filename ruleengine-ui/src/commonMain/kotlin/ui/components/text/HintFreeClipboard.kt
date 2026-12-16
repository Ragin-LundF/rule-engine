package ui.components.text

import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.NativeClipboard

/**
 * The clipboard a [SeparatorWrappedText] selection copies into: the selected text minus the break hints, handed
 * to [copyTo]. Reading and anything that is not text go to [inner] unchanged.
 */
internal class HintFreeClipboard(
    private val inner: Clipboard,
    private val copyTo: (String) -> Unit,
    private val hinted: Boolean,
) : Clipboard {

    // The interface still requires this member; it only forwards, so the deprecated call stays with Compose.
    @Deprecated(message = "Use platform-specific extension to get platform reference.")
    override val nativeClipboard: NativeClipboard
        @Suppress("DEPRECATION")
        get() = inner.nativeClipboard

    override suspend fun getClipEntry(): ClipEntry? {
        return inner.getClipEntry()
    }

    override suspend fun setClipEntry(clipEntry: ClipEntry?) {
        val text = clipEntry?.plainText()
        if (text == null) {
            inner.setClipEntry(clipEntry = clipEntry)
            return
        }
        copyTo(if (hinted) SeparatorBreaks.stripped(text = text) else text)
    }
}
