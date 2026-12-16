package ui.components.text

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.asAwtTransferable
import java.awt.datatransfer.DataFlavor

// The UI's version of this is an expect/actual pair, which only multiplatform modules compile.
@OptIn(ExperimentalComposeUiApi::class)
internal fun ClipEntry.plainText(): String? {
    val transferable = asAwtTransferable ?: return null
    if (!transferable.isDataFlavorSupported(DataFlavor.stringFlavor)) {
        return null
    }
    return transferable.getTransferData(DataFlavor.stringFlavor) as? String
}
