@file:Suppress("ktlint:standard:filename")

package dev.pkolosinski.gyst.contract

import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
data class PowerSyncTokenResponse(
    val token: String,
    val expiresAt: Instant,
)
