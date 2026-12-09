package io.github.ammaralghifary.blueprint.actions

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.runtime.remember
import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.defaults.DefaultSduiRegistry
import io.github.ammaralghifary.blueprint.model.DecodeError
import io.github.ammaralghifary.blueprint.model.DecodeErrorKind
import io.github.ammaralghifary.blueprint.registry.sduiRegistry
import io.github.ammaralghifary.blueprint.render.BlueprintRenderer
import io.github.ammaralghifary.blueprint.render.LocalSduiPatchSource
import io.github.ammaralghifary.blueprint.render.SduiPatch
import io.github.ammaralghifary.blueprint.render.SduiPatchSource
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

    private val errors = mutableListOf<DecodeError>()
    private val blueprint = Blueprint(
        sduiRegistry { include(DefaultSduiRegistry); sduiActions() },
        onDecodeError = { errors += it },
    )
    private val answers = ArrayDeque<CompletableDeferred<SduiApiResponse>>()
    private val rejected = mutableListOf<String?>()
    private lateinit var controller: SduiActionController

    private fun show(body: String, topBar: String? = null) {
        val root = if (topBar == null) "" else """"top_bar":$topBar,"""
        val screen = blueprint.decodeScreen("""{$root"body":$body}""")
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
    fun anIconButtonInTheRootTopBarIsReplaced() {
        val favorite = { description: String ->
            """{"type":"icon_button","id":"fav","icon":"favorite","content_description":"$description",
                "action":{"type":"api_call","method":"POST","endpoint":"api/favorite"}}"""
        }
        show("""{"type":"column"}""", topBar = """{"type":"top_bar","actions":[${favorite("Add")}]}""")
        compose.onNodeWithContentDescription("Add").performClick()
        compose.runOnIdle {
            answers.removeFirst().complete(SduiApiResponse(200, body = """{"patch":[{"id":"fav","node":${favorite("Remove")}}]}"""))
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Remove").assertIsDisplayed()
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

    /** Entry i is a node 45 columns deep that holds the id of entry i + 1. */
    private fun chain(i: Int): String {
        var node = """{"type":"column","id":"e${i + 1}","children":[]}"""
        repeat(44) { node = """{"type":"column","children":[$node]}""" }
        return """{"type":"column","id":"e$i","children":[$node]}"""
    }

    @Test
    fun entriesOfOneResponseDoNotChain() {
        show("""{"type":"column","children":[{"type":"column","id":"e0"},${button("go", "Go")}]}""")
        tap("Go", *Array(50) { "e$it" to chain(it) })
        compose.runOnIdle {
            assertEquals(emptyList<String?>(), rejected)
            assertEquals(emptyList<DecodeError>(), errors)
        }
    }

    @Test
    fun chainedPatchesStopAtTheDepthLimitAndReportOnce() {
        val patches = (0 until 50).associate {
            "e$it" to SduiPatch(blueprint.decodeNode(blueprint.parseJson(chain(it))!!), it + 1L)
        }
        val source = object : SduiPatchSource {
            override fun patchFor(id: String) = patches[id]
            override fun reject(id: String, patch: SduiPatch) = Unit
        }
        val screen = blueprint.decodeScreen("""{"body":{"type":"column","id":"e0"}}""")
        compose.setContent {
            CompositionLocalProvider(LocalSduiPatchSource provides source) { BlueprintRenderer(screen, blueprint) }
        }
        compose.runOnIdle { assertEquals(listOf(DecodeErrorKind.InvalidPayload), errors.map { it.kind }) }
    }

    @Test
    fun aPatchOfAnotherTypeKeepsTheOldNodeAndIsReported() {
        show(button("a", "Go"))
        tap("Go", "a" to """{"type":"text","id":"a","text":"nope"}""")
        compose.onNodeWithText("Go").assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf<String?>("a"), rejected) }
    }
}
