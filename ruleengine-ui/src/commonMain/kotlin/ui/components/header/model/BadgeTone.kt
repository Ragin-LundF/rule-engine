package ui.components.header.model

/**
 * What a tag means, mapped to its colours by the tag rather than by the caller (design-tokens §2.4): `INFO` is
 * the default `.tag`, then `green`, `gray`, `amber` and `bad`.
 */
enum class BadgeTone {
    INFO,
    SUCCESS,
    NEUTRAL,
    WARNING,
    ERROR,
}
