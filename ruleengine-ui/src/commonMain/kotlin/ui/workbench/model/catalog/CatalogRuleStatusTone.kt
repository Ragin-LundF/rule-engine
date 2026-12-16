package ui.workbench.model.catalog

import ui.components.header.model.BadgeTone

fun CatalogRuleStatus.tone(): BadgeTone {
    return when (this) {
        CatalogRuleStatus.VALID -> BadgeTone.SUCCESS
        CatalogRuleStatus.INVALID -> BadgeTone.ERROR
        CatalogRuleStatus.DRAFT -> BadgeTone.WARNING
    }
}
