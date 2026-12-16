package ui.components.icons

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The prototype's icon set (`paths` in `workbench.js`). The icons are read reflectively, so a prototype icon
 * that is missing, renamed or unpinned fails here.
 */
class WorkbenchIconsTest {

    @Test
    fun `every icon of the prototype exists`() {
        assertEquals(expected = prototypeIconNames, actual = allIcons().map { it.name }.toSet())
    }

    @Test
    fun `every icon is one round stroked path in a 24 unit viewport shown at 17 dp`() {
        allIcons().forEach { icon ->
            assertEquals(expected = 24f, actual = icon.viewportWidth, message = icon.name)
            assertEquals(expected = 24f, actual = icon.viewportHeight, message = icon.name)
            assertEquals(expected = 17.dp, actual = icon.defaultWidth, message = icon.name)
            assertEquals(expected = 17.dp, actual = icon.defaultHeight, message = icon.name)

            val path = assertIs<VectorPath>(value = icon.root.single(), message = icon.name)
            assertIs<PathNode.MoveTo>(value = path.pathData.first(), message = icon.name)
            assertTrue(actual = path.pathData.size > 1, message = icon.name)
            assertNull(actual = path.fill, message = icon.name)
            assertEquals(expected = 1.8f, actual = path.strokeLineWidth, message = icon.name)
            assertEquals(expected = StrokeCap.Round, actual = path.strokeLineCap, message = icon.name)
            assertEquals(expected = StrokeJoin.Round, actual = path.strokeLineJoin, message = icon.name)
        }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `the icon defaults to 17 dp and carries its accessible name`() {
        runDesktopComposeUiTest {
            setContent {
                WorkbenchIcon(icon = WorkbenchIcons.Save, contentDescription = "Save")
            }

            onNodeWithContentDescription(label = "Save")
                .assertWidthIsEqualTo(expectedWidth = 17.dp)
                .assertHeightIsEqualTo(expectedHeight = 17.dp)
        }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `the stroke takes the tint of the call site`() {
        val tint = Color.Green
        runDesktopComposeUiTest {
            setContent {
                // Large enough that the stroke covers whole pixels; at 17 dp every pixel is anti-aliased.
                WorkbenchIcon(
                    icon = WorkbenchIcons.Panel,
                    contentDescription = null,
                    modifier = Modifier.testTag(tag = "icon"),
                    size = 96.dp,
                    tint = tint,
                )
            }

            val pixels = onNodeWithTag(testTag = "icon").captureToImage().toPixelMap()
            val colours = (0 until pixels.width).flatMap { x -> (0 until pixels.height).map { y -> pixels[x, y] } }
            assertTrue(actual = tint in colours, message = "no pixel in the call-site tint")
            assertTrue(actual = Color.Black !in colours, message = "the vector's own paint leaked through")
        }
    }

    private fun allIcons(): List<ImageVector> {
        return WorkbenchIcons::class.java.methods
            .filter { it.returnType == ImageVector::class.java && it.parameterCount == 0 }
            .map { it.invoke(WorkbenchIcons) as ImageVector }
    }

    private companion object {
        val prototypeIconNames = setOf(
            "rules", "Schema", "Actions", "Manifest", "Samples", "Settings", "back", "next", "down", "save",
            "panel", "moon", "play", "check", "close", "edit", "file", "plus", "code",
        )
    }
}
