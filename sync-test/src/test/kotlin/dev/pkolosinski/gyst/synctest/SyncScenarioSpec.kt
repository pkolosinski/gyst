package dev.pkolosinski.gyst.synctest

import com.github.f4b6a3.ulid.UlidCreator
import com.powersync.DatabaseDriverFactory
import com.powersync.PowerSyncDatabase
import com.powersync.db.getBoolean
import com.powersync.db.getString
import dev.pkolosinski.gyst.contract.PingDto
import dev.pkolosinski.gyst.sync.AppSchema
import dev.pkolosinski.gyst.sync.GystBackendConnector
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val serverUrl = "http://localhost:${System.getenv("GYST_SERVER_PORT") ?: "8081"}"
private val powerSyncUrl = "http://localhost:${System.getenv("GYST_POWERSYNC_PORT") ?: "8080"}"
private val createdAt = Instant.parse("2026-12-15T10:00:00Z")

class SyncScenarioSpec : FunSpec({
    test("an offline insert reaches a second client and web after reconnection") {
        val ping =
            PingDto(UlidCreator.getMonotonicUlid().toString(), "Offline insert", false, createdAt)

        withClients(ping.id) { a, b, connector, web ->
            a.disconnect()
            a.insertPing(ping)

            a.watchPing(ping.id).first() shouldBe listOf(ping)
            a.getNextCrudTransaction()?.crud?.single()?.id shouldBe ping.id
            b.watchPing(ping.id).first() shouldBe emptyList()
            web.getPing(ping.id) shouldBe null

            a.connect(connector)

            b.awaitPing("Client B", ping)
            web.getPing(ping.id) shouldBe ping
        }
    }

    test(
        "a stale offline update drains from the queue and both clients and web keep the newer update",
    ) {
        val original =
            PingDto(UlidCreator.getMonotonicUlid().toString(), "Original", false, createdAt)
        val stale = original.copy(label = "Offline update", updatedAt = createdAt + 1.seconds)
        val winner = original.copy(
            label = "Online update",
            done = true,
            updatedAt = createdAt + 2.seconds,
        )

        withClients(original.id) { a, b, connector, web ->
            b.insertPing(original)
            a.awaitPing("Client A", original)

            a.disconnect()
            a.updatePing(stale)
            a.watchPing(stale.id).first() shouldBe listOf(stale)
            a.getNextCrudTransaction()?.crud?.single()?.id shouldBe stale.id

            b.updatePing(winner)
            b.awaitUploadQueueEmpty("Client B")
            web.getPing(winner.id) shouldBe winner

            a.connect(connector)

            a.awaitUploadQueueEmpty("Client A")
            a.awaitPing("Client A", winner)
            b.watchPing(winner.id).first() shouldBe listOf(winner)
            web.getPing(winner.id) shouldBe winner
        }
    }
})

private suspend fun withClients(
    pingId: String,
    scenario: suspend (
        PowerSyncDatabase,
        PowerSyncDatabase,
        GystBackendConnector,
        HttpClient,
    ) -> Unit,
) {
    val directory = createTempDirectory("gyst-sync-").toFile()
    try {
        HttpClient(OkHttp) {
            expectSuccess = true
            install(HttpTimeout) { requestTimeoutMillis = 10_000 }
        }.use { http ->
            val connector = GystBackendConnector(http, serverUrl, powerSyncUrl)
            try {
                withDatabase(directory.resolve("client-a.db")) { a ->
                    withDatabase(directory.resolve("client-b.db")) { b ->
                        a.connect(connector)
                        b.connect(connector)
                        awaitSync("both clients' first sync") {
                            a.waitForFirstSync()
                            b.waitForFirstSync()
                        }
                        scenario(a, b, connector, http)
                    }
                }
            } finally {
                withContext(NonCancellable) { http.delete("$serverUrl/api/pings/$pingId") }
            }
        }
    } finally {
        directory.deleteRecursively()
    }
}

private suspend fun withDatabase(file: File, block: suspend (PowerSyncDatabase) -> Unit) =
    coroutineScope {
        val database =
            PowerSyncDatabase(
                DatabaseDriverFactory(),
                AppSchema,
                dbFilename = file.path,
                scope = this,
            )
        try {
            block(database)
        } finally {
            withContext(NonCancellable) { database.close() }
        }
    }

private suspend fun HttpClient.getPing(id: String): PingDto? {
    val response = get("$serverUrl/api/pings")
    return Json.decodeFromString<List<PingDto>>(response.bodyAsText()).singleOrNull { it.id == id }
}

private suspend fun PowerSyncDatabase.insertPing(ping: PingDto) {
    execute(
        "INSERT INTO pings (id, label, done, updated_at) VALUES (?, ?, ?, ?)",
        listOf(ping.id, ping.label, if (ping.done) 1 else 0, ping.updatedAt.toString()),
    )
}

private suspend fun PowerSyncDatabase.updatePing(ping: PingDto) {
    execute(
        "UPDATE pings SET label = ?, done = ?, updated_at = ? WHERE id = ?",
        listOf(ping.label, if (ping.done) 1 else 0, ping.updatedAt.toString(), ping.id),
    )
}

private fun PowerSyncDatabase.watchPing(id: String) =
    watch("SELECT id, label, done, updated_at FROM pings WHERE id = ?", listOf(id)) { row ->
        PingDto(
            row.getString("id"),
            row.getString("label"),
            row.getBoolean("done"),
            Instant.parse(row.getString("updated_at")),
        )
    }

private suspend fun PowerSyncDatabase.awaitPing(client: String, ping: PingDto) {
    awaitSync("$client to observe $ping") { watchPing(ping.id).first { it == listOf(ping) } }
}

private suspend fun PowerSyncDatabase.awaitUploadQueueEmpty(client: String) {
    awaitSync("$client to drain its upload queue") {
        watch("SELECT EXISTS (SELECT 1 FROM ps_crud)") {
            it.getBoolean(0) == true
        }.first { !it.single() }
    }
}

private suspend fun awaitSync(description: String, block: suspend () -> Unit) {
    check(
        withTimeoutOrNull(30.seconds) {
            block()
        } != null,
    ) { "Timed out waiting for $description" }
}
