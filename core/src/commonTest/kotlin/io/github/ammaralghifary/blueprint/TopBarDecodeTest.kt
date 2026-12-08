package io.github.ammaralghifary.blueprint

import io.github.ammaralghifary.blueprint.model.UnknownComponent
import io.github.ammaralghifary.blueprint.registry.sduiRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** @author Ammar Al Ghifary */
class TopBarDecodeTest {
    private val blueprint = Blueprint(sduiRegistry {})

    private fun decode(json: String) = blueprint.decodeScreen(json)

    @Test
    fun topBarIsOptional() {
        assertNull(decode("""{"body":{"type":"a"}}""").topBar)
        assertNull(decode("""{"top_bar":null,"body":{"type":"a"}}""").topBar)
        assertEquals("bar", (decode("""{"top_bar":{"type":"bar"},"body":{"type":"a"}}""").topBar as UnknownComponent).type)
    }

    @Test
    fun aBadTopBarKeepsTheBody() {
        val screen = decode("""{"screen_id":"s","top_bar":"nope","body":{"type":"a"}}""")
        assertNull(screen.topBar)
        assertEquals("a", (screen.body as UnknownComponent).type)
        assertEquals("s", screen.id)
    }

    @Test
    fun aBadBodyKeepsTheTopBar() {
        val screen = decode("""{"top_bar":{"type":"bar"},"body":7}""")
        assertNotNull(screen.topBar)
        assertTrue((screen.body as UnknownComponent).error != null)
    }
}
