@file:Suppress("ktlint:standard:filename")

package dev.pkolosinski.gyst.contract

import kotlinx.serialization.Serializable

@Serializable
data class HealthResponse(
    val status: String,
)
