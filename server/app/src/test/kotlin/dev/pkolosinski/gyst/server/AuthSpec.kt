package dev.pkolosinski.gyst.server

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import dev.pkolosinski.gyst.server.db.TestDatabase
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.math.BigInteger
import java.security.KeyFactory
import java.security.interfaces.RSAPublicKey
import java.security.spec.RSAPublicKeySpec
import java.util.Base64

class AuthSpec :
    FunSpec({
        test("health reports ok") {
            testApplication {
                // given
                application { appModule(TestDatabase.dsl) }

                // when
                val body = client.get("/health").bodyAsText()

                // then
                body shouldBe """{"status":"ok"}"""
            }
        }

        test("issued token verifies against the published JWKS") {
            testApplication {
                // given
                application { appModule(TestDatabase.dsl) }

                // when
                val jwks = Json.parseToJsonElement(
                    client.get("/.well-known/jwks.json").bodyAsText(),
                )
                val tokenResponse = Json.parseToJsonElement(
                    client.get("/api/auth/powersync-token").bodyAsText(),
                )

                // then
                val key = jwks.jsonObject.getValue("keys").jsonArray.single().jsonObject
                key.keys.contains("d") shouldBe false
                val decoder = Base64.getUrlDecoder()
                val publicKey =
                    KeyFactory.getInstance("RSA").generatePublic(
                        RSAPublicKeySpec(
                            BigInteger(1, decoder.decode(key.getValue("n").jsonPrimitive.content)),
                            BigInteger(1, decoder.decode(key.getValue("e").jsonPrimitive.content)),
                        ),
                    ) as RSAPublicKey
                val token = tokenResponse.jsonObject.getValue("token").jsonPrimitive.content
                val verified =
                    JWT
                        .require(Algorithm.RSA256(publicKey, null))
                        .withSubject(LOCAL_USER)
                        .withAudience(POWERSYNC_AUDIENCE)
                        .build()
                        .verify(token)
                verified.keyId shouldBe key.getValue("kid").jsonPrimitive.content
            }
        }
    })
