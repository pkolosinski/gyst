package dev.pkolosinski.gyst.sync

import com.powersync.PowerSyncDatabase
import com.powersync.connectors.PowerSyncBackendConnector
import com.powersync.connectors.PowerSyncCredentials
import com.powersync.db.crud.CrudEntry
import com.powersync.db.crud.UpdateType
import dev.pkolosinski.gyst.contract.PowerSyncTokenResponse
import dev.pkolosinski.gyst.contract.UpsertPingRequest
import io.ktor.client.HttpClient
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.Json
import kotlin.time.Instant

class GystBackendConnector(
    private val http: HttpClient,
    serverUrl: String,
    powerSyncUrl: String,
) : PowerSyncBackendConnector() {
    private val serverUrl = serverUrl.trimEnd('/')
    private val powerSyncUrl = powerSyncUrl.trimEnd('/')

    override suspend fun fetchCredentials(): PowerSyncCredentials {
        val response = http.get("$serverUrl/api/auth/powersync-token") { expectSuccess = true }
        val credentials = Json.decodeFromString<PowerSyncTokenResponse>(response.bodyAsText())
        return PowerSyncCredentials(endpoint = powerSyncUrl, token = credentials.token)
    }

    override suspend fun uploadData(database: PowerSyncDatabase) {
        val tx = database.getNextCrudTransaction() ?: return
        for (entry in tx.crud) {
            check(entry.table == PINGS_TABLE) {
                "No upload route for PowerSync table ${entry.table}"
            }
            val url = "$serverUrl/api/pings/${entry.id}"
            when (entry.op) {
                UpdateType.PUT, UpdateType.PATCH -> http.put(url) {
                    expectSuccess = true
                    contentType(ContentType.Application.Json)
                    setBody(Json.encodeToString(entry.toUpsertRequest()))
                }

                UpdateType.DELETE -> http.delete(url) { expectSuccess = true }
            }
        }
        tx.complete(null)
    }

    private fun CrudEntry.toUpsertRequest(): UpsertPingRequest {
        val values = previousValues.orEmpty() + opData.orEmpty()
        val done = when (values["done"]) {
            "0" -> false
            "1" -> true
            else -> error("PowerSync ping $id has an invalid done value")
        }
        return UpsertPingRequest(
            label = values.getValue("label") ?: error("PowerSync ping $id has no label"),
            done = done,
            updatedAt = Instant.parse(
                values.getValue("updated_at") ?: error("PowerSync ping $id has no updated_at"),
            ),
        )
    }
}
