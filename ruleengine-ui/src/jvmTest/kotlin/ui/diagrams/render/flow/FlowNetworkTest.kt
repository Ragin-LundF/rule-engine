package ui.diagrams.render.flow

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import ui.diagrams.model.flow.FlowEdgeModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The curves follow the nodes where layout put them: after wrapping, after a resize, inside a zoomed layer. */
@OptIn(ExperimentalTestApi::class)
class FlowNetworkTest {

    private val edge = FlowEdgeModel(from = "a", to = "b")

    @Test
    fun `a curve runs from the right edge of the source to the left edge of the target`() {
        var bounds: FlowBounds? = null
        runComposeUiTest {
            setContent { Network(targetHeight = 40, onBounds = { bounds = it }) }
            waitForIdle()

            val (from, to) = bounds!!.curves(edges = listOf(edge)).single()

            assertEquals(expected = 100f, actual = from.x)
            assertEquals(expected = 10f, actual = from.y)
            assertTrue(actual = to.x > from.x, message = "the target column is to the right")
            assertEquals(expected = 20f, actual = to.y)
        }
    }

    @Test
    fun `a node that grows after wrapping moves the curve's end`() {
        var bounds: FlowBounds? = null
        var targetHeight by mutableStateOf(value = 40)
        runComposeUiTest {
            setContent { Network(targetHeight = targetHeight, onBounds = { bounds = it }) }
            waitForIdle()
            val before = bounds!!.curves(edges = listOf(edge)).single().second

            targetHeight = 120
            waitForIdle()

            assertEquals(expected = before.y + 40f, actual = bounds!!.curves(edges = listOf(edge)).single().second.y)
        }
    }

    @Test
    fun `zoom does not move the curves because they are measured inside the scaled layer`() {
        var bounds: FlowBounds? = null
        var zoom by mutableStateOf(value = 1f)
        runComposeUiTest {
            setContent {
                Box(
                    modifier = Modifier.graphicsLayer(
                        scaleX = zoom,
                        scaleY = zoom,
                        transformOrigin = TransformOrigin(pivotFractionX = 0f, pivotFractionY = 0f),
                    ),
                ) {
                    Network(targetHeight = 40, onBounds = { bounds = it })
                }
            }
            waitForIdle()
            val before = bounds!!.curves(edges = listOf(edge))

            zoom = 1.7f
            waitForIdle()

            assertEquals(expected = before, actual = bounds!!.curves(edges = listOf(edge)))
        }
    }

    @Test
    fun `an edge to a node that is not on screen is skipped`() {
        var bounds: FlowBounds? = null
        runComposeUiTest {
            setContent { Network(targetHeight = 40, onBounds = { bounds = it }) }
            waitForIdle()

            val missing = FlowEdgeModel(from = "a", to = "gone")

            assertEquals(expected = emptyList(), actual = bounds!!.curves(edges = listOf(missing)))
        }
    }

    @Composable
    private fun Network(targetHeight: Int, onBounds: (FlowBounds) -> Unit) {
        FlowNetwork(edges = listOf(edge), lit = null, columnCount = 2) { bounds ->
            onBounds(bounds)
            Column(modifier = Modifier.weight(weight = 1f)) {
                Box(
                    modifier = Modifier.width(width = 100.dp).height(height = 20.dp)
                        .flowNode(bounds = bounds, id = "a"),
                )
            }
            Column(modifier = Modifier.weight(weight = 1f)) {
                Box(
                    modifier = Modifier.width(width = 60.dp).height(height = targetHeight.dp)
                        .flowNode(bounds = bounds, id = "b"),
                )
            }
        }
    }
}
