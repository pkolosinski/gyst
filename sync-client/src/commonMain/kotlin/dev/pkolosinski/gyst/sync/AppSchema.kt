package dev.pkolosinski.gyst.sync

import com.powersync.db.schema.Column
import com.powersync.db.schema.Schema
import com.powersync.db.schema.Table
import com.powersync.db.schema.TableOptions
import com.powersync.db.schema.TrackPreviousValuesOptions

internal const val PINGS_TABLE = "pings"

val AppSchema = Schema(
    Table(
        name = PINGS_TABLE,
        columns = listOf(Column.text("label"), Column.integer("done"), Column.text("updated_at")),
        options = TableOptions(
            // PATCH entries only include changed columns; the API takes a full row.
            trackPreviousValues = TrackPreviousValuesOptions(),
            ignoreEmptyUpdates = true,
        ),
    ),
)
