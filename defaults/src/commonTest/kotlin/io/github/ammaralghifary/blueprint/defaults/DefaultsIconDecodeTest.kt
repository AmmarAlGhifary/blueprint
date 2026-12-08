package io.github.ammaralghifary.blueprint.defaults

import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.model.NavigateAction
import io.github.ammaralghifary.blueprint.model.SduiComponent
import io.github.ammaralghifary.blueprint.model.UnknownComponent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** @author Ammar Al Ghifary */
class DefaultsIconDecodeTest {
    private val blueprint = Blueprint(DefaultSduiRegistry)

    private fun body(json: String): SduiComponent = blueprint.decodeScreen("""{"body":$json}""").body

    @Test
    fun fullPayloadsDecode() {
        assertEquals(
            SduiIcon("star", "Rating", "#FFC107"),
            body("""{"type":"icon","icon":"star","content_description":"Rating","tint":"#FFC107"}"""),
        )
        assertEquals(
            SduiIconButton("share", "Share", NavigateAction("share"), "#000000"),
            body(
                """{"type":"icon_button","icon":"share","content_description":"Share","tint":"#000000",
                    "action":{"type":"navigate","destination":"share"}}""",
            ),
        )
    }

    @Test
    fun minimalAndUnknownNamesDecode() {
        assertEquals(SduiIcon("nope"), body("""{"type":"icon","icon":"nope"}"""))
        assertEquals(SduiIconButton("back", "Back"), body("""{"type":"icon_button","icon":"back","content_description":"Back"}"""))
    }

    @Test
    fun missingRequiredFieldsDegrade() {
        assertTrue(body("""{"type":"icon"}""") is UnknownComponent)
        assertTrue(body("""{"type":"icon_button","icon":"close"}""") is UnknownComponent)
    }

    @Test
    fun everyStockIconBuilds() {
        assertEquals(28, stockIcons.size)
        stockIcons.values.forEach { assertTrue(it.value.root.size > 0) }
    }
}
