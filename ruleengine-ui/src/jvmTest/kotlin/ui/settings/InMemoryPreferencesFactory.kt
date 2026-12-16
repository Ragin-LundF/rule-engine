package ui.settings

import java.util.prefs.Preferences
import java.util.prefs.PreferencesFactory

/**
 * Replaces the OS preferences store for the whole test JVM: the `jvmTest` task names this class in the
 * `java.util.prefs.PreferencesFactory` system property, so every `Preferences.userRoot()` the app calls
 * (theme, right panel, dock, settings) reads and writes memory instead of the developer's real settings.
 */
class InMemoryPreferencesFactory : PreferencesFactory {

    override fun userRoot(): Preferences {
        return USER_ROOT
    }

    override fun systemRoot(): Preferences {
        return SYSTEM_ROOT
    }

    companion object {
        private val USER_ROOT = InMemoryPreferences(parent = null, name = "")
        private val SYSTEM_ROOT = InMemoryPreferences(parent = null, name = "")

        /**
         * Back to a first launch, for tests whose result depends on the stored UI layout. Works on the
         * in-memory root itself, never on `Preferences.userRoot()`, so it cannot touch a real store.
         * Clears values but keeps the nodes: the persistence objects hold their node for the JVM's life.
         */
        fun resetUserRoot() {
            clearTree(node = USER_ROOT)
        }

        private fun clearTree(node: Preferences) {
            node.clear()
            node.childrenNames().forEach { name -> clearTree(node = node.node(name)) }
        }
    }
}
