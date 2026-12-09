package io.github.ammaralghifary.blueprint.defaults

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.assertTopPositionInRootIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.render.BlueprintRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** @author Ammar Al Ghifary */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class DefaultsImageGradientListTest {
    @get:Rule
    val compose = createComposeRule()

    private val blueprint = Blueprint(DefaultSduiRegistry)
    private lateinit var view: View

    private fun show(body: String) {
        val screen = blueprint.decodeScreen("""{"body":$body}""")
        compose.setContent {
            view = LocalView.current
            BlueprintRenderer(screen, blueprint)
        }
    }

    private fun pixel(x: Int, y: Int): Color = compose.runOnIdle {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        Color(bitmap.getPixel(x, y))
    }

    private val sized = """"modifier":{"width":{"type":"exact","value":100}}"""

    @Test
    fun imageWithoutUrlShowsTheFallbackAtItsAspectRatio() {
        show("""{"type":"image","content_description":"poster","aspect_ratio":0.5,$sized,
            "fallback":{"color":"#FF0000","text":"AB"}}""")
        compose.onNodeWithContentDescription("poster").assertWidthIsEqualTo(100.dp).assertHeightIsEqualTo(200.dp)
        compose.onNodeWithText("AB", useUnmergedTree = true).assertExists()
        assertEquals(Color.Red, pixel(2, 2))
    }

    @Test
    fun circleIsSquareAndClipped() {
        show("""{"type":"image","url":" ","content_description":"c","shape":"circle",$sized,"fallback":{"color":"#FF0000"}}""")
        val node = compose.onNodeWithContentDescription("c").assertHeightIsEqualTo(100.dp)
        val width = node.fetchSemanticsNode().size.width
        assertEquals(Color.Red, pixel(width / 2, width / 2))
        assertTrue(pixel(1, 1) != Color.Red)
    }

    @Test
    fun aFailedLoadShowsTheFallback() {
        show("""{"type":"image","url":"file:///nowhere.png",$sized,"aspect_ratio":1,"fallback":{"text":"AB"}}""")
        compose.waitUntil(5_000) { compose.onAllNodes(androidx.compose.ui.test.hasText("AB")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun aTinyAspectRatioInAScrollableColumnIsIgnored() {
        show("""{"type":"column","scrollable":true,"children":[
            {"type":"image","aspect_ratio":0.000001},{"type":"text","text":"after"}]}""")
        compose.onNodeWithText("after").assertExists()
    }

    @Test
    fun aHugeAspectRatioInARowIsIgnored() {
        show("""{"type":"row","children":[{"type":"image","aspect_ratio":1e30},{"type":"text","text":"after"}]}""")
        compose.onNodeWithText("after").assertExists()
    }

    private fun scrim(stops: String) = """{"type":"box","children":[
        {"type":"spacer","size":100},
        {"type":"gradient","stops":[$stops]}]}"""

    @Test
    fun gradientCoversItsBox() {
        show(scrim("""{"offset":0,"color":"#FF0000"},{"offset":1,"color":"#0000FF"}"""))
        val top = pixel(5, 1)
        val bottom = pixel(5, (99 * view.resources.displayMetrics.density).toInt())
        assertTrue("$top", top.red > 0.9f && top.blue < 0.1f)
        assertTrue("$bottom", bottom.blue > 0.9f && bottom.red < 0.1f)
    }

    @Test
    fun gradientWithAnUnresolvedColourDrawsNothing() {
        show(scrim("""{"offset":0,"color":"#FF0000"},{"offset":0.5,"color":"@nope"},{"offset":1,"color":"#FF0000"}"""))
        assertTrue(pixel(5, 5) != Color.Red)
    }

    private fun list(orientation: String) = """{"type":"list","orientation":"$orientation",
        "content_padding":{"start":16,"top":8},"children":[{"type":"text","text":"first"}]}"""

    @Test
    fun contentPaddingOffsetsALazyList() {
        show(list("horizontal"))
        compose.onNodeWithText("first").assertLeftPositionInRootIsEqualTo(16.dp).assertTopPositionInRootIsEqualTo(8.dp)
    }

    @Test
    fun contentPaddingAlsoAppliesToTheUnboundedFallback() {
        show("""{"type":"column","scrollable":true,"children":[${list("vertical")}]}""")
        compose.onNodeWithText("first").assertLeftPositionInRootIsEqualTo(16.dp).assertTopPositionInRootIsEqualTo(8.dp)
    }
}
