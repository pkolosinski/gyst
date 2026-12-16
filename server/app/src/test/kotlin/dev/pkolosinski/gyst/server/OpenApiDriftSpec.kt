package dev.pkolosinski.gyst.server

import dev.pkolosinski.gyst.server.db.TestDatabase
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.ktor.server.application.pluginOrNull
import io.ktor.server.routing.RoutingNode
import io.ktor.server.routing.RoutingRoot
import io.ktor.server.testing.testApplication
import java.io.File

private val pathLine = Regex("""^  (/\S*):$""")
private val methodLine = Regex("""^    (get|put|post|delete|patch|head|options):$""")
private val methodSuffix = Regex("""^(.*?)/?\(method:(\w+)\)$""")

// A line scan keeps the check dependency-free; it relies on the two/four-space layout of the `paths` block.
private fun openApiOperations(): Set<String> {
    val lines = File("../../contracts/openapi.yaml").readLines()
    val paths = lines.dropWhile { it != "paths:" }.drop(1).takeWhile {
        it.isEmpty() ||
            it.startsWith(" ")
    }
    var path = ""
    return buildSet {
        for (line in paths) {
            pathLine.matchEntire(line)?.let { path = it.groupValues[1] }
            methodLine.matchEntire(line)?.let { add("${it.groupValues[1].uppercase()} $path") }
        }
    }
}

private fun RoutingNode.operations(): List<String> = if (children.isEmpty()) {
    methodSuffix.find(toString())?.let {
        listOf("${it.groupValues[2]} ${it.groupValues[1]}")
    }.orEmpty()
} else {
    children.flatMap { it.operations() }
}

class OpenApiDriftSpec :
    FunSpec({
        test("registered Ktor routes match contracts/openapi.yaml") {
            testApplication {
                // given
                application { appModule(TestDatabase.dsl) }
                startApplication()

                // when
                val registered = application.pluginOrNull(
                    RoutingRoot,
                )?.operations().orEmpty().toSet()

                // then
                registered shouldBe openApiOperations()
            }
        }
    })
