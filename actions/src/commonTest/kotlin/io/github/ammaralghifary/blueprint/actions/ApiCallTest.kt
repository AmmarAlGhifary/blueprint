package io.github.ammaralghifary.blueprint.actions

import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.model.ActionEvent
import io.github.ammaralghifary.blueprint.model.ActionStatus
import io.github.ammaralghifary.blueprint.model.SduiAction
import io.github.ammaralghifary.blueprint.model.SduiComponent
import io.github.ammaralghifary.blueprint.model.SduiIdentifiable
import io.github.ammaralghifary.blueprint.model.SduiModifier
import io.github.ammaralghifary.blueprint.model.UnknownAction
import io.github.ammaralghifary.blueprint.registry.sduiRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable

/** @author Ammar Al Ghifary */
class ApiCallTest {
    @Serializable
    data class Label(
        val text: String = "",
        val action: SduiAction? = null,
        override val modifier: SduiModifier? = null,
        override val id: String? = null,
    ) : SduiComponent, SduiIdentifiable

    @Serializable
    data class Other(override val modifier: SduiModifier? = null, override val id: String? = null) :
        SduiComponent, SduiIdentifiable

    private val blueprint = Blueprint(
        sduiRegistry {
            component<Label>("label") { _, _, _ -> }
            component<Other>("other") { _, _, _ -> }
            sduiActions()
        },
    )
    private val call = ApiCallAction("POST", "api/favorite")
    private val rejected = mutableListOf<String?>()
    private val errors = mutableListOf<SduiApiResponse>()

    private fun event(action: SduiAction = call) = ActionEvent(action, Label())

    private fun CoroutineScope.controller(
        handled: ActionResult = ActionResult.NotHandled,
        executor: SduiApiExecutor,
    ) = SduiActionController(
        this,
        { handled },
        blueprint,
        executor,
        onApiError = { _, response -> errors += response },
        onPatchRejected = { id, _ -> rejected += id },
    )

    private fun entry(id: String, node: String = """{"type":"label","id":"$id","text":"new"}""") =
        """{"id":"$id","node":$node}"""

    private fun ok(vararg entries: String) =
        SduiApiResponse(200, body = """{"extra":1,"patch":[${entries.joinToString(",")}]}""")

    private fun run(response: SduiApiResponse, block: (SduiActionController) -> Unit) = runTest(UnconfinedTestDispatcher()) {
        val controller = controller { response }
        controller.onActionEvent(event())
        block(controller)
    }

    @Test
    fun aSuccessfulAnswerPatchesById() = run(ok(entry("a"), entry("b"))) {
        assertEquals("new", assertIs<Label>(it.patchFor("a")?.node).text)
        assertEquals(it.patchFor("a")!!.sequence, it.patchFor("b")!!.sequence)
        assertEquals(ActionStatus.Done, it.statusOf(call))
        assertTrue(rejected.isEmpty())
    }

    @Test
    fun badEntriesAreSkippedAndReported() = run(
        ok(
            entry("wrongId", """{"type":"label","id":"x"}"""),
            entry("unknown", """{"type":"nope","id":"unknown"}"""),
            entry("noNodeId", """{"type":"label"}"""),
            entry("good"),
            entry("good", """{"type":"other","id":"good"}"""),
        ),
    ) {
        listOf("wrongId", "unknown", "noNodeId", "x").forEach { id -> assertNull(it.patchFor(id), id) }
        assertIs<Label>(it.patchFor("good")?.node)
        assertEquals(listOf<String?>("wrongId", "unknown", "noNodeId", "good"), rejected)
    }

    @Test
    fun anotherStatusPatchesNothingAndReachesTheHost() = run(
        SduiApiResponse(401, mapOf("X-Session-Invalid" to listOf("1")), """{"patch":[${entry("a")}]}"""),
    ) {
        assertNull(it.patchFor("a"))
        assertEquals(ActionStatus.Failed, it.statusOf(call))
        assertEquals("1", errors.single().header("x-session-invalid"))
    }

    @Test
    fun oversizedAndOverlongResponsesPatchNothing() = runTest(UnconfinedTestDispatcher()) {
        val deep = "[".repeat(200) + "]".repeat(200)
        listOf(
            ok(*Array(51) { entry("a$it") }),
            SduiApiResponse(200, body = """{"patch":[${entry("a0")}],"pad":"${"x".repeat(1_100_000)}"}"""),
            SduiApiResponse(200, body = """{"patch":[${entry("a0")}],"pad":$deep}"""),
            SduiApiResponse(200, body = "not json"),
            // Under the cap in characters, over it in bytes.
            SduiApiResponse(200, body = """{"patch":[${entry("a0")}],"pad":"${"\u20ac".repeat(400_000)}"}"""),
        ).forEach { response ->
            val controller = controller { response }
            controller.onActionEvent(event())
            assertNull(controller.patchFor("a0"))
        }
        assertEquals(5, rejected.size)
    }

    @Test
    fun anAnswerFromBeforeClearPatchesIsDropped() = runTest(UnconfinedTestDispatcher()) {
        val answer = CompletableDeferred<SduiApiResponse>()
        val controller = controller { answer.await() }
        controller.onActionEvent(event())
        assertEquals(ActionStatus.Running, controller.statusOf(call))
        controller.clearPatches()
        answer.complete(ok(entry("a")))
        assertNull(controller.patchFor("a"))
        assertEquals(ActionStatus.Done, controller.statusOf(call))
    }

    @Test
    fun aHandlerThatTakesTheActionSkipsTheExecutor() = runTest(UnconfinedTestDispatcher()) {
        var calls = 0
        controller(ActionResult.Done) { calls++; ok() }.onActionEvent(event())
        assertEquals(0, calls)
    }

    @Test
    fun onlyPlainRelativeEndpointsAndKnownMethodsDecode() {
        fun decode(method: String, endpoint: String) = (
            blueprint.decodeNode(
                blueprint.parseJson(
                    """{"type":"label","action":{"type":"api_call","method":"$method","endpoint":"$endpoint"}}""",
                )!!,
            ) as Label
            ).action
        listOf("api/favorite", "api/a?x=1:2", "api/a%20b", "v1.2/x").forEach { assertIs<ApiCallAction>(decode("GET", it), it) }
        listOf(
            "", "/api", "//evil.example", "https://evil.example", "https:evil", "a//b", "a/../b", "a/%2e%2E/b",
            "a/.%2e/b", "a/%252e%252e/b", "a%25", "%2fevil", "a%5Cb", "a\\\\b", "u@evil", "a#b", " api", "a\\nb", "a\\u0000b",
        ).forEach { assertIs<UnknownAction>(decode("GET", it), it) }
        assertIs<UnknownAction>(decode("TRACE", "api"))
        assertIs<UnknownAction>(decode("post", "api"))
        assertEquals("ApiCallAction", call.toString())
    }
}
