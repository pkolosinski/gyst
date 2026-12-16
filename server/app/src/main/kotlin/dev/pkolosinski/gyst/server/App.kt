package dev.pkolosinski.gyst.server

import dev.pkolosinski.gyst.contract.HealthResponse
import dev.pkolosinski.gyst.server.modules.ping.pingModule
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import org.jooq.DSLContext

fun Application.appModule(db: DSLContext) {
    install(ContentNegotiation) { json() }
    install(CallLogging)
    routing {
        get("/health") { call.respond(HealthResponse("ok")) }
        authRoutes(PowerSyncTokenIssuer())
        pingModule(db)
    }
}
