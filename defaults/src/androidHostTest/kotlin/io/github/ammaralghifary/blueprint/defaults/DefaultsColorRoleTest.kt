package io.github.ammaralghifary.blueprint.defaults

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.LocalView
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.render.BlueprintRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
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
class DefaultsColorRoleTest {
    @get:Rule
    val compose = createComposeRule()

    private val blueprint = Blueprint(DefaultSduiRegistry)
    private val light = lightColorScheme(error = Color.Red)
    private val dark = darkColorScheme(error = Color.Green)
    private var scheme by mutableStateOf(light)
    private lateinit var view: View

    private fun show(json: String, provide: Boolean = true, icons: Map<String, ImageVector> = emptyMap()) {
        val screen = blueprint.decodeScreen(json)
        compose.setContent {
            view = LocalView.current
            MaterialTheme(scheme) {
                val content = @androidx.compose.runtime.Composable {
                    Box(Modifier.testTag("root")) {
                        CompositionLocalProvider(LocalSduiIcons provides icons) { BlueprintRenderer(screen, blueprint) }
                    }
                }
                if (provide) ProvideMaterialColorRoles(content) else content()
            }
        }
    }

    private fun colorOf(text: String): Color {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().layoutInput.style.color
    }

    // captureToImage never completes under Robolectric, so the host view is drawn by hand.
    private fun centerPixel(): Color {
        val bounds = compose.onNodeWithTag("root").fetchSemanticsNode().boundsInRoot
        return compose.runOnIdle {
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            Color(bitmap.getPixel(bounds.center.x.toInt(), bounds.center.y.toInt()))
        }
    }

    @Test
    fun everyRoleResolvesInBothSchemesAndUnknownOnesDoNot() {
        val roles = """primary on_primary primary_container on_primary_container inverse_primary secondary on_secondary secondary_container on_secondary_container tertiary on_tertiary tertiary_container on_tertiary_container background on_background surface on_surface surface_variant on_surface_variant surface_tint inverse_surface inverse_on_surface error on_error error_container on_error_container outline outline_variant scrim surface_bright surface_dim surface_container surface_container_high surface_container_highest surface_container_low surface_container_lowest""".split(" ")
        listOf(light, dark).forEach { s ->
            val resolver = s.toSduiColorResolver()
            roles.forEach { requireNotNull(resolver.resolve(it)) { it } }
            assertNull(resolver.resolve("primary_fixed"))
            assertNull(resolver.resolve("onSurface"))
        }
        assertEquals(light.onSurfaceVariant, light.toSduiColorResolver().resolve("on_surface_variant"))
        assertEquals(dark.surfaceContainerHighest, dark.toSduiColorResolver().resolve("surface_container_highest"))
    }

    @Test
    fun textAndButtonFollowTheTheme() {
        show(
            """{"body":{"type":"column","children":[
              {"type":"text","text":"Hello","modifier":{"text_color":"@error"}},
              {"type":"button","text":"Go","modifier":{"text_color":"@error"}}]}}""",
        )
        assertEquals(Color.Red, colorOf("Hello"))
        assertEquals(Color.Red, colorOf("Go"))
        scheme = dark
        compose.waitForIdle()
        assertEquals(Color.Green, colorOf("Hello"))
        assertEquals(Color.Green, colorOf("Go"))
    }

    @Test
    fun dividerPicksUpARole() {
        show("""{"body":{"type":"divider","thickness":20,"color":"@error"}}""")
        assertEquals(Color.Red, centerPixel())
        scheme = dark
        compose.waitForIdle()
        assertEquals(Color.Green, centerPixel())
    }

    // A solid square, so that the centre pixel is the tint.
    private val square = ImageVector.Builder("square", 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes("M0 0h24v24h-24Z"), fill = SolidColor(Color.Black))
        .build()

    private fun showSquare(type: String, tint: String, provide: Boolean = true) = show(
        """{"body":{"type":"$type","icon":"square","content_description":"s","tint":"$tint",
            "action":{"type":"navigate","destination":"d"}}}""",
        provide,
        mapOf("square" to square),
    )

    @Test
    fun iconTintTakesHex() {
        showSquare("icon", "#0000FF")
        assertEquals(Color.Blue, centerPixel())
    }

    @Test
    fun iconTintFollowsARoleInBothSchemes() {
        showSquare("icon", "@primary")
        assertEquals(light.primary, centerPixel())
        scheme = dark
        compose.waitForIdle()
        assertEquals(dark.primary, centerPixel())
    }

    @Test
    fun iconButtonTintFollowsARole() {
        showSquare("icon_button", "@error")
        assertEquals(Color.Red, centerPixel())
    }

    @Test
    fun unknownRoleLeavesTheDefaultTint() {
        showSquare("icon", "@nope")
        assertEquals(Color.Black, centerPixel())
    }

    @Test
    fun iconRoleWithoutTheProviderLeavesTheDefaultTint() {
        showSquare("icon", "@error", provide = false)
        assertEquals(Color.Black, centerPixel())
    }

    @Test
    fun backgroundColorPicksUpARole() {
        show("""{"body":{"type":"spacer","size":20,"modifier":{"background_color":"@error"}}}""")
        assertEquals(Color.Red, centerPixel())
    }

    @Test
    fun withoutTheProviderTheDefaultApplies() {
        show("""{"body":{"type":"text","text":"Hello","modifier":{"text_color":"@error"}}}""", provide = false)
        assertNotEquals(light.error, colorOf("Hello"))
    }
}
