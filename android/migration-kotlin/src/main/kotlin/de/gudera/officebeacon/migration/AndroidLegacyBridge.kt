package de.gudera.officebeacon.migration

import android.content.Context
import de.gudera.officebeacon.core.TimeStore

/**
 * Integration skeleton. Not wired to the released app.
 * Call on a worker thread once the old Java writer has stopped, before
 * enabling the future Kotlin service. Never delete or rewrite the old
 * preferences here. The native SQLite migration marker prevents reimports.
 */
object AndroidLegacyBridge {
    fun migrate(context: Context): TimeStore {
        val app = context.applicationContext
        val path = app.getDatabasePath("officebeacon-core.sqlite")
        path.parentFile?.mkdirs()
        val store = TimeStore.open(path.absolutePath)
        try {
            val snapshot = app.getSharedPreferences("office", Context.MODE_PRIVATE).all
            LegacySnapshot.migrate(store, snapshot)
            return store
        } catch (e: Exception) {
            store.close()
            throw e
        }
    }
}
