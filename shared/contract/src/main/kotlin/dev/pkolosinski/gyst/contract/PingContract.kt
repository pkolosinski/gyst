package dev.pkolosinski.gyst.contract

import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
data class PingDto(
    val id: String,
    val label: String,
    val done: Boolean,
    val updatedAt: Instant,
)

@Serializable
data class UpsertPingRequest(
    val label: String,
    val done: Boolean,
    val updatedAt: Instant,
)
