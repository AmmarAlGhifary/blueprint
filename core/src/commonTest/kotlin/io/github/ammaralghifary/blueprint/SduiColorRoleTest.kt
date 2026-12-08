package io.github.ammaralghifary.blueprint

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import io.github.ammaralghifary.blueprint.model.SduiModifier
import io.github.ammaralghifary.blueprint.modifier.SduiColorResolver
import io.github.ammaralghifary.blueprint.modifier.toColorOrNull
import io.github.ammaralghifary.blueprint.modifier.toComposeModifier
import io.github.ammaralghifary.blueprint.modifier.toTextStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** @author Ammar Al Ghifary */
class SduiColorRoleTest {
    private val resolver = SduiColorResolver { role ->
        when (role) {
            "surface" -> Color.Red
            "unspecified" -> Color.Unspecified
            else -> null
        }
    }
    private val base = TextStyle(color = Color.Black)
    private val role = SduiModifier(backgroundColor = "@surface", borderColor = "@surface", borderWidth = 1)
    private val hex = SduiModifier(backgroundColor = "#FF0000", borderColor = "#FF0000", borderWidth = 1)

    @Test
    fun hexIsUnchangedWithOrWithoutAResolver() {
        assertEquals(Color.Red, "#F00".toColorOrNull(resolver))
        assertEquals(Color.Red, "#F00".toColorOrNull(null))
        assertEquals(hex.toComposeModifier(), hex.toComposeModifier(Modifier, resolver))
    }

    @Test
    fun knownRoleResolves() {
        assertEquals(Color.Red, "@surface".toColorOrNull(resolver))
        assertEquals(hex.toComposeModifier(), role.toComposeModifier(Modifier, resolver))
        assertEquals(Color.Red, SduiModifier(textColor = "@surface").toTextStyle(base, resolver).color)
    }

    @Test
    fun unknownRolesAndGarbageAreNull() {
        listOf("@nope", "@", "@unspecified", "nope", null).forEach { assertNull(it.toColorOrNull(resolver), it) }
        assertEquals(base, SduiModifier(textColor = "@nope").toTextStyle(base, resolver))
    }

    @Test
    fun noResolverAndOldOverloadsIgnoreRoles() {
        assertNull("@surface".toColorOrNull(null))
        assertNull("@surface".toColorOrNull())
        assertEquals(Modifier, role.toComposeModifier(Modifier, null))
        assertEquals(Modifier, role.toComposeModifier())
        assertEquals(base, SduiModifier(textColor = "@surface").toTextStyle(base))
    }
}
