package io.github.ammaralghifary.blueprint.actions

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/** @author Ammar Al Ghifary */
class ActionsTypeScriptDriftTest {
    // The registry does not expose its action types, so the registrations are read from the sources.
    // Unit tests run with the module directory as the working directory.
    private val registered: List<String> = listOf(
        "src/commonMain/kotlin/io/github/ammaralghifary/blueprint/actions/Actions.kt",
        "../defaults/src/commonMain/kotlin/io/github/ammaralghifary/blueprint/defaults/DefaultSduiRegistry.kt",
    ).flatMap { path ->
        Regex("""\baction<\w+>\("(\w+)"\)""").findAll(File(path).readText()).map { it.groupValues[1] }.toList()
    }.sorted()

    @Test
    fun theTypeScriptUnionListsExactlyTheRegisteredActions() {
        val dts = File("../docs/schema/blueprint.d.ts").readText()
            .replace(Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL), "")
        val union = dts.substringAfter("export type BlueprintAction<").substringBefore(";").substringAfterLast('=')
        val types = union.split('|').map { it.trim() }
            .filter { it.length > 1 } // drops the leading blank and the custom type parameter A
            .map { name ->
                val body = dts.substringAfter("interface $name", "").substringAfter("{")
                checkNotNull(Regex("""\btype: "([^"]+)";""").find(body)) { "no interface or type literal for $name" }.groupValues[1]
            }
        assertEquals(registered, types.sorted())
    }

    @Test
    fun theSchemaDispatchesExactlyTheRegisteredActions() {
        val schema = Json.parseToJsonElement(File("../docs/schema/blueprint.schema.json").readText()).jsonObject
        val types = schema["\$defs"]!!.jsonObject["Action"]!!.jsonObject["allOf"]!!.jsonArray.map { rule ->
            rule.jsonObject["if"]!!.jsonObject["properties"]!!.jsonObject["type"]!!.jsonObject["const"]!!.jsonPrimitive.content
        }
        assertEquals(registered, types.sorted())
    }
}
