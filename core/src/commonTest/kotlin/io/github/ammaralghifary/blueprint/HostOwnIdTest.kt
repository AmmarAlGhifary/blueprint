package io.github.ammaralghifary.blueprint

import io.github.ammaralghifary.blueprint.model.DecodeError
import io.github.ammaralghifary.blueprint.model.DecodeErrorKind
import io.github.ammaralghifary.blueprint.model.SduiComponent
import io.github.ammaralghifary.blueprint.model.SduiModifier
import io.github.ammaralghifary.blueprint.model.UnknownComponent
import io.github.ammaralghifary.blueprint.registry.sduiRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.serialization.Serializable

/** Host models with an `id` of their own, which are not `SduiIdentifiable`. @author Ammar Al Ghifary */
class HostOwnIdTest {
    @Serializable
    data class Named(
        val id: String?,
        val children: List<SduiComponent> = emptyList(),
        override val modifier: SduiModifier? = null,
    ) : SduiComponent

    @Serializable
    data class Numbered(val id: Int, override val modifier: SduiModifier? = null) : SduiComponent

    private val errors = mutableListOf<DecodeError>()
    private val blueprint = Blueprint(
        sduiRegistry {
            component<Named>("named") { _, _, _ -> }
            component<Numbered>("numbered") { _, _, _ -> }
        },
        onDecodeError = { errors += it },
    )

    private fun body(json: String) = blueprint.decodeScreen("""{"body":$json}""").body

    @Test
    fun aRequiredNullableIdIsLeftAsSent() {
        repeat(2) {
            listOf("", "  ", "a").forEach { id ->
                assertEquals(id, assertIs<Named>(body("""{"type":"named","id":"$id"}""")).id)
            }
        }
        assertTrue(errors.isEmpty())
        assertIs<UnknownComponent>(body("""{"type":"named","id":5}"""))
        assertEquals(DecodeErrorKind.InvalidComponent, errors.single().kind)
    }

    @Test
    fun anIntIdIsLeftAsSent() {
        assertEquals(5, assertIs<Numbered>(body("""{"type":"numbered","id":5}""")).id)
        assertTrue(errors.isEmpty())
    }

    @Test
    fun deeplyNestedBlankIdsDecodeOnceEachAndReportNothing() {
        var json = """{"type":"named","id":""}"""
        repeat(40) { json = """{"type":"named","id":"","children":[$json]}""" }
        var node = assertIs<Named>(body(json))
        repeat(40) {
            assertEquals("", node.id)
            node = assertIs<Named>(node.children.single())
        }
        assertTrue(errors.isEmpty())
    }
}
