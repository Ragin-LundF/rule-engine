package ui.builder.board.model

/**
 * One entry of a board row's move menu — the keyboard path to what a drag does. [run] applies the move and returns
 * why it refused, or null when it moved.
 */
class BoardMove(val label: String, val run: () -> String?)
