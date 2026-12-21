plugins {
    id("gyst.kotlin-jvm")
}

dependencies {
    testImplementation(project(":shared:contract"))
    testImplementation(project(":sync-client"))
    testImplementation(libs.ktor.client.okhttp)
    testImplementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.serialization.json)
    testImplementation(libs.ulid.creator)
}

tasks.test {
    val runSyncTest = providers.gradleProperty("gystSyncTest").isPresent
    onlyIf("requires a running stack; use just e2e") { runSyncTest }
    outputs.upToDateWhen { false }
}
