package dev.pkolosinski.gyst.server

import arrow.continuations.SuspendApp
import arrow.continuations.ktor.server
import arrow.fx.coroutines.resourceScope
import dev.pkolosinski.gyst.server.db.database
import io.ktor.server.netty.Netty
import kotlinx.coroutines.awaitCancellation
import kotlin.time.Duration.Companion.seconds

fun main() = SuspendApp {
    val config = AppConfig.fromEnv()
    resourceScope {
        val db = database(config.dbUrl, config.dbUser, config.dbPassword)
        // No load balancer in front, so skip the default 30s preWait; the server is released before the pool.
        server(
            Netty,
            port = config.serverPort,
            preWait = 0.seconds,
            grace = 2.seconds,
            timeout = 5.seconds,
        ) {
            appModule(db)
        }
        awaitCancellation()
    }
}
