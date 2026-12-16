package ui.workbench.rules

import ruleengine.dsl.parser.Parser
import ui.builder.RuleAstToBuilderMapper
import ui.builder.model.BuilderRule
import ui.editor.rules.RuleEditorState
import ui.editor.rules.WHOLE_ENTRY_BUFFER
import ui.findRuleBlockRange
import ui.workbench.rules.model.TableFileModel
import ui.workbench.rules.model.TableRuleModel

/**
 * The rule files the table reads: every file of the entry in run order, the open one as it stands in the
 * buffer. With "All files" on, the buffer holds every file and is the one text read.
 */
internal fun RuleEditorState.tableFiles(): List<TableFileModel> {
    return ruleTextsForCurrentEntryWithOpenBuffer().map { (path, text) ->
        tableFileOf(path = path.takeUnless { it == WHOLE_ENTRY_BUFFER }, text = text)
    }
}

private fun tableFileOf(path: String?, text: String): TableFileModel {
    return runCatching { Parser(input = text).parseRules() }.fold(
        onSuccess = { asts ->
            TableFileModel(
                path = path,
                rules = asts.map { ast ->
                    tableRuleOf(rule = RuleAstToBuilderMapper.map(rule = ast), file = path, text = text)
                },
            )
        },
        onFailure = { error ->
            TableFileModel(path = path, rules = emptyList(), problem = error.message ?: "does not parse")
        },
    )
}

private fun tableRuleOf(rule: BuilderRule, file: String?, text: String): TableRuleModel {
    val sourceText = (rule as? BuilderRule.Unsupported)
        ?.let { findRuleBlockRange(fullText = text, ruleId = it.id) }
        ?.let { range -> text.substring(range.first, range.last + 1) }
    return TableRuleModel(rule = rule, file = file, sourceText = sourceText)
}
