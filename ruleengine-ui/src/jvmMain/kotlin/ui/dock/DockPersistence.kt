package ui.dock

import ui.dock.model.DockSurface
import java.util.prefs.Preferences

/**
 * Stores the dock's height and whether it is open, in the same preferences node as the theme and the
 * right panel.
 *
 * **One height, four open flags.** Height is a statement about how much of the window a reader wants
 * given to reference material, and that answer does not change between areas — per-area heights would
 * make the canvas jump every time the area changed, for a reason nobody asked for. Whether the dock is
 * *open* genuinely does differ, and [DockSurface.openByDefault] is where that decision lives.
 *
 * Clamped on read as well as on write, for the reason [RightPanelPersistence] gives for the same
 * treatment: a stored value can outlive the range that produced it. Unlike the right panel, the dock
 * has a second, dynamic limit that depends on the window — that one belongs to the layout and is
 * deliberately not stored here, so a session on a small screen cannot overwrite a preference set on a
 * large one.
 */
object DockPersistence {
    private const val HEIGHT_KEY = "dockHeight"
    // A new key: values under the old "dockExpanded." were also written by tab clicks and older builds, and
    // read as the user's choice they would keep the short-window default (Q-646) from ever showing.
    private const val EXPANDED_PREFIX = "dockOpen."
    private val prefs: Preferences = Preferences.userRoot().node("rule-engine-ui")

    fun loadHeight(): Float = prefs.getFloat(HEIGHT_KEY, DEFAULT_HEIGHT).coerceIn(MIN_HEIGHT, MAX_HEIGHT)

    fun saveHeight(height: Float) {
        prefs.putFloat(HEIGHT_KEY, height.coerceIn(MIN_HEIGHT, MAX_HEIGHT))
    }

    /** Null when the user never opened or closed this dock, so the default can still depend on the window. */
    fun loadExpanded(surface: DockSurface): Boolean? {
        val key = EXPANDED_PREFIX + surface.name
        return if (prefs.get(key, null) == null) null else prefs.getBoolean(key, false)
    }

    fun saveExpanded(surface: DockSurface, expanded: Boolean) {
        prefs.putBoolean(EXPANDED_PREFIX + surface.name, expanded)
    }

    /** The preview's height (D-10): `height = 116` in the prototype; a double-click on the grip returns to it. */
    const val DEFAULT_HEIGHT: Float = 116f

    /** `Math.max(65, …)` in the prototype's grip drag. */
    const val MIN_HEIGHT: Float = 65f

    /**
     * An upper bound rather than none: past this the canvas is the smaller half, and the dock is
     * reference material. The window imposes a lower ceiling (34 % of its height) — see `CanvasDockScaffold`.
     */
    const val MAX_HEIGHT: Float = 640f
}
