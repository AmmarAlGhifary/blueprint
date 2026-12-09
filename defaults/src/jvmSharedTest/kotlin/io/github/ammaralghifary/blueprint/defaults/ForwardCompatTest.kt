package io.github.ammaralghifary.blueprint.defaults

import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.model.DecodeError
import io.github.ammaralghifary.blueprint.model.SduiScreen
import io.github.ammaralghifary.blueprint.model.UnknownAction
import io.github.ammaralghifary.blueprint.model.UnknownComponent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What an app on this release does with a payload from a newer server. These must hold in every release,
 * so they use names that will never become real. See [PendingChangesIn070Test] for the rest.
 *
 * @author Ammar Al Ghifary
 */
class ForwardCompatTest {
    private val errors = mutableListOf<DecodeError>()
    private val blueprint = Blueprint(DefaultSduiRegistry, onDecodeError = { errors += it })

    private fun decode(json: String): SduiScreen = blueprint.decodeScreen(json)

    @Test
    fun unknownFieldsOnARegisteredNodeAreDroppedAndTheNodeIsKept() {
        val screen = decode(
            """{"body":{"type":"text","text":"hi","x_future":{"a":[1]},"modifier":{"x_future":true,"corner_radius":4}}}""",
        )
        val text = screen.body as SduiText
        assertEquals("hi", text.text)
        assertEquals(4, text.modifier?.cornerRadius)
        assertEquals(emptyList<DecodeError>(), errors)
    }

    @Test
    fun anUnknownRootKeyIsIgnoredAndTheBodyIsIntact() {
        val screen = decode("""{"screen_id":"s","x_future_bar":{"type":"x_future"},"body":{"type":"text","text":"hi"}}""")
        assertEquals("s", screen.id)
        assertEquals("hi", (screen.body as SduiText).text)
        assertEquals(emptyList<DecodeError>(), errors)
    }

    @Test
    fun anUnknownComponentTypeDegradesAloneAndKeepsItsSiblings() {
        val screen = decode(
            """{"body":{"type":"column","children":[
                {"type":"text","text":"before"},{"type":"x_future","y":1},{"type":"text","text":"after"}]}}""",
        )
        val (before, unknown, after) = (screen.body as SduiColumn).children
        assertEquals("before", (before as SduiText).text)
        assertEquals("x_future", (unknown as UnknownComponent).type)
        assertNull(unknown.error)
        assertEquals("after", (after as SduiText).text)
    }

    @Test
    fun anUnknownActionTypeBecomesUnknownActionAndKeepsItsComponent() {
        val screen = decode("""{"body":{"type":"button","text":"go","action":{"type":"x_future","endpoint":"e"}}}""")
        val action = (screen.body as SduiButton).action as UnknownAction
        assertEquals("x_future", action.type)
        assertTrue("endpoint" in action.raw)
        assertNull(action.error)
    }

    @Test
    fun the070EraFixtureKeepsItsScreenAndItsStockNodes() {
        val screen = decode(javaClass.classLoader!!.getResource("compat_070.json")!!.readText())
        assertEquals("detail_550", screen.id)
        val children = (screen.body as SduiColumn).children
        val backdrop = (children[0] as SduiBox).children[0] as SduiImage
        assertEquals("https://example.com/b.jpg", backdrop.url)
        assertEquals("favorite", (children[2] as SduiIconButton).icon)
        val cast = children[3] as SduiList
        assertEquals("horizontal", cast.orientation)
        assertEquals("Edward Norton", (cast.children.single() as SduiText).text)
    }
}
