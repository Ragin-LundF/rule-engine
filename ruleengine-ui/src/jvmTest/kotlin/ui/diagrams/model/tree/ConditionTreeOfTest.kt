package ui.diagrams.model.tree

import ruleengine.dsl.parser.Parser
import ui.builder.RuleAstToBuilderMapper
import ui.builder.model.BuilderRule
import ui.workbench.model.history.RowAnchor
import kotlin.test.Test
import kotlin.test.assertEquals

class ConditionTreeOfTest {

    @Test
    fun `and binds tighter than or, and a bracketed group is a box of its own`() {
        val tree = treeOf(condition = "a == 1 and b == 2 or (c == 3 and not d == 4)")

        val or = tree as TreeNodeModel.Logic
        assertEquals(expected = LogicKind.OR, actual = or.kind)
        val (firstRun, group) = or.children
        assertEquals(expected = listOf("a == 1", "b == 2"), actual = leafTexts(node = firstRun))
        assertEquals(expected = LogicKind.AND, actual = (firstRun as TreeNodeModel.Logic).kind)
        assertEquals(expected = listOf("c == 3", "d == 4"), actual = leafTexts(node = group))
    }

    @Test
    fun `a negated leaf keeps its operands and carries the NOT as a flag`() {
        val leaf = treeOf(condition = "not amount > 5") as TreeNodeModel.Leaf

        assertEquals(
            expected = TreeLeafModel(left = "amount", operator = ">", right = "5", negated = true),
            actual = leaf.leaf,
        )
    }

    @Test
    fun `a negated group is one NOT box, not a box in a box`() {
        val tree = treeOf(condition = "a == 1 and not (b == 2 and c == 3)") as TreeNodeModel.Logic

        val negated = tree.children.last() as TreeNodeModel.Logic
        assertEquals(expected = true, actual = negated.negated)
        assertEquals(expected = listOf("b == 2", "c == 3"), actual = leafTexts(node = negated))
        assertEquals(expected = 2, actual = negated.children.size)
    }

    @Test
    fun `a negated group inside a negated group keeps both NOT levels`() {
        val outer = treeOf(condition = "not (not (a == 1 or b == 2))") as TreeNodeModel.Logic

        assertEquals(expected = true, actual = outer.negated)
        val inner = outer.children.single() as TreeNodeModel.Logic
        assertEquals(expected = true, actual = inner.negated)
        assertEquals(expected = LogicKind.OR, actual = inner.kind)
        assertEquals(expected = listOf("a == 1", "b == 2"), actual = leafTexts(node = inner))
    }

    @Test
    fun `not not a single condition keeps both NOT levels`() {
        val outer = treeOf(condition = "not (not a == 1)") as TreeNodeModel.Logic

        assertEquals(expected = true, actual = outer.negated)
        val inner = outer.children.single()
        val negatedTwice = (inner as? TreeNodeModel.Logic)?.negated ?: (inner as TreeNodeModel.Leaf).leaf.negated
        assertEquals(expected = true, actual = negatedTwice)
    }

    @Test
    fun `a leaf is anchored by its position and its written row`() {
        val tree = treeOf(condition = "a == 1 and (b == 2 or c == 3)") as TreeNodeModel.Logic

        val inner = tree.children.last() as TreeNodeModel.Logic
        val anchors = inner.children.map { child -> (child as TreeNodeModel.Leaf).anchor }
        assertEquals(
            expected = listOf(
                RowAnchor(path = listOf(1, 0), fingerprint = "b == 2"),
                RowAnchor(path = listOf(1, 1), fingerprint = "c == 3"),
            ),
            actual = anchors,
        )
    }

    @Test
    fun `a bare predicate has no operator or right side`() {
        val leaf = treeOf(condition = "any(items[paid == true])") as TreeNodeModel.Leaf

        assertEquals(expected = "", actual = leaf.leaf.operator)
        assertEquals(expected = "", actual = leaf.leaf.right)
    }

    private fun treeOf(condition: String): TreeNodeModel {
        val text = """
            rule "r" {
              when
                $condition
              then
                label "x"
            }
        """.trimIndent()
        val rule = Parser(input = text).parseRules().single()
        val built = RuleAstToBuilderMapper.map(rule = rule) as BuilderRule.Supported
        return conditionTreeOf(nodes = built.conditionNodes)
    }

    private fun leafTexts(node: TreeNodeModel): List<String> {
        return when (node) {
            is TreeNodeModel.Leaf -> listOf(node.leaf.text)
            is TreeNodeModel.Logic -> node.children.flatMap { child -> leafTexts(node = child) }
        }
    }
}
