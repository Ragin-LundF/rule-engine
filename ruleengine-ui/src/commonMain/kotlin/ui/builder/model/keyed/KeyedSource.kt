package ui.builder.model.keyed

import ui.builder.model.BuilderOperand
import ui.builder.model.BuilderPathStep

/**
 * One source of a `sumByKey` call, read against the parts it shares with the other sources.
 *
 * [argument] is its position among the call's arguments (the key is argument 0), i.e. the
 * `SelectionStep.Argument` that reaches it. [own] are the steps that name this source — the ones between
 * the shared prefix and the shared suffix. [differences] are the [SharedPart.index]es where this source
 * writes other decorations than the shared ones, and [optionalDiffers] is true when its `optional` marker
 * (a missing policy, like `orEmpty`) differs from [KeyedSumView.optional]; so a deviation is shown next to
 * this source only.
 */
data class KeyedSource(
    val field: BuilderOperand.FieldRef,
    val identity: KeyedSourceIdentity,
    val argument: Int,
    val own: List<BuilderPathStep>,
    val differences: List<Int>,
    val optionalDiffers: Boolean,
)
