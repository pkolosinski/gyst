plugins {
    id("gyst.kotlin-jvm")
    alias(libs.plugins.ktor)
}

application {
    mainClass.set("dev.pkolosinski.gyst.server.MainKt")
}

dependencies {
    implementation(project(":shared:contract"))
    implementation(project(":server:db"))
    implementation(libs.arrow.fx.coroutines)
    implementation(libs.arrow.suspendapp)
    implementation(libs.arrow.suspendapp.ktor)
    implementation(project(":server:modules:ping"))

    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.ktor.server.call.logging)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)

    implementation(libs.java.jwt)
    implementation(libs.logback.classic)
    implementation(libs.logstash.logback.encoder)

    testImplementation(testFixtures(project(":server:db")))
    testImplementation(libs.ktor.server.test.host)
}
