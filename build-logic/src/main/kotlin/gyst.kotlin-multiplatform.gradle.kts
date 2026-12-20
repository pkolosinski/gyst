import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jlleitschuh.gradle.ktlint")
}

group = "dev.pkolosinski.gyst"

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

kotlin {
    jvmToolchain(25)
    jvm()
    android {
        compileSdk {
            version =
                release(libs.findVersion("android-compileSdk").get().requiredVersion.toInt()) {
                    minorApiLevel =
                        libs.findVersion("android-compileSdkMinor").get().requiredVersion.toInt()
                }
        }
        minSdk = libs.findVersion("android-minSdk").get().requiredVersion.toInt()
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }
    sourceSets.jvmTest.dependencies {
        implementation(libs.findLibrary("kotest-runner-junit5").get())
        implementation(libs.findLibrary("kotest-assertions-core").get())
    }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
