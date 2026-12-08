package io.github.ammaralghifary.blueprint.defaults

import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.model.SduiIdentifiable
import io.github.ammaralghifary.blueprint.model.UnknownComponent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** @author Ammar Al Ghifary */
class DefaultsNodeIdTest {
    private val blueprint = Blueprint(DefaultSduiRegistry)

    private fun body(fields: String) = blueprint.decodeScreen("""{"body":{$fields}}""").body

    private fun idOf(fields: String) = assertIs<SduiIdentifiable>(body(fields)).id

    @Test
    fun idDecodesAndIsAbsentByDefault() {
        assertEquals("a", idOf(""" "type":"text","text":"x","id":"a" """))
        assertNull(idOf(""" "type":"text","text":"x" """))
        assertNull(idOf(""" "type":"text","text":"x","id":null """))
    }

    @Test
    fun aNonStringIdCostsOnlyTheId() {
        listOf("5", "true", "{}", "[1]").forEach {
            val text = assertIs<SduiText>(body(""" "type":"text","text":"x","id":$it """), it)
            assertNull(text.id, it)
        }
        val bad = assertIs<SduiText>(body(""" "type":"text","text":"x","id":5,"modifier":3 """))
        assertNull(bad.id)
    }

    @Test
    fun unknownComponentsKeepAStringId() {
        assertEquals("u", assertIs<UnknownComponent>(body(""" "type":"nope","id":"u" """)).id)
        assertEquals("t", assertIs<UnknownComponent>(body(""" "type":"text","id":"t" """)).id)
        assertNull(assertIs<UnknownComponent>(body(""" "type":"nope","id":7 """)).id)
    }
}
