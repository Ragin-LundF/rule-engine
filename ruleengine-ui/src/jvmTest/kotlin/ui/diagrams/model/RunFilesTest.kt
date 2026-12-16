package ui.diagrams.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RunFilesTest {

    private val files = listOf("a.rule" to text(ids = listOf("one", "two")), "b.rule" to text(ids = listOf("three")))

    @Test
    fun `numbers count on across a file boundary`() {
        val steps = runOf(files = files).files.flatMap { file -> file.steps }

        assertEquals(expected = listOf(1, 2, 3), actual = steps.map { step -> step.number })
    }

    @Test
    fun `an unparsable file says why, has no rules and the numbering goes on without a gap`() {
        val run = runOf(files = listOf(files[0], "broken.rule" to "rule \"x\" {", files[1]))

        val broken = run.files[1]
        assertIs<RunFileStatus.DoesNotParse>(value = broken.status)
        assertTrue(actual = broken.status.message().orEmpty().startsWith(prefix = "does not parse: "))
        assertEquals(expected = emptyList(), actual = broken.steps)
        assertEquals(expected = 3, actual = run.files[2].steps.single().number)
        assertTrue(actual = run.engineWouldRefuse)
    }

    @Test
    fun `a missing file is named and the entry is refused`() {
        val run = runOf(files = listOf(files[0], "gone.rule" to null))

        assertEquals(expected = RunFileStatus.Missing, actual = run.files[1].status)
        assertEquals(expected = "file missing", actual = run.files[1].status.message())
        assertTrue(actual = run.engineWouldRefuse)
    }

    @Test
    fun `readable files are not refused`() {
        assertEquals(expected = false, actual = runOf(files = files).engineWouldRefuse)
    }

    @Test
    fun `an edited buffer with a rule added is one unlabeled section numbered on`() {
        val run = editedBufferRun(text = text(ids = listOf("one", "two", "added", "three")))

        assertNull(actual = run.files.single().path)
        assertEquals(expected = listOf(1, 2, 3, 4), actual = run.files.single().steps.map { step -> step.number })
        assertEquals(expected = EDITED_BUFFER_CAPTION, actual = run.caption)
    }

    @Test
    fun `an edited buffer with a rule removed shows what is left`() {
        val run = editedBufferRun(text = text(ids = listOf("one")))

        assertEquals(expected = 1, actual = run.files.single().steps.size)
    }

    @Test
    fun `an edited buffer that does not parse shows the reason and no rules`() {
        val run = editedBufferRun(text = "rule \"x\" {")

        assertIs<RunFileStatus.DoesNotParse>(value = run.files.single().status)
        assertEquals(expected = emptyList(), actual = run.files.single().steps)
        assertTrue(actual = run.engineWouldRefuse)
    }

    private fun text(ids: List<String>): String {
        return ids.joinToString(separator = "\n") { id ->
            """
                rule "$id" {
                  when
                    a > 1
                  then
                    x "y"
                }

            """.trimIndent()
        }
    }
}
