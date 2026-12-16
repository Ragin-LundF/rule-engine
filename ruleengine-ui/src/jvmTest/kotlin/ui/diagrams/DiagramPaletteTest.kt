package ui.diagrams

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Pins every diagram colour to design-tokens.md §2.3. Most of them are read from the app palettes, so a
 * palette change that would silently restyle the diagrams shows up here instead of in a screenshot.
 */
class DiagramPaletteTest {

    @Test
    fun `light diagram colours match the workbench tokens`() {
        val p = LightDiagramPalette
        assertEquals(expected = Color(0xFFF4F6FA), actual = p.diagramBg, message = "diagramBg")
        assertEquals(expected = Color(0xFFE9F1FF), actual = p.nodeBgRule, message = "nodeBgRule")
        assertEquals(expected = Color(0xFFE9F1FF), actual = p.nodeBgAnd, message = "nodeBgAnd")
        assertEquals(expected = Color(0xFFE5F7F0), actual = p.nodeBgOr, message = "nodeBgOr")
        assertEquals(expected = Color(0xFFFFF2DA), actual = p.nodeBgNot, message = "nodeBgNot")
        assertEquals(expected = Color(0xFFFFFFFF), actual = p.nodeBgCondition, message = "nodeBgCondition")
        assertEquals(expected = Color(0xFFFFFFFF), actual = p.nodeBgActions, message = "nodeBgActions")
        assertEquals(expected = Color(0xFFA3BDE5), actual = p.borderRule, message = "borderRule")
        assertEquals(expected = Color(0xFFA3BDE5), actual = p.borderAnd, message = "borderAnd")
        assertEquals(expected = Color(0xFF08775E).copy(alpha = 0.38f), actual = p.borderOr, message = "borderOr")
        assertEquals(expected = Color(0xFF985107), actual = p.borderNot, message = "borderNot")
        assertEquals(expected = Color(0xFFDDE2EB), actual = p.borderCondition, message = "borderCondition")
        assertEquals(expected = Color(0xFFDDE2EB), actual = p.borderActions, message = "borderActions")
        assertEquals(expected = Color(0xFF8E9BB3), actual = p.lineColor, message = "lineColor")
        assertEquals(expected = Color(0xFF285AA5), actual = p.labelRule, message = "labelRule")
        assertEquals(expected = Color(0xFF285AA5), actual = p.labelAnd, message = "labelAnd")
        assertEquals(expected = Color(0xFF08775E), actual = p.labelOr, message = "labelOr")
        assertEquals(expected = Color(0xFF985107), actual = p.labelNot, message = "labelNot")
        assertEquals(expected = Color(0xFF6644AD), actual = p.labelActions, message = "labelActions")
        assertEquals(expected = Color(0xFF285AA5), actual = p.labelField, message = "labelField")
        assertEquals(expected = Color(0xFF985107), actual = p.labelOp, message = "labelOp")
        assertEquals(expected = Color(0xFFFFF2DA), actual = p.operatorBg, message = "operatorBg")
        assertEquals(expected = Color(0xFF08775E), actual = p.labelValue, message = "labelValue")
        assertEquals(expected = Color(0xFF6644AD), actual = p.labelActionName, message = "labelActionName")
        assertEquals(expected = Color(0xFF1A253D), actual = p.labelArg, message = "labelArg")
        assertEquals(expected = Color(0xFF596980), actual = p.textDesc, message = "textDesc")
    }

    @Test
    fun `dark diagram colours match the workbench tokens`() {
        val p = DarkDiagramPalette
        assertEquals(expected = Color(0xFF141926), actual = p.diagramBg, message = "diagramBg")
        assertEquals(expected = Color(0xFF202F49), actual = p.nodeBgRule, message = "nodeBgRule")
        assertEquals(expected = Color(0xFF202F49), actual = p.nodeBgAnd, message = "nodeBgAnd")
        assertEquals(expected = Color(0xFF173E39), actual = p.nodeBgOr, message = "nodeBgOr")
        assertEquals(expected = Color(0xFF49341D), actual = p.nodeBgNot, message = "nodeBgNot")
        assertEquals(expected = Color(0xFF1D2434), actual = p.nodeBgCondition, message = "nodeBgCondition")
        assertEquals(expected = Color(0xFF1D2434), actual = p.nodeBgActions, message = "nodeBgActions")
        assertEquals(expected = Color(0xFF405B84), actual = p.borderRule, message = "borderRule")
        assertEquals(expected = Color(0xFF405B84), actual = p.borderAnd, message = "borderAnd")
        assertEquals(expected = Color(0xFF65DFB9).copy(alpha = 0.38f), actual = p.borderOr, message = "borderOr")
        assertEquals(expected = Color(0xFFFFCC87), actual = p.borderNot, message = "borderNot")
        assertEquals(expected = Color(0xFF343F54), actual = p.borderCondition, message = "borderCondition")
        assertEquals(expected = Color(0xFF343F54), actual = p.borderActions, message = "borderActions")
        assertEquals(expected = Color(0xFF8391AA), actual = p.lineColor, message = "lineColor")
        assertEquals(expected = Color(0xFF88BDFF), actual = p.labelRule, message = "labelRule")
        assertEquals(expected = Color(0xFF88BDFF), actual = p.labelAnd, message = "labelAnd")
        assertEquals(expected = Color(0xFF65DFB9), actual = p.labelOr, message = "labelOr")
        assertEquals(expected = Color(0xFFFFCC87), actual = p.labelNot, message = "labelNot")
        assertEquals(expected = Color(0xFFC3A6FF), actual = p.labelActions, message = "labelActions")
        assertEquals(expected = Color(0xFF88BDFF), actual = p.labelField, message = "labelField")
        assertEquals(expected = Color(0xFFFFCC87), actual = p.labelOp, message = "labelOp")
        assertEquals(expected = Color(0xFF49341D), actual = p.operatorBg, message = "operatorBg")
        assertEquals(expected = Color(0xFF65DFB9), actual = p.labelValue, message = "labelValue")
        assertEquals(expected = Color(0xFFC3A6FF), actual = p.labelActionName, message = "labelActionName")
        assertEquals(expected = Color(0xFFEDF2FE), actual = p.labelArg, message = "labelArg")
        assertEquals(expected = Color(0xFFADBAD1), actual = p.textDesc, message = "textDesc")
    }
}
