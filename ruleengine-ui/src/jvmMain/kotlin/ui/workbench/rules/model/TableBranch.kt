package ui.workbench.rules.model

import ui.components.header.model.BadgeTone

enum class TableBranch(val label: String, val tone: BadgeTone) {
    THEN(label = "Then", tone = BadgeTone.SUCCESS),
    ELSE(label = "Else", tone = BadgeTone.NEUTRAL),
    NOT_EXISTS(label = "Not exists", tone = BadgeTone.WARNING),
}
