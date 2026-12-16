package ui.diagrams.model

import ruleengine.dsl.ast.rule.RuleAst
import ruleengine.dsl.parser.Parser
import ui.builder.RuleAstToBuilderMapper

internal const val EDITED_BUFFER_CAPTION: String = "All files · edited — file headings return once saved or reopened"

/**
 * The run as the engine takes it: files in manifest order, rules in file order, numbered across the whole entry
 * so a file boundary never restarts the count. A null text is a file that could not be read.
 */
internal fun runOf(files: List<Pair<String?, String?>>): RunModel {
    var number = 0
    return RunModel(
        files = files.map { (path, text) ->
            val parsed = text?.let { parse(text = it) }
            val rules = parsed?.getOrNull().orEmpty()
            RunFileModel(
                path = path,
                steps = rules.map { rule ->
                    number += 1
                    RunStepModel(number = number, rule = RuleAstToBuilderMapper.map(rule = rule))
                },
                status = statusOf(text = text, parsed = parsed),
            )
        },
    )
}

/**
 * The All-files buffer after an edit. It cannot be cut back into files, so it is one unlabeled section; a
 * buffer that does not parse says so rather than show the rules it held before.
 */
internal fun editedBufferRun(text: String): RunModel {
    return runOf(files = listOf(null to text)).copy(caption = EDITED_BUFFER_CAPTION)
}

private fun statusOf(text: String?, parsed: Result<List<RuleAst>>?): RunFileStatus {
    if (text == null) {
        return RunFileStatus.Missing
    }
    val failure = parsed?.exceptionOrNull() ?: return RunFileStatus.Ok
    val reason = failure.message?.lineSequence()?.firstOrNull()
    return RunFileStatus.DoesNotParse(reason = reason?.ifBlank { null } ?: "invalid rule text")
}

private fun parse(text: String): Result<List<RuleAst>> {
    return runCatching { Parser(input = text).parseRules() }
}
