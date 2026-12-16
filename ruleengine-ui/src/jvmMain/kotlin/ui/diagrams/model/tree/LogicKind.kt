package ui.diagrams.model.tree

/** The title of a logic box. NOT is the engine's own node kind in a trace; a tree shows it as [Logic.negated]. */
enum class LogicKind {
    AND,
    OR,
    NOT,
}
