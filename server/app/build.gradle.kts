plugins {
    id("gyst.kotlin-jvm")
    alias(libs.plugins.jooq.codegen)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ktor)
}

application {
    mainClass.set("io.ktor.server.netty.EngineMain")
}

dependencies {
    implementation(project(":shared:contract"))

    implementation(libs.arrow.fx.coroutines)

    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.ktor.server.call.logging)
    implementation(libs.ktor.server.config.yaml)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)

    implementation(libs.flyway.core)
    implementation(libs.flyway.database.postgresql)
    implementation(libs.hikaricp)
    implementation(libs.jooq.core)
    implementation(libs.jooq.kotlin)
    runtimeOnly(libs.postgresql)

    implementation(libs.java.jwt)
    implementation(libs.logback.classic)
    implementation(libs.logstash.logback.encoder)

    jooqCodegen(libs.jooq.meta.extensions)

    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.testcontainers.postgresql)
}

val generatedJooq = layout.buildDirectory.dir("generated/source/jooq")

jooq {
    configuration {
        generator {
            name = "org.jooq.codegen.KotlinGenerator"
            database {
                name = "org.jooq.meta.extensions.ddl.DDLDatabase"
                properties {
                    property {
                        key = "scripts"
                        value = "src/main/resources/db/migration/*.sql"
                    }
                    property {
                        key = "sort"
                        value = "flyway"
                    }
                    property {
                        key = "defaultNameCase"
                        value = "lower"
                    }
                }
            }
            target {
                packageName = "dev.pkolosinski.gyst.server.db"
                directory = generatedJooq.get().asFile.path
            }
        }
    }
}

tasks.named("jooqCodegen") {
    inputs.files(fileTree("src/main/resources/db/migration"))
    outputs.dir(generatedJooq)
}

ktlint {
    filter {
        exclude { it.file.path.contains("/build/") }
    }
}

kotlin.sourceSets.main {
    kotlin.srcDir(tasks.named("jooqCodegen"))
}
