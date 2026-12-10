package io.github.ammaralghifary.blueprint.defaults

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.render.BlueprintRenderer
import org.junit.Assert.assertEquals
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
class DefaultsCardTest {
    @get:Rule
    val compose = createComposeRule()

    private val blueprint = Blueprint(DefaultSduiRegistry)
    private val scheme = lightColorScheme(error = Color.Red, surfaceContainerHighest = Color.Green)
    private lateinit var view: View
    private var actions = 0

    private fun show(modifier: String, extra: String = "", theme: androidx.compose.material3.ColorScheme = scheme) {
        val screen = blueprint.decodeScreen(
            """{"body":{"type":"card"$extra,"modifier":{"width":{"type":"exact","value":100},$modifier},
                "children":[{"type":"text","text":"Hi"}]}}""",
        )
        compose.setContent {
            view = LocalView.current
            MaterialTheme(theme) {
                ProvideMaterialColorRoles {
                    Box(Modifier.testTag("root")) {
                        BlueprintRenderer(screen, blueprint, onAction = { actions++ })
                    }
                }
            }
        }
    }

    // captureToImage never completes under Robolectric, so the host view is drawn by hand.
    private fun pixel(x: Float, y: Float): Color {
        val bounds = compose.onNodeWithTag("root").fetchSemanticsNode().boundsInRoot
        return compose.runOnIdle {
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            Color(bitmap.getPixel((bounds.left + bounds.width * x).toInt(), (bounds.top + bounds.height * y).toInt()))
        }
    }

    private fun textColor(text: String = "Hi"): Color {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().layoutInput.style.color
    }

    private fun textLeft() = compose.onNodeWithText("Hi", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.left

    @Test
    fun backgroundColorCoversTheCard() {
        show(""""background_color":"@error","corner_radius":12""")
        assertEquals(Color.Red, pixel(0.8f, 0.5f))
    }

    @Test
    fun withoutABackgroundTheCardKeepsItsColour() {
        show(""""corner_radius":12""")
        assertEquals(Color.Green, pixel(0.8f, 0.5f))
    }

    @Test
    fun borderIsDrawnOnTheCardEdge() {
        show(""""border_width":4,"border_color":"#0000FF","padding":{"all":20}""")
        assertEquals(Color.Blue, pixel(0.02f, 0.5f))
        assertEquals(Color.Green, pixel(0.1f, 0.5f))
    }

    private fun showBody(body: String, density: Float = 1f, direction: LayoutDirection = LayoutDirection.Ltr) {
        val screen = blueprint.decodeScreen("""{"body":$body}""")
        compose.setContent {
            view = LocalView.current
            MaterialTheme(scheme) {
                ProvideMaterialColorRoles {
                    CompositionLocalProvider(
                        LocalDensity provides Density(density),
                        LocalLayoutDirection provides direction,
                    ) {
                        Box(Modifier.testTag("root")) {
                            BlueprintRenderer(screen, blueprint, onAction = { actions++ })
                        }
                    }
                }
            }
        }
    }

    private fun card(modifier: String, text: String = "Hi") =
        """{"type":"card","action":{"type":"navigate","destination":"d"},"modifier":{$modifier},
            "children":[{"type":"text","text":"$text"}]}"""

    private fun cardNode() = compose.onAllNodes(hasClickAction())[0].fetchSemanticsNode()

    private fun nodeOf(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()

    private val exact100 = """"width":{"type":"exact","value":100},"height":{"type":"exact","value":100}"""

    @Test
    fun hugePaddingNeverCrashes() {
        val cards = listOf(8000, 16384).joinToString { card(""""padding":{"all":$it}""") }
        showBody(
            """{"type":"column","children":[
                {"type":"list","modifier":{"height":{"type":"exact","value":50}},"children":[$cards]},
                {"type":"row","children":[$cards]},$cards]}""",
            density = 3f,
        )
        compose.waitForIdle()
        pixel(0.5f, 0.5f)
    }

    @Test
    fun paddingLargerThanTheSizeStaysInItsSlot() {
        val big = card("""$exact100,"padding":{"all":80}""")
        showBody("""{"type":"row","children":[$big,{"type":"button","text":"Next","action":{"type":"navigate","destination":"n"}}]}""")
        assertEquals(IntSize(100, 100), cardNode().size)
        assertEquals(Offset.Zero, cardNode().positionInRoot)
        assertEquals(Color.Green, pixel(0.1f, 0.1f))
        assert(nodeOf("Next").positionInRoot.x >= 100f)
    }

    @Test
    fun paddingLargerThanTheParentStaysInItsSlot() {
        showBody(
            """{"type":"column","modifier":{"width":{"type":"exact","value":100}},
                "children":[${card(""""margin":{"all":10},"padding":{"all":80}""")}]}""",
        )
        assertEquals(80, cardNode().size.width)
        assertEquals(Offset(10f, 10f), cardNode().positionInRoot)
    }

    @Test
    fun aPaddedCardKeepsItsWeight() {
        val weighted = card(""""weight":1,"padding":{"all":10}""")
        showBody(
            """{"type":"row","modifier":{"width":{"type":"exact","value":200}},
                "children":[$weighted,{"type":"spacer","size":50}]}""",
        )
        assertEquals(150, cardNode().size.width)
    }

    @Test
    fun asymmetricPaddingFollowsRightToLeft() {
        showBody(card("""$exact100,"padding":{"start":30,"end":10,"top":5}"""), direction = LayoutDirection.Rtl)
        val card = cardNode()
        val text = nodeOf("Hi")
        assertEquals(IntSize(100, 100), card.size)
        assertEquals(card.positionInRoot.x + 70f, text.positionInRoot.x + text.size.width)
        assertEquals(card.positionInRoot.y + 5f, text.positionInRoot.y)
    }

    @Test
    fun paddingIsInsideTheCard() {
        show(""""padding":{"all":20}""", extra = ""","action":{"type":"navigate","destination":"d"}""")
        assertEquals(Color.Green, pixel(0.1f, 0.5f))
        assertEquals(20f * compose.density.density, textLeft())
        compose.onNodeWithTag("root").performTouchInput { click(Offset(5f, height / 2f)) }
        assertEquals(1, actions)
    }

    @Test
    fun textStaysReadableOnACustomBackground() {
        show(""""background_color":"#000000"""")
        assertEquals(Color.White, textColor())
    }

    @Test
    fun aMostlyTransparentBackgroundKeepsTheDefaultContentColour() {
        val transparent = card(""""background_color":"#00000000"""", "Clear")
        val translucent = card(""""background_color":"#4DFFFFFF"""", "Faint")
        showBody("""{"type":"column","modifier":{"background_color":"#000000"},"children":[$transparent,$translucent]}""")
        assertEquals(scheme.onSurface, textColor("Clear"))
        assertEquals(scheme.onSurface, textColor("Faint"))
    }

    @Test
    fun aMidToneBackgroundGetsTheHigherContrastText() {
        show(""""background_color":"#FF9800"""")
        assertEquals(Color.Black, textColor())
    }

    @Test
    fun textOnARoleBackgroundUsesItsOnColour() {
        val dark = darkColorScheme()
        show(""""background_color":"@primary_container"""", theme = dark)
        assertEquals(dark.onPrimaryContainer, textColor())
    }
}
