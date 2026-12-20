plugins {
    id("gyst.kotlin-multiplatform")
}

kotlin {
    android {
        namespace = "dev.pkolosinski.gyst.sync"
    }

    sourceSets {
        commonMain.dependencies {
            api(libs.powersync.core)
            api(libs.ktor.client.core)
            implementation(project(":shared:contract"))
            implementation(libs.kotlinx.serialization.json)
        }
        jvmTest.dependencies {
            implementation(libs.ktor.client.mock)
            implementation(libs.kotlinx.coroutines.core)
        }
    }
}
