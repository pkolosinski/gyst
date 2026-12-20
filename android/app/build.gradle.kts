import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.paparazzi)
}

kotlin {
    jvmToolchain(25)
}

android {
    namespace = "dev.pkolosinski.gyst.android"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "dev.pkolosinski.gyst"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "0.1.0"

        buildConfigField(
            "String",
            "SERVER_URL",
            endpointLiteral("SERVER_URL", "GYST_SERVER_PORT", "8081"),
        )
        buildConfigField(
            "String",
            "POWERSYNC_URL",
            endpointLiteral("POWERSYNC_URL", "GYST_POWERSYNC_PORT", "8080"),
        )
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }
}

fun endpointLiteral(
    name: String,
    portVariable: String,
    defaultPort: String,
): String {
    val url = providers.gradleProperty(name)
        .orElse(providers.environmentVariable(name))
        .orElse(
            providers.environmentVariable(portVariable).orElse(defaultPort).map {
                "http://10.0.2.2:$it"
            },
        )
    return "\"${URI.create(url.get()).toASCIIString()}\""
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    testImplementation(libs.kotest.runner.junit5)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
