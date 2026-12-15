package dev.pkolosinski.gyst.archguard

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.provider.modifier.KoVisibilityModifierProvider
import com.lemonappdev.konsist.api.verify.assertFalse
import com.lemonappdev.konsist.api.verify.assertTrue
import io.kotest.core.spec.style.FunSpec

class ArchitectureSpec : FunSpec({
    test("every *Spec class extends Kotest FunSpec") {
        Konsist
            .scopeFromTest()
            .classes()
            .filter { it.name.endsWith("Spec") }
            .assertTrue(
                strict = true,
                additionalMessage = "Extend io.kotest.core.spec.style.FunSpec in every *Spec " +
                    "class instead of JUnit or other Kotest spec styles.",
            ) {
                it.hasParentOf(FunSpec::class)
            }
    }

    test("declarations outside capability root package are internal") {
        val nonRootFiles =
            Konsist
                .scopeFromProduction()
                .files
                .mapNotNull { file ->
                    val cap = capabilityLocation(file) ?: return@mapNotNull null
                    file.takeIf { it.packagee?.name != cap.rootPackage }
                }

        nonRootFiles
            .flatMap { it.declarations(includeNested = false, includeLocal = false) }
            .filterIsInstance<KoVisibilityModifierProvider>()
            .assertTrue(
                additionalMessage = "Mark declarations outside " +
                    "dev.pkolosinski.gyst.<app>.modules.<cap> as internal, or move the public " +
                    "entry point into the root package.",
            ) {
                it.hasInternalModifier || it.hasPrivateModifier
            }
    }

    test("capability modules never depend on other capability modules") {
        val capabilityImport =
            Regex("""^dev\.pkolosinski\.gyst\.(server|android)\.modules\.([a-z0-9_]+)(\.|$)""")

        Konsist
            .scopeFromProject()
            .files
            .filter { capabilityLocation(it) != null }
            .assertFalse(
                additionalMessage = "Remove imports from other capability modules; share wire " +
                    "types via :shared:contract and wire modules together only in the app shell.",
            ) { file ->
                val own = capabilityLocation(file) ?: return@assertFalse false
                file.imports.any { imp ->
                    val match = capabilityImport.find(imp.name) ?: return@any false
                    val targetApp = match.groupValues[1]
                    val targetCap = match.groupValues[2]
                    targetApp != own.app || targetCap != own.packageSegment
                }
            }
    }

    test(":shared container module has no own sources") {
        Konsist
            .scopeFromModule(":shared")
            .files
            .assertFalse(
                additionalMessage = "Move sources from shared/src into a submodule under " +
                    "shared/<submodule>/src; :shared is a container only.",
            ) { true }
    }
})

private data class CapabilityLocation(
    val app: String,
    val packageSegment: String,
) {
    val rootPackage: String = "dev.pkolosinski.gyst.$app.modules.$packageSegment"
}

private val capabilityPathRegex = Regex("""/(server|android)/modules/([^/]+)/src/""")

private fun capabilityLocation(file: KoFileDeclaration): CapabilityLocation? {
    val normalized = file.path.replace('\\', '/')
    val match = capabilityPathRegex.find(normalized) ?: return null
    val app = match.groupValues[1]
    val moduleDir = match.groupValues[2]
    return CapabilityLocation(
        app = app,
        packageSegment = moduleDir.lowercase().replace("-", ""),
    )
}
