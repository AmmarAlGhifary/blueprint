package io.github.ammaralghifary.blueprint.defaults

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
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

    private fun textColor(): Color {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText("Hi", useUnmergedTree = true)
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
        show(""""border_width":4,"border_color":"#0000FF"""")
        assertEquals(Color.Blue, pixel(0.02f, 0.5f))
        assertEquals(Color.Green, pixel(0.8f, 0.5f))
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
    fun textOnARoleBackgroundUsesItsOnColour() {
        val dark = darkColorScheme()
        show(""""background_color":"@primary_container"""", theme = dark)
        assertEquals(dark.onPrimaryContainer, textColor())
    }
}
