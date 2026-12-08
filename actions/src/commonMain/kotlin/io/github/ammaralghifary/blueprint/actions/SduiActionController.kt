package io.github.ammaralghifary.blueprint.actions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshots.Snapshot
import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.model.ActionEvent
import io.github.ammaralghifary.blueprint.model.ActionStatus
import io.github.ammaralghifary.blueprint.model.SduiAction
import io.github.ammaralghifary.blueprint.model.SduiComponent
import io.github.ammaralghifary.blueprint.model.SduiIdentifiable
import io.github.ammaralghifary.blueprint.model.UnknownComponent
import io.github.ammaralghifary.blueprint.render.LocalSduiActionContext
import io.github.ammaralghifary.blueprint.render.LocalSduiPatchSource
import io.github.ammaralghifary.blueprint.render.SduiActionContext
import io.github.ammaralghifary.blueprint.render.SduiPatch
import io.github.ammaralghifary.blueprint.render.SduiPatchSource
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Runs actions through a [SduiActionHandler] and remembers how each one is doing, plus the state
 * written by `set_state`. Pass [onActionEvent] to `BlueprintRenderer` and wrap it in
 * [ProvideSduiActions]:
 *
 * ```
 * val scope = rememberCoroutineScope()
 * val controller = remember { SduiActionController(scope, handler) }
 * ProvideSduiActions(controller) {
 *     BlueprintRenderer(screen, blueprint, onActionEvent = controller::onActionEvent)
 * }
 * ```
 *
 * One action goes through these states:
 * - dispatched: [ActionStatus.Running]. While it is, dispatching an equal action does nothing here.
 * - the handler returns [ActionResult.Done] or [ActionResult.Failed], or throws (Failed): it keeps
 *   that status until it is dispatched again or [reset] is called.
 * - the handler returns [ActionResult.NotHandled]: a [SetStateAction] is applied and becomes
 *   [ActionStatus.Done]; anything else goes back to [ActionStatus.Idle] and nothing happens.
 * - [scope] is cancelled: [ActionStatus.Idle].
 *
 * Actions that are equal share one status, because the payload carries no node id yet. An action class
 * of your own should therefore be a data class. Nothing is persisted and nothing is logged. Use one
 * controller from the UI thread.
 *
 * @author Ammar Al Ghifary
 */
public class SduiActionController(
    /** Handlers run in this scope; cancelling it cancels them. */
    private val scope: CoroutineScope,
    private val handler: SduiActionHandler,
    /**
     * Told when [handler] throws, so you can report it. The event and possibly the exception carry
     * payload text. If this throws too, that is ignored.
     */
    private val onHandlerError: (ActionEvent, Throwable) -> Unit = { _, _ -> },
) : SduiActionContext, SduiPatchSource {
    /**
     * A controller that also performs `api_call` and patches the screen with the answer. A 2xx response
     * may carry `{"patch": [{"id": "...", "node": {...}}]}`; each node replaces the one with that `id`.
     * An entry is skipped, and [onPatchRejected] told, when its node cannot be decoded, has another
     * `id`, or is of another type. Any other status patches nothing, fails the action and goes to
     * [onApiError]. Call [clearPatches] when you load a screen.
     */
    public constructor(
        scope: CoroutineScope,
        handler: SduiActionHandler,
        blueprint: Blueprint,
        executor: SduiApiExecutor,
        onApiError: (ActionEvent, SduiApiResponse) -> Unit = { _, _ -> },
        onPatchRejected: (nodeId: String?, reason: String) -> Unit = { _, _ -> },
        onHandlerError: (ActionEvent, Throwable) -> Unit = { _, _ -> },
    ) : this(scope, handler, onHandlerError) {
        api = Api(blueprint, executor, onApiError, onPatchRejected)
    }

    private class Api(
        val blueprint: Blueprint,
        val executor: SduiApiExecutor,
        val onError: (ActionEvent, SduiApiResponse) -> Unit,
        val onRejected: (String?, String) -> Unit,
    )

    private var api: Api? = null
    private val patches = mutableStateMapOf<String, SduiPatch>()
    private var sequence = 0L
    private var generation = 0

    private val statuses = mutableStateMapOf<SduiAction, ActionStatus>()
    private val state = mutableStateMapOf<String, JsonPrimitive>()

    /** A copy of everything `set_state` and [setState] have stored. The values are payload text. */
    public val stateValues: Map<String, JsonPrimitive> get() = state.toMap()

    override fun statusOf(action: SduiAction): ActionStatus = statuses[action] ?: ActionStatus.Idle

    override fun stateValue(key: String): JsonPrimitive? = state[key]

    /** Stores [value] under [key]; null (or JSON null) removes the key. */
    public fun setState(key: String, value: JsonPrimitive?) {
        if (value == null || value === JsonNull) state.remove(key) else state[key] = value
    }

    override fun patchFor(id: String): SduiPatch? = patches[id]

    override fun reject(id: String, patch: SduiPatch) {
        if (patches[id] !== patch) return
        patches.remove(id)
        rejected(id, "The node is of another type")
    }

    /** Drops every patch, and the patches of calls still on their way. */
    public fun clearPatches() {
        generation++
        patches.clear()
    }

    /**
     * Forgets every [ActionStatus.Done] and [ActionStatus.Failed]. Actions still running stay
     * [ActionStatus.Running], and stored state is kept.
     */
    public fun reset() {
        statuses.filterValues { it != ActionStatus.Running }.keys.forEach { statuses.remove(it) }
    }

    /** Hands [event] to the handler, unless an equal action is still running or [scope] is cancelled. */
    public fun onActionEvent(event: ActionEvent) {
        val action = event.action
        if (statuses[action] == ActionStatus.Running) return
        if (!scope.isActive) {
            statuses.remove(action)
            return
        }
        statuses[action] = ActionStatus.Running
        val startedIn = generation
        // Undispatched, so a handler that does not suspend has finished before this returns.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val result = try {
                val handled = handler.handle(event)
                val api = api
                if (handled == ActionResult.NotHandled && action is ApiCallAction && api != null && isActive) {
                    call(api, event, action, startedIn)
                } else {
                    handled
                }
            } catch (e: Throwable) {
                if (e is CancellationException && !isActive) {
                    statuses.remove(action)
                    throw e
                }
                // A timeout inside the handler is also a CancellationException, but a failure here.
                fail(event, e)
                return@launch
            }
            // A handler that swallowed the cancellation did not finish its work.
            if (!isActive) {
                statuses.remove(action)
                return@launch
            }
            finish(action, result)
        }
    }

    private suspend fun call(api: Api, event: ActionEvent, action: ApiCallAction, startedIn: Int): ActionResult {
        val response = api.executor.execute(action)
        currentCoroutineContext().ensureActive()
        if (response.status !in 200..299) {
            try {
                api.onError(event, response)
            } catch (e: Exception) {
                // dropped on purpose, as in fail
            }
            return ActionResult.Failed
        }
        if (startedIn == generation) patch(api.blueprint, response.body)
        return ActionResult.Done
    }

    private fun patch(blueprint: Blueprint, body: String) {
        if (body.isBlank()) return
        // A character is at least one byte, so the first check spares encoding a huge body.
        if (body.length > MAX_PATCH_BYTES || body.encodeToByteArray().size > MAX_PATCH_BYTES) return rejected(null, "The response is too large")
        val root = blueprint.parseJson(body) as? JsonObject ?: return rejected(null, "The response is not a JSON object")
        val sent = root["patch"] ?: return
        val entries = sent as? JsonArray ?: return rejected(null, "patch is not an array")
        if (entries.size > MAX_PATCH_ENTRIES) return rejected(null, "The response has too many patch entries")

        val accepted = LinkedHashMap<String, SduiComponent>()
        for (entry in entries) {
            val id = ((entry as? JsonObject)?.get("id") as? JsonPrimitive)?.takeIf { it.isString }?.content
            val raw = (entry as? JsonObject)?.get("node")
            if (id == null || raw == null) {
                rejected(id, "An entry needs a string id and a node")
                continue
            }
            val node = blueprint.decodeNode(raw)
            val previous = accepted[id] ?: patches[id]?.node
            when {
                node is UnknownComponent -> rejected(id, "The node could not be decoded")
                (node as? SduiIdentifiable)?.id != id -> rejected(id, "The node has another id")
                previous != null && previous::class != node::class -> rejected(id, "The node is of another type")
                else -> accepted[id] = node
            }
        }
        // One snapshot, so no frame shows half a response.
        // One sequence for the whole response, so its entries cannot nest into each other.
        val arrived = ++sequence
        Snapshot.withMutableSnapshot {
            accepted.forEach { (id, node) -> patches[id] = SduiPatch(node, arrived) }
        }
    }

    private fun rejected(id: String?, reason: String) {
        try {
            api?.onRejected?.invoke(id, reason)
        } catch (e: Exception) {
            // dropped on purpose, as in fail
        }
    }

    private fun finish(action: SduiAction, result: ActionResult) {
        when (result) {
            ActionResult.Done -> statuses[action] = ActionStatus.Done
            ActionResult.Failed -> statuses[action] = ActionStatus.Failed
            ActionResult.NotHandled -> if (action is SetStateAction) {
                setState(action.key, action.value)
                statuses[action] = ActionStatus.Done
            } else {
                statuses.remove(action)
            }
        }
    }

    private fun fail(event: ActionEvent, error: Throwable) {
        statuses[event.action] = ActionStatus.Failed
        try {
            onHandlerError(event, error)
        } catch (e: Exception) {
            // dropped on purpose: an error reporter must not take the scope down
        }
    }
}

private const val MAX_PATCH_BYTES = 1_048_576
private const val MAX_PATCH_ENTRIES = 50

/** Makes [controller] the action context and patch source of [content]. */
@Composable
public fun ProvideSduiActions(controller: SduiActionController, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalSduiActionContext provides controller,
        LocalSduiPatchSource provides controller,
        content = content,
    )
}
