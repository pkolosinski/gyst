plugins {
    id("gyst.kotlin-jvm")
    `java-test-fixtures`
    alias(libs.plugins.jooq.codegen)
}

dependencies {
    api(libs.hikaricp)
    api(libs.jooq.core)
    implementation(libs.arrow.fx.coroutines)
    implementation(libs.flyway.core)
    implementation(libs.flyway.database.postgresql)
    runtimeOnly(libs.postgresql)

    jooqCodegen(libs.jooq.meta.extensions)

    testFixturesApi(libs.jooq.core)
    testFixturesApi(libs.testcontainers.postgresql)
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
