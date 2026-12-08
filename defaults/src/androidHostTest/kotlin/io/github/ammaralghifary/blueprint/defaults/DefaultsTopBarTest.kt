package io.github.ammaralghifary.blueprint.defaults

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.model.NavigateAction
import io.github.ammaralghifary.blueprint.model.SduiAction
import io.github.ammaralghifary.blueprint.render.BlueprintRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** @author Ammar Al Ghifary */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DefaultsTopBarTest {
    @get:Rule
    val compose = createComposeRule()

    private val blueprint = Blueprint(DefaultSduiRegistry)
    private val fired = mutableListOf<SduiAction>()

    private fun button(icon: String) =
        """{"type":"icon_button","icon":"$icon","content_description":"$icon","action":{"type":"navigate","destination":"$icon"}}"""

    private fun show(alignment: String = "start", showNavigation: Boolean = true) {
        val rows = (1..60).joinToString(",") { """{"type":"text","text":"row $it"}""" }
        val screen = blueprint.decodeScreen(
            """{"top_bar":{"type":"top_bar","alignment":"$alignment","title":{"type":"text","text":"Title"},
                "navigation_icon":${button("back")},"actions":[${button("share")},${button("search")}]},
                "body":{"type":"column","scrollable":true,"children":[$rows]}}""",
        )
        compose.setContent {
            CompositionLocalProvider(LocalSduiShowNavigationIcon provides showNavigation) {
                BlueprintRenderer(screen, blueprint) { fired += it }
            }
        }
    }

    @Test
    fun barStaysWhileTheBodyScrolls() {
        show()
        compose.onNodeWithText("row 60").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Title").assertIsDisplayed()
        compose.onNodeWithContentDescription("back").performClick()
        compose.onNodeWithContentDescription("share").performClick()
        assertEquals(listOf<SduiAction>(NavigateAction("back"), NavigateAction("share")), fired)
    }

    @Test
    fun startTitleFollowsTheNavigationIcon() {
        show()
        val navigation = compose.onNodeWithContentDescription("back").getBoundsInRoot()
        val title = compose.onNodeWithText("Title").getBoundsInRoot()
        assertTrue(title.left >= navigation.right && title.left < navigation.right + 24.dp)
    }

    @Test
    fun centeredTitleIsCenteredOnTheBar() {
        show(alignment = "center")
        val root = compose.onRoot().getBoundsInRoot()
        val title = compose.onNodeWithText("Title").getBoundsInRoot()
        val offset = (title.left + title.right) / 2 - (root.left + root.right) / 2
        assertTrue("off by $offset", offset > (-1).dp && offset < 1.dp)
    }

    @Test
    fun hostCanHideTheNavigationIcon() {
        show(showNavigation = false)
        compose.onAllNodesWithContentDescription("back").assertCountEquals(0)
        compose.onNodeWithContentDescription("share").assertIsDisplayed()
    }
}
