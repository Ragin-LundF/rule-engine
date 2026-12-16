package ui.workbench.rules

import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import ui.workbench.workspace.runOpenedProject
import ui.workbench.workspace.showMode
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

/** The table on a synthetic entry whose rules are written the way the generator writes them. */
@OptIn(ExperimentalTestApi::class)
class RuleTableExactTextFlowTest {

    private lateinit var root: Path

    @BeforeTest
    fun writeProject() {
        root = Files.createTempDirectory("table-project")
        Files.createDirectories(root.resolve("rules"))
        listOf("schema.yaml", "actions.yaml").forEach { name ->
            Files.writeString(root.resolve(name), requireNotNull(javaClass.getResource("/corpus/$name")).readText())
        }
        Files.writeString(root.resolve("manifest.yaml"), manifest(files = listOf("a", "b")))
        Files.writeString(root.resolve("rules/a.rule"), FIRST)
        Files.writeString(root.resolve("rules/b.rule"), SECOND)
    }

    @AfterTest
    fun deleteProject() {
        root.toFile().deleteRecursively()
    }

    @Test
    fun `not, brackets for mixed and or, a bare predicate and escapes read as the file writes them`() {
        runTable {
            listOf(
                "not channel equals \"kiosk\"",
                " and not gross > 100",
                "(",
                "    gross > 100",
                "     and itemCount > 3",
                ")",
                " or channel equals \"web\"",
                """note equals "say \"hi\" \\ now"""",
            ).forEach { line -> onAllNodesWithText(text = line)[0].assertExists() }
            onAllNodesWithText(text = "NOT channel equals \"kiosk\"").assertCountEquals(expectedSize = 0)

            scrollTableTo(text = "t-bare")
            onNodeWithContentDescription(label = "Show full expression of rule t-bare").performClick()
            waitForIdle()
            onNodeWithText(text = "every(orders[paid == true])").assertExists()
            onAllNodesWithText(text = "every(orders[paid == true]) == true").assertCountEquals(expectedSize = 0)
        }
    }

    @Test
    fun `a keyed sum and a join show their compact form and then every character`() {
        runTable {
            listOf("t-keyed" to KEYED, "t-join" to JOIN).forEach { (rule, exact) ->
                onNode(matcher = hasText(text = exact)).assertDoesNotExist()
                scrollTableTo(text = rule)
                onNodeWithContentDescription(label = "Show full expression of rule $rule").performClick()
                waitForIdle()
                onNode(matcher = hasText(text = exact)).assertExists()
            }
        }
    }

    @Test
    fun `the table lists the rules of every file with its number, file and the entry`() {
        runTable {
            onNodeWithText(text = "t · 2 files in run order. Select a rule to edit it.").assertExists()
            onNodeWithText(text = "01 · rules/a.rule").assertExists()
            // The rule open in the Builder is the selected row.
            val openRule = hasContentDescription(value = "Open rule t-not")
            onNode(matcher = isSelected() and hasAnyDescendant(matcher = openRule)).assertExists()
            scrollTableTo(text = "t-second")
            onNodeWithText(text = "07 · rules/b.rule").assertExists()
        }
    }

    @Test
    fun `All files lists each rule once`() {
        runTable {
            scrollTableTo(text = "t-second")
            onAllNodesWithContentDescription(label = "Open rule t-second").assertCountEquals(expectedSize = 1)

            chooseFile(name = "All files")
            showMode(mode = "Table")

            onAllNodesWithContentDescription(label = "Open rule t-not").assertCountEquals(expectedSize = 1)
            scrollTableTo(text = "t-second")
            onAllNodesWithContentDescription(label = "Open rule t-second").assertCountEquals(expectedSize = 1)
            onNodeWithText(text = "t · 1 file in run order. Select a rule to edit it.").assertExists()
        }
    }

    @Test
    fun `a file that does not parse stays in the table with its reason and leads to Code`() {
        Files.writeString(root.resolve("manifest.yaml"), manifest(files = listOf("a", "b", "c")))
        Files.writeString(root.resolve("rules/c.rule"), """
            rule "broken" {
              when

        """.trimIndent())
        runTable {
            scrollTableTo(text = "t-second")
            onAllNodesWithContentDescription(label = "Open rule t-second").assertCountEquals(expectedSize = 1)
            scrollTableTo(text = "⚠ rules/c.rule does not parse")
            onNodeWithContentDescription(label = "Show rules/c.rule in Code").performClick()
            waitForIdle()

            onNodeWithContentDescription(label = "Code").assertIsSelected()
            onNodeWithContentDescription(label = "Table").assertIsNotSelected()
        }
    }

    private fun runTable(block: DesktopComposeUiTest.() -> Unit) {
        runOpenedProject(manifest = root.resolve("manifest.yaml")) {
            showMode(mode = "Table")
            block()
        }
    }

    private fun DesktopComposeUiTest.chooseFile(name: String) {
        // The chip offers "All files" where a view can show several at once: the Diagram, not the Table.
        showMode(mode = "Diagram")
        onNodeWithContentDescription(label = "File: ", substring = true).performClick()
        waitForIdle()
        onNode(matcher = hasText(text = name) and hasAnyAncestor(matcher = isPopup())).performClick()
        waitForIdle()
    }

    private fun manifest(files: List<String>): String {
        return """
            name: t
            entries:
              - id: t
                schema: schema.yaml
                actions: actions.yaml
                rules:

        """.trimIndent() +
            files.joinToString(separator = "") { "      - rules/$it.rule\n" }
    }

    private companion object {
        const val KEYED = "abs(sum(orEmpty(ledger.costs.ads.byMonth)[monthKey in ledger.closedMonths].net))" +
            " / sum(sumByKey(\"monthKey\", ledger.sales.web.byMonth[monthKey in ledger.closedMonths].net," +
            " ledger.sales.store.byMonth[monthKey in ledger.closedMonths].net)) < 0.18"
        const val JOIN = "count(joinByKey(\"monthKey\", online: ledger.sales.web.byMonth.net," +
            " counter: ledger.sales.store.byMonth.net)[online > counter and online > 0]) > 1"
        val FIRST = """
            |rule "t-not" {
            |  when
            |    not channel equals "kiosk"
            |    and not gross > 100
            |  then
            |    mark "a"
            |}
            |
            |rule "t-mixed" {
            |  when
            |    (
            |        gross > 100
            |        and itemCount > 3
            |    )
            |    or channel equals "web"
            |  then
            |    mark "a"
            |}
            |
            |rule "t-bare" {
            |  when
            |    every(orders[paid == true])
            |  then
            |    mark "a"
            |}
            |
            |rule "t-escape" {
            |  when
            |    note equals "say \"hi\" \\ now"
            |  then
            |    mark "a"
            |}
            |
            |rule "t-keyed" {
            |  when
            |    $KEYED
            |  then
            |    mark "a"
            |}
            |
            |rule "t-join" {
            |  when
            |    $JOIN
            |  then
            |    mark "a"
            |}
            |
        """.trimMargin()
        val SECOND = """
            |rule "t-second" {
            |  when
            |    gross > 1
            |  then
            |    mark "b"
            |}
            |
        """.trimMargin()
    }
}

