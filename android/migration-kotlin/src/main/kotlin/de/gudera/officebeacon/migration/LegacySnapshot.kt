package de.gudera.officebeacon.migration

import de.gudera.officebeacon.core.LegacyDay
import de.gudera.officebeacon.core.TimeStore
import org.json.JSONObject

/**
 * Pure Kotlin translation of the historical SharedPreferences day entries.
 * All rows are decoded before the native transaction, and corrupt rows throw
 * instead of being silently dropped. No Dropbox credentials are read.
 */
object LegacySnapshot {
    fun decode(preferences: Map<String, *>): List<LegacyDay> =
        preferences.entries.filter { it.key.startsWith("day:") }.sortedBy { it.key }.map { (key, value) ->
            require(value is String) { "Invalid legacy entry: $key" }
            val json = JSONObject(value)
            fun number(name: String, default: Long? = null): Long {
                if (!json.has(name)) return default ?: error("Missing field $name in $key")
                val n = json.get(name)
                require(n is Int || n is Long) { "Invalid number $name in $key" }
                return (n as Number).toLong()
            }
            fun flag(name: String): Boolean {
                if (!json.has(name)) return false
                val b = json.get(name)
                require(b is Boolean) { "Invalid flag $name in $key" }
                return b
            }
            LegacyDay(
                date = key.removePrefix("day:"),
                firstMs = number("first"),
                lastMs = number("last"),
                pauseMin = number("pause", 45L),
                pauseAfterMin = number("pauseAfter", 360L),
                limitMin = number("limit", 570L),
                alarm = flag("alarm"),
                mail = flag("mail")
            )
        }

    fun migrate(store: TimeStore, preferences: Map<String, *>): Long =
        store.importLegacy(decode(preferences))
}
