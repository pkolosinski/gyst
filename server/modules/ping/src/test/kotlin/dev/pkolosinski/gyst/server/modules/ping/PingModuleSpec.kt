package dev.pkolosinski.gyst.server.modules.ping

import dev.pkolosinski.gyst.contract.PingDto
import dev.pkolosinski.gyst.contract.UpsertPingRequest
import dev.pkolosinski.gyst.server.db.TestDatabase
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.time.Instant

private const val ID = "01JZ0000000000000000000000"
private val t1 = Instant.parse("2026-12-16T10:00:00Z")
private val t2 = Instant.parse("2026-12-16T10:00:05Z")

private fun pingApp(block: suspend ApplicationTestBuilder.(HttpClient) -> Unit) = testApplication {
    application {
        install(ContentNegotiation) { json() }
        routing { pingModule(TestDatabase.dsl) }
    }
    block(client)
}

private suspend fun HttpClient.upsert(
    label: String,
    done: Boolean,
    at: Instant,
) = put("/api/pings/$ID") {
    contentType(ContentType.Application.Json)
    setBody(Json.encodeToString(UpsertPingRequest(label, done, at)))
}

private suspend fun HttpClient.pings(): List<PingDto> =
    Json.decodeFromString(ListSerializer(PingDto.serializer()), get("/api/pings").bodyAsText())

class PingModuleSpec :
    FunSpec({
        beforeEach { TestDatabase.truncate() }

        test("created ping is listed") {
            pingApp { client ->
                // given / when
                val status = client.upsert("water plants", false, t1).status
                val pings = client.pings()

                // then
                status shouldBe HttpStatusCode.OK
                pings shouldBe listOf(PingDto(ID, "water plants", false, t1))
            }
        }

        test("newer write toggles the ping") {
            pingApp { client ->
                // given
                client.upsert("water plants", false, t1)

                // when
                client.upsert("water plants", true, t2)

                // then
                client.pings() shouldBe
                    listOf(PingDto(ID, "water plants", true, t2))
            }
        }

        test("repeating the same write is idempotent") {
            pingApp { client ->
                // given
                client.upsert("water plants", true, t1)

                // when
                val status = client.upsert("water plants", true, t1).status

                // then
                status shouldBe HttpStatusCode.OK
                client.pings() shouldBe
                    listOf(PingDto(ID, "water plants", true, t1))
            }
        }

        test("stale write is ignored but still answered 200") {
            pingApp { client ->
                // given
                client.upsert("newer", true, t2)

                // when
                val status = client.upsert("older", false, t1).status

                // then
                status shouldBe HttpStatusCode.OK
                client.pings() shouldBe
                    listOf(PingDto(ID, "newer", true, t2))
            }
        }

        test("deleted ping disappears and deleting again is fine") {
            pingApp { client ->
                // given
                client.upsert("water plants", false, t1)

                // when
                val first = client.delete("/api/pings/$ID").status
                val second = client.delete("/api/pings/$ID").status

                // then
                first shouldBe HttpStatusCode.OK
                second shouldBe HttpStatusCode.OK
                client.pings() shouldBe emptyList()
            }
        }
    })
