package io.github.ammaralghifary.blueprint.actions

import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.runtime.remember
import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.defaults.DefaultSduiRegistry
import io.github.ammaralghifary.blueprint.registry.sduiRegistry
import io.github.ammaralghifary.blueprint.render.BlueprintRenderer
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** @author Ammar Al Ghifary */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PatchUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val blueprint = Blueprint(sduiRegistry { include(DefaultSduiRegistry); sduiActions() })
    private val answers = ArrayDeque<CompletableDeferred<SduiApiResponse>>()
    private val rejected = mutableListOf<String?>()
    private lateinit var controller: SduiActionController

    private fun show(body: String) {
        val screen = blueprint.decodeScreen("""{"body":$body}""")
        compose.setContent {
            val scope = rememberCoroutineScope()
            controller = remember {
                SduiActionController(
                    scope,
                    { ActionResult.NotHandled },
                    blueprint,
                    { CompletableDeferred<SduiApiResponse>().also(answers::add).await() },
                    onPatchRejected = { id, _ -> rejected += id },
                )
            }
            ProvideSduiActions(controller) {
                BlueprintRenderer(screen, blueprint, onActionEvent = controller::onActionEvent)
            }
        }
    }

    private fun button(id: String, text: String, endpoint: String = "api/$id") =
        """{"type":"button","id":"$id","text":"$text","action":{"type":"api_call","method":"POST","endpoint":"$endpoint"}}"""

    private fun tap(text: String, vararg patch: Pair<String, String>) {
        compose.onNodeWithText(text).performClick()
        compose.onNodeWithText(text).assertIsNotEnabled()
        val entries = patch.joinToString(",") { (id, node) -> """{"id":"$id","node":$node}""" }
        compose.runOnIdle { answers.removeFirst().complete(SduiApiResponse(200, body = """{"patch":[$entries]}""")) }
        compose.waitForIdle()
    }

    @Test
    fun aButtonInALazyListIsReplacedAndWorksAgain() {
        show("""{"type":"list","children":[${button("a", "Add")}]}""")
        tap("Add", "a" to button("a", "Remove", "api/a/remove"))
        compose.onNodeWithText("Remove").assertIsDisplayed()
        tap("Remove", "a" to button("a", "Add"))
        compose.onNodeWithText("Add").assertIsDisplayed()
    }

    @Test
    fun aLaterPatchOfAParentWinsOverAnEarlierOneOfItsChild() {
        val column = { text: String -> """{"type":"column","id":"c","children":[${button("a", text)}]}""" }
        show("""{"type":"column","children":[${column("One")},${button("go", "Go")}]}""")
        tap("One", "a" to button("a", "Two"))
        tap("Go", "c" to column("Three"))
        compose.onNodeWithText("Three").assertIsDisplayed()
        tap("Three", "a" to button("a", "Four"))
        compose.onNodeWithText("Four").assertIsDisplayed()
    }

    @Test
    fun aPatchContainingItsOwnIdDoesNotRecurse() {
        show("""{"type":"column","id":"c","children":[${button("a", "Go")}]}""")
        tap("Go", "c" to """{"type":"column","id":"c","children":[{"type":"column","id":"c","children":[${button("b", "In")}]}]}""")
        compose.onNodeWithText("In").assertIsDisplayed()
    }

    @Test
    fun aPatchOfAnotherTypeKeepsTheOldNodeAndIsReported() {
        show(button("a", "Go"))
        tap("Go", "a" to """{"type":"text","id":"a","text":"nope"}""")
        compose.onNodeWithText("Go").assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf<String?>("a"), rejected) }
    }
}
