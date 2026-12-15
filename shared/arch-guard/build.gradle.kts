plugins {
    id("gyst.kotlin-jvm")
}

dependencies {
    testImplementation(libs.konsist)
}

tasks.test {
    inputs
        .files(
            layout.settingsDirectory.asFileTree.matching {
                include("**/src/**/*.kt")
                exclude("**/build/**", "build-logic/**", "node_modules/**", "web/**")
            },
        ).withPathSensitivity(PathSensitivity.RELATIVE)
}
