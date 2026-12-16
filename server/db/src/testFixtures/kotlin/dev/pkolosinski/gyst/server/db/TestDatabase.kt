package dev.pkolosinski.gyst.server.db

import org.jooq.DSLContext
import org.jooq.SQLDialect
import org.jooq.impl.DSL
import org.testcontainers.postgresql.PostgreSQLContainer

object TestDatabase {
    private val container = PostgreSQLContainer("postgres:18.7").apply { start() }

    // Lives for the whole JVM; Testcontainers' Ryuk reaps the container on exit.
    val dsl: DSLContext by lazy {
        val dataSource = pool(container.jdbcUrl, container.username, container.password)
        migrate(dataSource)
        DSL.using(dataSource, SQLDialect.POSTGRES)
    }

    fun truncate() {
        dsl.execute("TRUNCATE pings CASCADE")
    }
}
