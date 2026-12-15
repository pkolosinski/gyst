package dev.pkolosinski.gyst.server

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import dev.pkolosinski.gyst.contract.PowerSyncTokenResponse
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.util.Base64
import java.util.Date
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

const val POWERSYNC_AUDIENCE = "powersync"
const val LOCAL_USER = "local-user"

// The key is regenerated on every start; PowerSync re-reads the JWKS and clients refetch tokens.
class PowerSyncTokenIssuer(
    private val ttl: Duration = 15.minutes,
    private val clock: Clock = Clock.System,
) {
    private val keyId = UUID.randomUUID().toString()
    private val publicKey: RSAPublicKey
    private val algorithm: Algorithm

    init {
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        publicKey = pair.public as RSAPublicKey
        algorithm = Algorithm.RSA256(publicKey, pair.private as RSAPrivateKey)
    }

    fun jwks(): JsonObject =
        buildJsonObject {
            put(
                "keys",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("kty", "RSA")
                            put("use", "sig")
                            put("alg", "RS256")
                            put("kid", keyId)
                            put("n", publicKey.modulus.toBase64Url())
                            put("e", publicKey.publicExponent.toBase64Url())
                        },
                    )
                },
            )
        }

    fun issue(): PowerSyncTokenResponse {
        val issuedAt = clock.now()
        val expiresAt = issuedAt + ttl
        val token =
            JWT
                .create()
                .withKeyId(keyId)
                .withSubject(LOCAL_USER)
                .withAudience(POWERSYNC_AUDIENCE)
                .withIssuedAt(Date(issuedAt.toEpochMilliseconds()))
                .withExpiresAt(Date(expiresAt.toEpochMilliseconds()))
                .sign(algorithm)
        return PowerSyncTokenResponse(token = token, expiresAt = expiresAt)
    }
}

private fun BigInteger.toBase64Url(): String {
    val unsigned = toByteArray().dropWhile { it == 0.toByte() }.toByteArray()
    return Base64.getUrlEncoder().withoutPadding().encodeToString(unsigned)
}

fun Route.authRoutes(issuer: PowerSyncTokenIssuer) {
    get("/.well-known/jwks.json") { call.respond(issuer.jwks()) }
    get("/api/auth/powersync-token") { call.respond(issuer.issue()) }
}
