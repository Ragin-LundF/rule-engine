package ui.components.text

import androidx.compose.ui.platform.ClipEntry

/** The plain text a clip carries, or null when it carries none. */
internal expect fun ClipEntry.plainText(): String?
