package io.github.ammaralghifary.blueprint.defaults

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.model.ActionStatus
import io.github.ammaralghifary.blueprint.model.NavigateAction
import io.github.ammaralghifary.blueprint.model.SduiAction
import io.github.ammaralghifary.blueprint.render.BlueprintRenderer
import io.github.ammaralghifary.blueprint.render.LocalSduiActionContext
import io.github.ammaralghifary.blueprint.render.SduiActionContext
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** @author Ammar Al Ghifary */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DefaultsIconTest {
    @get:Rule
    val compose = createComposeRule()

    private val blueprint = Blueprint(DefaultSduiRegistry)
    private val fired = mutableListOf<SduiAction>()
    private var status by mutableStateOf(ActionStatus.Idle)
    private val context = object : SduiActionContext {
        override fun statusOf(action: SduiAction) = status
        override fun stateValue(key: String): JsonPrimitive? = null
    }

    private fun show(children: String, icons: Map<String, ImageVector> = emptyMap()) {
        val screen = blueprint.decodeScreen("""{"body":{"type":"column","scrollable":true,"children":[$children]}}""")
        compose.setContent {
            CompositionLocalProvider(LocalSduiActionContext provides context, LocalSduiIcons provides icons) {
                Column { BlueprintRenderer(screen, blueprint) { fired += it } }
            }
        }
    }

    private fun icon(name: String, description: String = name) =
        """{"type":"icon","icon":"$name","content_description":"$description"}"""

    @Test
    fun everyStockIconRendersAt24dp() {
        show((stockIcons.keys + "back").joinToString(",") { icon(it) })
        (stockIcons.keys + "back").forEach {
            compose.onNodeWithContentDescription(it).assertWidthIsEqualTo(24.dp).assertHeightIsEqualTo(24.dp)
        }
    }

    @Test
    fun unknownNameRendersNothing() {
        show(
            icon("nope") + """,{"type":"icon_button","icon":"nope","content_description":"button",
                "action":{"type":"navigate","destination":"d"}}""",
        )
        compose.onAllNodesWithContentDescription("nope").assertCountEquals(0)
        compose.onAllNodesWithContentDescription("button").assertCountEquals(0)
    }

    @Test
    fun iconButtonDispatchesAndIsDisabledWhileRunning() {
        show(
            """{"type":"icon_button","icon":"share","content_description":"Share",
                "action":{"type":"navigate","destination":"share"}}""",
        )
        compose.onNodeWithContentDescription("Share").assertIsEnabled().performClick()
        assertEquals(listOf<SduiAction>(NavigateAction("share")), fired)
        status = ActionStatus.Running
        compose.waitForIdle()
        // The indicator replaces the icon after a delay and keeps the description.
        compose.onNodeWithContentDescription("Share").assertIsNotEnabled()
    }

    @Test
    fun hostIconsAddAndOverride() {
        val wide = ImageVector.Builder("wide", 40.dp, 24.dp, 40f, 24f).build()
        show(
            listOf(icon("star"), icon("logo"), icon("back")).joinToString(","),
            icons = mapOf("star" to wide, "logo" to wide, "arrow_back" to wide),
        )
        listOf("star", "logo", "back").forEach { compose.onNodeWithContentDescription(it).assertWidthIsEqualTo(40.dp) }
    }
}
