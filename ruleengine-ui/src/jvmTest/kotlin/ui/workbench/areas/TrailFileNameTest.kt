package ui.workbench.areas

import ui.workbench.model.catalog.CatalogRule
import ui.workbench.model.catalog.RuleTreeFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** R3: the open rule's file is always named somewhere — by the binding chip, or with "All files" by the trail. */
class TrailFileNameTest {

    private val files = listOf(
        RuleTreeFile(relativePath = "rules/orders.rule", rules = listOf(CatalogRule(id = "small-order"))),
        RuleTreeFile(relativePath = "rules/refunds.rule", rules = listOf(CatalogRule(id = "late-refund"))),
    )

    @Test
    fun `with all files the trail names the file the open rule is in`() {
        val name = trailFileName(
            showAllRules = true,
            ruleTreeFiles = files,
            ruleId = "late-refund",
            selectedFile = "rules/orders.rule",
        )

        assertEquals(expected = "refunds.rule", actual = name)
    }

    @Test
    fun `with one file bound the chip names it, so the trail does not`() {
        val name = trailFileName(
            showAllRules = false,
            ruleTreeFiles = files,
            ruleId = "late-refund",
            selectedFile = "rules/refunds.rule",
        )

        assertNull(actual = name)
    }
}
