plugins {
    `kotlin-dsl`
}

fun pluginDep(plugin: Provider<PluginDependency>): Provider<String> =
    plugin.map { "${it.pluginId}:${it.pluginId}.gradle.plugin:${it.version}" }

dependencies {
    implementation(pluginDep(libs.plugins.kotlin.jvm))
    implementation(pluginDep(libs.plugins.ktlint))
    implementation(pluginDep(libs.plugins.android.kotlin.multiplatform.library))
}
