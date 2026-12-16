package dev.pkolosinski.gyst.server

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class AppConfigSpec :
    FunSpec({
        test("defaults apply when no env is set") {
            // given / when
            val config = AppConfig.fromEnv(emptyMap())

            // then
            config.serverPort shouldBe 8081
            config.dbUrl shouldBe "jdbc:postgresql://localhost:5432/gyst"
        }

        test("env overrides ports and database name") {
            // given
            val env = mapOf(
                "GYST_SERVER_PORT" to "9001",
                "GYST_PG_PORT" to "6543",
                "GYST_PG_DB" to "other",
            )

            // when
            val config = AppConfig.fromEnv(env)

            // then
            config.serverPort shouldBe 9001
            config.dbUrl shouldBe "jdbc:postgresql://localhost:6543/other"
        }
    })
