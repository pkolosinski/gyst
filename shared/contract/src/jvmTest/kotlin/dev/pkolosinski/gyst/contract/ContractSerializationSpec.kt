package dev.pkolosinski.gyst.contract

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.time.Instant

class ContractSerializationSpec :
    FunSpec({
        val at = Instant.parse("2026-12-15T10:15:30Z")

        test("PingDto round-trips with ISO-8601 timestamp") {
            // given
            val ping =
                PingDto(
                    id = "01JZ8K3M4N5P6Q7R8S9T0V1W2X",
                    label = "water plants",
                    done = true,
                    updatedAt = at,
                )

            // when
            val encoded = Json.encodeToString(ping)

            // then
            encoded shouldBe
                """{"id":"01JZ8K3M4N5P6Q7R8S9T0V1W2X","label":"water plants","done":true,""" +
                """"updatedAt":"2026-12-15T10:15:30Z"}"""
            Json.decodeFromString<PingDto>(encoded) shouldBe ping
        }

        test("UpsertPingRequest round-trips") {
            // given
            val request = UpsertPingRequest(label = "call mum", done = false, updatedAt = at)

            // when
            val decoded = Json.decodeFromString<UpsertPingRequest>(Json.encodeToString(request))

            // then
            decoded shouldBe request
        }

        test("PowerSyncTokenResponse round-trips") {
            // given
            val response = PowerSyncTokenResponse(token = "a.b.c", expiresAt = at)

            // when
            val encoded = Json.encodeToString(response)
            val decoded = Json.decodeFromString<PowerSyncTokenResponse>(encoded)

            // then
            decoded shouldBe response
        }
    })
