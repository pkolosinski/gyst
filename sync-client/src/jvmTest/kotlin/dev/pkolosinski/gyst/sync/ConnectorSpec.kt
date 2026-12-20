package dev.pkolosinski.gyst.sync

import com.powersync.PowerSyncDatabase
import com.powersync.inMemory
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.ServerResponseException
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.coroutineScope

private const val SERVER_URL = "http://server.test"
private const val POWERSYNC_URL = "http://powersync.test"
private const val PING_ID = "01JZ8K3M4N5P6Q7R8S9T0V1W2X"
private const val CREATED_AT = "2026-12-15T10:15:30Z"
private const val TOGGLED_AT = "2026-12-15T10:15:31Z"

class ConnectorSpec : FunSpec({
    test("fetches the backend token for the configured PowerSync endpoint") {
        HttpClient(
            MockEngine { request ->
                request.method shouldBe HttpMethod.Get
                request.url.toString() shouldBe "$SERVER_URL/api/auth/powersync-token"
                respond("""{"token":"test-token","expiresAt":"$CREATED_AT"}""")
            },
        ).use { http ->
            val credentials =
                GystBackendConnector(http, "$SERVER_URL/", "$POWERSYNC_URL/").fetchCredentials()

            credentials.endpoint shouldBe POWERSYNC_URL
            credentials.token shouldBe "test-token"
        }
    }

    test(
        "uploads queued inserts, partial updates and deletes in order using each queued snapshot",
    ) {
        val requests = mutableListOf<Pair<HttpMethod, String?>>()
        HttpClient(
            MockEngine { request ->
                request.url.toString() shouldBe "$SERVER_URL/api/pings/$PING_ID"
                val body = request.body as? TextContent
                if (request.method == HttpMethod.Put) {
                    body?.contentType shouldBe ContentType.Application.Json
                }
                requests += request.method to body?.text
                respond("")
            },
        ).use { http ->
            withDatabase { db ->
                val connector = GystBackendConnector(http, SERVER_URL, POWERSYNC_URL)
                db.execute(
                    "INSERT INTO pings (id, label, done, updated_at) VALUES (?, ?, ?, ?)",
                    listOf(PING_ID, "water plants", 0, CREATED_AT),
                )
                db.execute(
                    "UPDATE pings SET done = 1, updated_at = ? WHERE id = ?",
                    listOf(TOGGLED_AT, PING_ID),
                )
                db.execute("DELETE FROM pings WHERE id = ?", listOf(PING_ID))

                repeat(4) { connector.uploadData(db) }

                requests shouldBe listOf(
                    HttpMethod.Put to
                        """{"label":"water plants","done":false,"updatedAt":"$CREATED_AT"}""",
                    HttpMethod.Put to
                        """{"label":"water plants","done":true,"updatedAt":"$TOGGLED_AT"}""",
                    HttpMethod.Delete to null,
                )
                db.getNextCrudTransaction() shouldBe null
            }
        }
    }

    test("keeps the entire transaction queued if any request fails and completes it after retry") {
        val methods = mutableListOf<HttpMethod>()
        var failDelete = true
        HttpClient(
            MockEngine { request ->
                methods += request.method
                val status = if (failDelete && request.method == HttpMethod.Delete) {
                    HttpStatusCode.ServiceUnavailable
                } else {
                    HttpStatusCode.OK
                }
                respond("", status)
            },
        ).use { http ->
            withDatabase { db ->
                val connector = GystBackendConnector(http, SERVER_URL, POWERSYNC_URL)
                db.writeTransaction { tx ->
                    tx.execute(
                        "INSERT INTO pings (id, label, done, updated_at) VALUES (?, ?, ?, ?)",
                        listOf(PING_ID, "water plants", 0, CREATED_AT),
                    )
                    tx.execute("DELETE FROM pings WHERE id = ?", listOf(PING_ID))
                }

                shouldThrow<ServerResponseException> { connector.uploadData(db) }
                db.getNextCrudTransaction()?.crud?.size shouldBe 2

                failDelete = false
                connector.uploadData(db)

                methods shouldBe
                    listOf(HttpMethod.Put, HttpMethod.Delete, HttpMethod.Put, HttpMethod.Delete)
                db.getNextCrudTransaction() shouldBe null
            }
        }
    }
})

private suspend fun withDatabase(block: suspend (PowerSyncDatabase) -> Unit) = coroutineScope {
    val db = PowerSyncDatabase.inMemory(AppSchema, this)
    try {
        block(db)
    } finally {
        db.close()
    }
}
