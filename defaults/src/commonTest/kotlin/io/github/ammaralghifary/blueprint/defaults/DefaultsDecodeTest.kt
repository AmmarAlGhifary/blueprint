package io.github.ammaralghifary.blueprint.defaults

import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.model.DecodeError
import io.github.ammaralghifary.blueprint.model.DecodeErrorKind
import io.github.ammaralghifary.blueprint.model.NavigateAction
import io.github.ammaralghifary.blueprint.model.SduiComponent
import io.github.ammaralghifary.blueprint.model.UnknownComponent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** @author Ammar Al Ghifary */
class DefaultsDecodeTest {
    private val blueprint = Blueprint(DefaultSduiRegistry)

    private fun body(json: String): SduiComponent = blueprint.decodeScreen("""{"body":$json}""").body

    private fun childrenOf(json: String): List<SduiComponent> = (body(json) as SduiColumn).children

    private fun assertDegraded(node: SduiComponent) {
        assertTrue(node is UnknownComponent, "expected UnknownComponent but was $node")
        assertNotNull(node.error)
    }

    @Test
    fun textDecodes() {
        val t = body("""{"type":"text","text":"hi","style":"title","max_lines":2,"align":"center"}""") as SduiText
        assertEquals(SduiText("hi", "title", 2, "center"), t)
    }

    @Test
    fun imageDecodes() {
        val i = body("""{"type":"image","url":"https://x/y.png","content_description":"d","scale":"crop"}""") as SduiImage
        assertEquals(SduiImage("https://x/y.png", "d", "crop"), i)
    }

    @Test
    fun buttonDecodesWithNavigateAction() {
        val b = body(
            """{"type":"button","text":"Go","variant":"outlined",
                "action":{"type":"navigate","destination":"home","params":{"a":"b"}}}""",
        ) as SduiButton
        assertEquals("Go", b.text)
        assertEquals("outlined", b.variant)
        assertEquals(NavigateAction("home", mapOf("a" to "b")), b.action)
    }

    @Test
    fun cardAndLayoutsDecode() {
        val col = body(
            """{"type":"column","arrangement":"center","scrollable":true,"children":[
                {"type":"row","arrangement":"space_between","children":[{"type":"spacer","size":4}]},
                {"type":"box","children":[{"type":"divider","thickness":2,"color":"#FF0000"}]},
                {"type":"list","orientation":"horizontal","spacing":6,"children":[]},
                {"type":"card","action":{"type":"navigate","destination":"d"},"children":[]}]}""",
        ) as SduiColumn
        assertEquals("center", col.arrangement)
        assertTrue(col.scrollable)
        val row = col.children[0] as SduiRow
        assertEquals("space_between", row.arrangement)
        assertEquals(4, (row.children[0] as SduiSpacer).size)
        val div = (col.children[1] as SduiBox).children[0] as SduiDivider
        assertEquals(2, div.thickness)
        assertEquals("#FF0000", div.color)
        val list = col.children[2] as SduiList
        assertEquals("horizontal", list.orientation)
        assertEquals(6, list.spacing)
        assertTrue((col.children[3] as SduiCard).action is NavigateAction)
    }

    @Test
    fun defaultsApplyWhenOptionalFieldsAreOmitted() {
        val col = body("""{"type":"column"}""") as SduiColumn
        assertTrue(col.children.isEmpty())
        assertFalse(col.scrollable)
        assertNull(col.arrangement)
        assertNull((body("""{"type":"spacer"}""") as SduiSpacer).size)
        assertNull((body("""{"type":"divider"}""") as SduiDivider).thickness)
        assertNull((body("""{"type":"button","text":"x"}""") as SduiButton).action)
        assertTrue((body("""{"type":"card"}""") as SduiCard).children.isEmpty())
    }

    @Test
    fun missingRequiredTextDegradesAloneAndSiblingSurvives() {
        val kids = childrenOf("""{"type":"column","children":[{"type":"text"},{"type":"text","text":"ok"}]}""")
        assertDegraded(kids[0])
        assertEquals("ok", (kids[1] as SduiText).text)
    }

    @Test
    fun imageNeedsNoUrlAndDecodesItsNewFields() {
        assertNull((body("""{"type":"image"}""") as SduiImage).url)
        assertEquals(
            SduiImage(null, aspectRatio = 0.5f, shape = "circle", fallback = SduiImageFallback("@primary", "AB", "person"), placeholderColor = "#000000"),
            body(
                """{"type":"image","url":null,"aspect_ratio":0.5,"shape":"circle","placeholder_color":"#000000",
                    "fallback":{"color":"@primary","text":"AB","icon":"person"}}""",
            ),
        )
    }

    @Test
    fun aMalformedFallbackOrContentPaddingCostsOnlyThatField() {
        val errors = mutableListOf<DecodeError>()
        val tolerant = Blueprint(DefaultSduiRegistry, onDecodeError = { errors += it })
        for (bad in listOf("\"x\"", "[]", "7", """{"text":{}}""")) {
            val image = tolerant.decodeScreen("""{"body":{"type":"image","url":"u","fallback":$bad}}""").body
            assertEquals(SduiImage("u"), image, bad)
        }
        for (bad in listOf("16", """{"start":"wide"}""", """{"start":1.5}""", """{"start":[]}""")) {
            val list = tolerant.decodeScreen("""{"body":{"type":"list","spacing":2,"content_padding":$bad}}""").body
            assertEquals(SduiList(spacing = 2), list, bad)
        }
        assertEquals(List(8) { DecodeErrorKind.FieldIgnored }, errors.map { it.kind })
        assertEquals("Ignored 'fallback': expected an object of the documented shape", errors.first().message)
    }

    @Test
    fun gradientAndContentPaddingDecode() {
        assertEquals(
            SduiGradient("horizontal", listOf(SduiGradientStop(0f, "#000000", 0f), SduiGradientStop(1f, "#000000"))),
            body("""{"type":"gradient","direction":"horizontal","stops":[{"offset":0,"color":"#000000","alpha":0},{"offset":1,"color":"#000000"}]}"""),
        )
        val list = body("""{"type":"list","content_padding":{"start":16,"end":8}}""") as SduiList
        assertEquals(16, list.contentPadding?.resolvedStart)
        assertEquals(8, list.contentPadding?.resolvedEnd)
    }

    @Test
    fun missingRequiredButtonTextDegradesAlone() {
        val kids = childrenOf("""{"type":"column","children":[{"type":"button"},{"type":"divider"}]}""")
        assertDegraded(kids[0])
        assertTrue(kids[1] is SduiDivider)
    }

    @Test
    fun unknownEnumStringsDecodeWithoutErrorAndFallBackWhenRendered() {
        val kids = childrenOf(
            """{"type":"column","arrangement":"zigzag","children":[
                {"type":"text","text":"a","style":"gigantic","align":"sideways"},
                {"type":"image","url":"u","scale":"stretchy"},
                {"type":"button","text":"b","variant":"neon"},
                {"type":"list","orientation":"diagonal"}]}""",
        )
        assertTrue(kids.none { it is UnknownComponent })
        assertEquals(androidx.compose.ui.layout.ContentScale.Fit, contentScaleOf("stretchy"))
        assertNull(textAlignOf("sideways"))
        assertEquals(androidx.compose.foundation.layout.Arrangement.Top, verticalArrangementOf("zigzag"))
        assertEquals(androidx.compose.foundation.layout.Arrangement.Start, horizontalArrangementOf("zigzag"))
        assertNull(horizontalAlignmentOf("x"))
        assertNull(verticalAlignmentOf("x"))
        assertNull(boxAlignmentOf("x"))
    }
}
