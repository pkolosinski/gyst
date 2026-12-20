package dev.pkolosinski.gyst.android

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.TestName
import io.kotest.core.spec.style.FunSpec

class GystAppSpec : FunSpec({
    test("renders the app shell") {
        val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)
        paparazzi.setup(TestName("dev.pkolosinski.gyst.android", "GystAppSpec", "appShell"))
        try {
            paparazzi.snapshot { GystApp() }
        } finally {
            paparazzi.teardown()
        }
    }
})
