package io.github.ammaralghifary.blueprint.defaults

import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.model.UnknownAction
import io.github.ammaralghifary.blueprint.model.UnknownComponent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * 0.6.0 behaviour that 0.7.0 changes on purpose. Whoever lands the change named on a test updates or
 * removes that test in the same commit. A failure here without such a change is a regression.
 *
 * R2 (`top_bar`) has no test: 0.6.0 has no property to assert on, and ignoring unknown root keys is
 * covered by [ForwardCompatTest].
 *
 * @author Ammar Al Ghifary
 */
class PendingChangesIn070Test {
    private val screen = Blueprint(DefaultSduiRegistry)
        .decodeScreen(javaClass.classLoader!!.getResource("compat_070.json")!!.readText())
    private val children = (screen.body as SduiColumn).children

    @Test
    fun updateWithR3_anImageWithANullUrlDegrades() {
        val poster = children[1] as UnknownComponent
        assertEquals("image", poster.type)
        assertNotNull(poster.error)
    }

    @Test
    fun updateWithR4_gradientIsNotAStockType() {
        assertEquals("gradient", ((children[0] as SduiBox).children[1] as UnknownComponent).type)
    }

    @Test
    fun updateWithR1_theStockPackDoesNotKnowTheApiCallAction() {
        assertEquals("api_call", ((children[2] as SduiIconButton).action as UnknownAction).type)
    }
}
