package dev.pkolosinski.gyst.android.modules.ping

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.TestName
import io.kotest.core.spec.style.FunSpec

class PingScreenSpec : FunSpec({
    val syncedPings = listOf(
        Ping("2", "Check the mail", false),
        Ping("1", "Water the plants", true),
    )

    test("renders a synced list") {
        snapshot("synced", syncedPings, PingSync.Synced)
    }

    test("renders an offline list with unsynced changes") {
        snapshot(
            "offline",
            listOf(Ping("3", "Pack a lunch", false)) + syncedPings,
            PingSync.OfflinePending,
        )
    }
})

private fun snapshot(
    name: String,
    pings: List<Ping>,
    sync: PingSync,
) {
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)
    paparazzi.setup(TestName("dev.pkolosinski.gyst.android.modules.ping", "PingScreenSpec", name))
    try {
        paparazzi.snapshot {
            MaterialTheme {
                Surface { PingContent(Result.success(pings), sync) }
            }
        }
    } finally {
        paparazzi.teardown()
    }
}
