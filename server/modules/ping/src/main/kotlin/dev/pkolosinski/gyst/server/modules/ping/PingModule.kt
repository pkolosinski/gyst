package dev.pkolosinski.gyst.server.modules.ping

import dev.pkolosinski.gyst.contract.PingDto
import dev.pkolosinski.gyst.contract.UpsertPingRequest
import dev.pkolosinski.gyst.server.db.tables.references.PINGS
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import io.ktor.server.util.getOrFail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jooq.DSLContext
import org.jooq.impl.DSL
import java.time.ZoneOffset
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant

fun Route.pingModule(db: DSLContext) {
    route("/api/pings") {
        get {
            val pings = withContext(Dispatchers.IO) {
                db
                    .selectFrom(PINGS)
                    .orderBy(PINGS.ID)
                    .fetch {
                        PingDto(
                            it.id!!,
                            it.label!!,
                            it.done!!,
                            it.updatedAt!!.toInstant().toKotlinInstant(),
                        )
                    }
            }
            call.respond(pings)
        }

        put("/{id}") {
            val id = call.parameters.getOrFail("id")
            val request = call.receive<UpsertPingRequest>()
            val updatedAt = request.updatedAt.toJavaInstant().atOffset(ZoneOffset.UTC)
            withContext(Dispatchers.IO) {
                // A stale write (older updatedAt) is skipped, yet still answered 200 so the
                // client's CRUD transaction completes and the winning row syncs back down.
                db
                    .insertInto(PINGS)
                    .set(PINGS.ID, id)
                    .set(PINGS.LABEL, request.label)
                    .set(PINGS.DONE, request.done)
                    .set(PINGS.UPDATED_AT, updatedAt)
                    .onConflict(PINGS.ID)
                    .doUpdate()
                    .set(PINGS.LABEL, request.label)
                    .set(PINGS.DONE, request.done)
                    .set(PINGS.UPDATED_AT, updatedAt)
                    .where(PINGS.UPDATED_AT.le(DSL.excluded(PINGS.UPDATED_AT)))
                    .execute()
            }
            call.respond(HttpStatusCode.OK)
        }

        delete("/{id}") {
            val id = call.parameters.getOrFail("id")
            withContext(Dispatchers.IO) { db.deleteFrom(PINGS).where(PINGS.ID.eq(id)).execute() }
            call.respond(HttpStatusCode.OK)
        }
    }
}
