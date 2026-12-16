plugins {
    id("gyst.kotlin-jvm")
}

dependencies {
    implementation(project(":shared:contract"))
    implementation(project(":server:db"))

    implementation(libs.ktor.server.core)

    testImplementation(testFixtures(project(":server:db")))
    testImplementation(libs.ktor.serialization.kotlinx.json)
    testImplementation(libs.ktor.server.content.negotiation)
    testImplementation(libs.ktor.server.test.host)
}
