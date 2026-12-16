package dev.pkolosinski.gyst.server.db

import dev.pkolosinski.gyst.server.db.tables.references.PINGS
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.time.OffsetDateTime

class DatabaseSpec :
    FunSpec({
        beforeEach { TestDatabase.truncate() }

        test("migrated schema round-trips a ping through generated jOOQ code") {
            // given
            val dsl = TestDatabase.dsl
            val now = OffsetDateTime.now()

            // when
            dsl
                .insertInto(PINGS)
                .set(PINGS.ID, "01JZ0000000000000000000000")
                .set(PINGS.LABEL, "hello")
                .set(PINGS.DONE, false)
                .set(PINGS.UPDATED_AT, now)
                .execute()
            val stored = dsl.selectFrom(PINGS).fetchSingle()

            // then
            stored.label shouldBe "hello"
            stored.done shouldBe false
        }

        test("truncate leaves the table empty between specs") {
            // given / when
            val count = TestDatabase.dsl.fetchCount(PINGS)

            // then
            count shouldBe 0
        }
    })
