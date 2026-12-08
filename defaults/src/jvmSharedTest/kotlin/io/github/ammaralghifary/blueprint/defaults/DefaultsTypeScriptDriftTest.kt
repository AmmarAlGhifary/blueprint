package io.github.ammaralghifary.blueprint.defaults

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Reads `blueprint.d.ts` as text. It checks type names and two enums, not every field.
 *
 * @author Ammar Al Ghifary
 */
class DefaultsTypeScriptDriftTest {
    // Unit tests run with the module directory as the working directory.
    private val dts = File("../docs/schema/blueprint.d.ts").readText()
        .replace(Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL), "")

    private val schemaDefs = Json.parseToJsonElement(File("../docs/schema/blueprint.schema.json").readText())
        .jsonObject["\$defs"]!!.jsonObject

    private fun source(name: String) =
        File("src/commonMain/kotlin/io/github/ammaralghifary/blueprint/defaults/$name").readText()

    @Test
    fun theComponentUnionListsExactlyTheRegisteredTypes() {
        val union = dts.substringAfter("export type BlueprintComponent<").substringBefore(";").substringAfterLast('=')
        val types = union.split('|').map { it.trim().substringBefore('<') }
            .filter { it.length > 1 } // drops the leading blank and the custom type parameter C
            .map { name ->
                val body = dts.substringAfter("interface $name", "").substringAfter("{")
                checkNotNull(Regex("""\btype: "([^"]+)";""").find(body)) { "no interface or type literal for $name" }.groupValues[1]
            }
        assertEquals(DefaultSduiRegistry.componentTypes.sorted(), types.sorted())
    }

    @Test
    fun buttonVariantValuesMatch() {
        val branches = source("Interactive.kt").substringAfter("when (c.variant) {").substringBefore("else ->")
        val inCode = Regex(""""(\w+)" ->""").findAll(branches).map { it.groupValues[1] }.toSet() + "filled"
        assertEnum(inCode, "ButtonComponent", "variant", "Button")
    }

    @Test
    fun listOrientationValuesMatch() {
        val inCode = Regex("""c\.orientation == "(\w+)"""").findAll(source("Layout.kt")).map { it.groupValues[1] }.toSet() + "vertical"
        assertEnum(inCode, "ListComponent", "orientation", "List")
    }

    private fun assertEnum(inCode: Set<String>, tsInterface: String, field: String, definition: String) {
        val declared = dts.substringAfter("interface $tsInterface").substringAfter("$field?:").substringBefore(";")
        val inDts = Regex(""""(\w+)"""").findAll(declared).map { it.groupValues[1] }.toSet()
        val inSchema = schemaDefs[definition]!!.jsonObject["properties"]!!.jsonObject[field]!!.jsonObject["enum"]!!.jsonArray
            .map { it.jsonPrimitive.content }.toSet()
        assertEquals("$field: d.ts vs code", inCode, inDts)
        assertEquals("$field: schema vs code", inCode, inSchema)
    }
}
