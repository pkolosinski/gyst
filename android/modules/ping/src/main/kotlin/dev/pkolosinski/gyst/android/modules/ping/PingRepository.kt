package dev.pkolosinski.gyst.android.modules.ping

import com.github.f4b6a3.ulid.UlidCreator
import com.powersync.PowerSyncDatabase
import com.powersync.db.getBoolean
import com.powersync.db.getString
import kotlinx.coroutines.flow.combine
import kotlin.time.Clock

internal data class Ping(val id: String, val label: String, val done: Boolean)

internal enum class PingSync(val label: String) {
    Connecting("Connecting"),
    Offline("Offline"),
    OfflinePending("Offline · Changes waiting to sync"),
    Syncing("Syncing"),
    Unavailable("Sync unavailable"),
    Pending("Changes waiting to sync"),
    Synced("Synced"),
}

internal class PingRepository(private val db: PowerSyncDatabase) {
    val pings = db.watch("SELECT id, label, done FROM pings ORDER BY id DESC") { row ->
        Ping(row.getString("id"), row.getString("label"), row.getBoolean("done"))
    }

    private val pendingWrites = db.watch("SELECT EXISTS (SELECT 1 FROM ps_crud)") { row ->
        row.getBoolean(0) == true
    }

    val sync = combine(db.currentStatus.asFlow(), pendingWrites) { status, uploads ->
        val pending = uploads.single()
        val syncing = pending || status.uploading || status.downloading || status.hasSynced != true
        when {
            status.connecting && status.anyError == null -> PingSync.Connecting
            !status.connected -> if (pending) PingSync.OfflinePending else PingSync.Offline
            status.anyError != null -> if (pending) PingSync.Pending else PingSync.Unavailable
            syncing -> PingSync.Syncing
            else -> PingSync.Synced
        }
    }

    suspend fun add(label: String) {
        val id = UlidCreator.getMonotonicUlid().toString()
        db.execute(
            "INSERT INTO pings (id, label, done, updated_at) VALUES (?, ?, 0, ?)",
            listOf(id, label, Clock.System.now().toString()),
        )
    }

    suspend fun setDone(id: String, done: Boolean) {
        db.execute(
            "UPDATE pings SET done = ?, updated_at = ? WHERE id = ?",
            listOf(if (done) 1 else 0, Clock.System.now().toString(), id),
        )
    }

    suspend fun delete(id: String) {
        db.execute("DELETE FROM pings WHERE id = ?", listOf(id))
    }
}
