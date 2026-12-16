package dev.pkolosinski.gyst.server.db

import arrow.fx.coroutines.ResourceScope
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.flywaydb.core.Flyway
import org.jooq.DSLContext
import org.jooq.SQLDialect
import org.jooq.impl.DSL

fun pool(
    url: String,
    user: String,
    password: String,
): HikariDataSource = HikariDataSource(
    HikariConfig().apply {
        jdbcUrl = url
        username = user
        this.password = password
    },
)

fun migrate(dataSource: HikariDataSource) {
    Flyway.configure().dataSource(dataSource).load().migrate()
}

suspend fun ResourceScope.database(
    url: String,
    user: String,
    password: String,
): DSLContext {
    val dataSource = install(
        acquire = { withContext(Dispatchers.IO) { pool(url, user, password) } },
        release = { ds, _ -> withContext(Dispatchers.IO) { ds.close() } },
    )
    withContext(Dispatchers.IO) { migrate(dataSource) }
    return DSL.using(dataSource, SQLDialect.POSTGRES)
}
