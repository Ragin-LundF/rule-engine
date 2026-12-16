package ui.settings

import java.util.prefs.AbstractPreferences

/**
 * A preferences node that lives only as long as the test JVM. [AbstractPreferences] caches every child it
 * creates, so the node only keeps its own key/value pairs.
 */
class InMemoryPreferences(parent: InMemoryPreferences?, name: String) : AbstractPreferences(parent, name) {
    private val values = HashMap<String, String>()

    override fun putSpi(key: String, value: String) {
        values[key] = value
    }

    override fun getSpi(key: String): String? {
        return values[key]
    }

    override fun removeSpi(key: String) {
        values.remove(key)
    }

    override fun removeNodeSpi() {
        values.clear()
    }

    override fun keysSpi(): Array<String> {
        return values.keys.toTypedArray()
    }

    override fun childrenNamesSpi(): Array<String> {
        return emptyArray()
    }

    override fun childSpi(name: String): AbstractPreferences {
        return InMemoryPreferences(parent = this, name = name)
    }

    override fun syncSpi() {
        // Nothing to sync: memory is the only store.
    }

    override fun flushSpi() {
        // Nothing to flush: memory is the only store.
    }
}
