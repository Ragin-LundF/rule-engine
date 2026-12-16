package ruleengine.intellij.yaml

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.jetbrains.yaml.schema.YamlJsonSchemaHighlightingInspection
import java.io.File

class RuleSchemaProviderTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        myFixture.enableInspections(YamlJsonSchemaHighlightingInspection::class.java)
    }

    fun testUnknownFieldTypeAndNormalizerAreFlagged() {
        myFixture.configureByText(
            "schema.yaml",
            """
                schema: s
                fields:
                  score:
                    type: <warning>integr</warning>
                    normalizers: [<warning>trimm</warning>]

            """.trimIndent(),
        )

        myFixture.checkHighlighting()
    }

    fun testUnknownManifestKeyIsFlagged() {
        myFixture.configureByText("manifest.yaml", """
            entries:
              - id: a
                <warning>rule</warning>: [x.rule]

        """.trimIndent())

        myFixture.checkHighlighting()
    }

    fun testFieldTypeIsCompleted() {
        myFixture.configureByText("schema.yaml", """
            fields:
              score:
                type: dec<caret>

        """.trimIndent())

        val offered = myFixture.completeBasic().map { element -> element.lookupString }

        assertEquals(listOf("decimal", "bigdecimal"), offered)
    }

    fun testActionArgTypesAreValid() {
        myFixture.configureByText("actions.yaml", """
            actions:
              label:
                argTypes: [variable_list]

        """.trimIndent())

        myFixture.checkHighlighting()
    }

    /** The engine's own example files must not get a single false warning. */
    fun testCoreExampleFilesAreValid() {
        val resources = File("../ruleengine-core/src/test/resources")
        val files = listOf(
            "full-schema.yaml", "full-actions.yaml", "full-manifest.yaml", "sample-schema.yaml", "manifest.yaml",
        )
        files.forEach { name ->
            myFixture.configureByText(name, resources.resolve(name).readText())

            myFixture.checkHighlighting()
        }
    }

    fun testOtherYamlFilesGetNoRuleSchema() {
        myFixture.configureByText("other.yaml", "foo: bar\n")

        myFixture.checkHighlighting()
    }
}
