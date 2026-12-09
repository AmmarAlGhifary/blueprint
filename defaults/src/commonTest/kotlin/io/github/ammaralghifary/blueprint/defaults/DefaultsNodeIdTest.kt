package io.github.ammaralghifary.blueprint.defaults

import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.model.DecodeError
import io.github.ammaralghifary.blueprint.model.DecodeErrorKind
import io.github.ammaralghifary.blueprint.model.SduiIdentifiable
import io.github.ammaralghifary.blueprint.model.UnknownComponent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlinx.serialization.json.Json

/** @author Ammar Al Ghifary */
class DefaultsNodeIdTest {
    private val errors = mutableListOf<DecodeError>()
    private val blueprint = Blueprint(DefaultSduiRegistry, onDecodeError = { errors += it })

    private fun body(fields: String) = blueprint.decodeScreen("""{"body":{$fields}}""").body

    private fun idOf(fields: String) = assertIs<SduiIdentifiable>(body(fields)).id

    @Test
    fun idDecodesAndIsAbsentByDefault() {
        assertEquals("a", idOf(""" "type":"text","text":"x","id":"a" """))
        assertNull(idOf(""" "type":"text","text":"x" """))
        assertNull(idOf(""" "type":"text","text":"x","id":null """))
    }

    @Test
    fun aNonStringOrBlankIdCostsOnlyTheIdAndIsReportedOnce() {
        listOf("5", "true", "{}", "[1]", "\"\"", "\"  \"").forEach {
            errors.clear()
            val text = assertIs<SduiText>(body(""" "type":"text","text":"x","id":$it """), it)
            assertNull(text.id, it)
            val error = errors.single()
            assertEquals(DecodeErrorKind.FieldIgnored, error.kind, it)
            assertEquals("Ignored 'id': expected a non-blank string", error.message, it)
            assertEquals(Json.parseToJsonElement(it), error.raw?.get("id"), it)
        }
    }

    @Test
    fun aBadIdAndABadModifierAreBothReported() {
        assertNull(assertIs<SduiText>(body(""" "type":"text","text":"x","id":5,"modifier":3 """)).id)
        assertEquals(listOf(DecodeErrorKind.ModifierIgnored, DecodeErrorKind.FieldIgnored), errors.map { it.kind })
    }

    @Test
    fun aNodeThatDegradesKeepsItsRawId() {
        val unknown = assertIs<UnknownComponent>(body(""" "type":"text","id":5 """))
        assertEquals(Json.parseToJsonElement("5"), unknown.raw["id"])
        assertNull(unknown.id)
        assertNull(assertIs<UnknownComponent>(body(""" "type":"nope","id":" " """)).id)
    }

    @Test
    fun unknownComponentsKeepAStringId() {
        assertEquals("u", assertIs<UnknownComponent>(body(""" "type":"nope","id":"u" """)).id)
        assertEquals("t", assertIs<UnknownComponent>(body(""" "type":"text","id":"t" """)).id)
        assertNull(assertIs<UnknownComponent>(body(""" "type":"nope","id":7 """)).id)
    }
}
