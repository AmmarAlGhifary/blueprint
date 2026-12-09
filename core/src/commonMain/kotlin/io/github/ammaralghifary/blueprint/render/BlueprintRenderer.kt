package io.github.ammaralghifary.blueprint.render

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.model.ActionEvent
import io.github.ammaralghifary.blueprint.model.SduiAction
import io.github.ammaralghifary.blueprint.model.SduiComponent
import io.github.ammaralghifary.blueprint.model.SduiScreen
import io.github.ammaralghifary.blueprint.model.UnknownComponent
import io.github.ammaralghifary.blueprint.model.nodeId
import io.github.ammaralghifary.blueprint.modifier.LocalSduiColorResolver
import io.github.ammaralghifary.blueprint.modifier.toComposeModifier
import io.github.ammaralghifary.blueprint.registry.SduiRegistry
import kotlinx.serialization.json.JsonObject

/**
 * Renders [screen].body recursively through [blueprint]'s registry. When the screen has a
 * [SduiScreen.topBar], it is drawn above the body in a column that takes [modifier]; no Scaffold is used.
 *
 * Actions fired by components reach the host through [onActionEvent] (which also says which
 * component fired it) and [onAction] (the action alone). Both are called when both are given, so an
 * existing `onAction` keeps working; [onActionEvent] comes first in the list so a trailing lambda
 * still binds to [onAction].
 */
@Composable
public fun BlueprintRenderer(
    screen: SduiScreen,
    blueprint: Blueprint,
    modifier: Modifier = Modifier,
    onActionEvent: ((ActionEvent) -> Unit)? = null,
    onAction: (SduiAction) -> Unit = {},
) {
    val topBar = screen.topBar
    if (topBar == null) {
        BlueprintRenderer(screen.body, blueprint, modifier, onActionEvent, onAction)
    } else {
        Column(modifier) {
            BlueprintRenderer(topBar, blueprint, Modifier, onActionEvent, onAction)
            BlueprintRenderer(screen.body, blueprint, Modifier, onActionEvent, onAction)
        }
    }
}

/** Renders a single [component] subtree. Callbacks as for the [SduiScreen] overload. */
@Composable
public fun BlueprintRenderer(
    component: SduiComponent,
    blueprint: Blueprint,
    modifier: Modifier = Modifier,
    onActionEvent: ((ActionEvent) -> Unit)? = null,
    onAction: (SduiAction) -> Unit = {},
) {
    val currentOnAction by rememberUpdatedState(onAction)
    val currentOnActionEvent by rememberUpdatedState(onActionEvent)
    val scope = remember(blueprint) {
        RegistryScope(
            blueprint.registry,
            onTooDeep = { blueprint.reportTooDeep() },
            onAction = { currentOnAction(it) },
            onActionEvent = { currentOnActionEvent?.invoke(it) },
        )
    }
    scope.renderNode(component, modifier)
}

/** The sequence of the closest patched ancestor; only newer patches apply below it. */
private val LocalPatchFloor = compositionLocalOf { 0L }

/**
 * The tree-wide half: registry lookup and the host callbacks. Renderers only ever see a [NodeScope].
 *
 * @author Ammar Al Ghifary
 */
private class RegistryScope(
    private val registry: SduiRegistry,
    private val onTooDeep: () -> Unit,
    private val onAction: (SduiAction) -> Unit,
    private val onActionEvent: (ActionEvent) -> Unit,
) {
    private var reportedTooDeep = false

    /** [depth] counts composed nodes: patches can stack subtrees that were each within the decoding limit. */
    @Composable
    fun renderNode(component: SduiComponent, modifier: Modifier, depth: Int = 1) {
        if (depth > Blueprint.MAX_DEPTH) {
            tooDeep(component, modifier)
            return
        }
        val id = component.nodeId
        if (id == null) {
            draw(component, modifier, depth)
            return
        }
        val source = LocalSduiPatchSource.current
        val floor = LocalPatchFloor.current
        val patch = source?.patchFor(id)?.takeIf { it.sequence > floor }
        val usable = patch?.takeIf { it.node::class == component::class }
        if (patch != null && usable == null) {
            LaunchedEffect(patch) { source.reject(id, patch) }
        }
        // Provided for every node with an id, patched or not, so a patch does not reset remembered state.
        CompositionLocalProvider(LocalPatchFloor provides (usable?.sequence ?: floor)) {
            draw(usable?.node ?: component, modifier, depth)
        }
    }

    @Composable
    private fun draw(component: SduiComponent, modifier: Modifier, depth: Int) {
        val mod = component.modifier?.toComposeModifier(modifier, LocalSduiColorResolver.current) ?: modifier
        val registration = registry.registrationFor(component)
        if (registration != null) {
            // One scope per node position, so dispatch knows which component fired. The source is
            // refreshed on every composition: a refetch swaps the component but keeps the position.
            val scope = remember { NodeScope(this, depth) }
            scope.source = component
            registration.Render(component, mod, scope)
        } else {
            val unknown = component as? UnknownComponent
                ?: UnknownComponent(
                    component::class.simpleName,
                    JsonObject(emptyMap()),
                    component.modifier
                )
            registry.fallback(unknown, mod)
        }
    }

    @Composable
    private fun tooDeep(component: SduiComponent, modifier: Modifier) {
        LaunchedEffect(Unit) {
            if (!reportedTooDeep) {
                reportedTooDeep = true
                onTooDeep()
            }
        }
        val message = "Not rendered: nested deeper than ${Blueprint.MAX_DEPTH} nodes"
        registry.fallback(
            UnknownComponent(component::class.simpleName, JsonObject(emptyMap()), component.modifier, message),
            modifier,
        )
    }

    @Composable
    fun renderChildren(children: List<SduiComponent>, childModifier: (SduiComponent) -> Modifier, depth: Int) {
        children.forEachIndexed { index, child ->
            // The parent reads weight and alignment here, so it must see the patched node's.
            key(index, child::class) { renderNode(child, childModifier(shown(child)), depth) }
        }
    }

    @Composable
    private fun shown(component: SduiComponent): SduiComponent {
        val id = component.nodeId ?: return component
        val patch = LocalSduiPatchSource.current?.patchFor(id) ?: return component
        return if (patch.sequence > LocalPatchFloor.current && patch.node::class == component::class) patch.node else component
    }

    fun fire(action: SduiAction, source: SduiComponent) {
        onActionEvent(ActionEvent(action, source))
        onAction(action)
    }
}

/**
 * The [SduiScope] one registered component sees: rendering goes to the tree, dispatch is tagged with [source].
 *
 * @author Ammar Al Ghifary
 */
private class NodeScope(private val tree: RegistryScope, private val depth: Int) : SduiScope {
    lateinit var source: SduiComponent

    @Composable
    override fun Render(component: SduiComponent, modifier: Modifier) = tree.renderNode(component, modifier, depth + 1)

    @Composable
    override fun RenderAll(children: List<SduiComponent>, childModifier: (SduiComponent) -> Modifier) =
        tree.renderChildren(children, childModifier, depth + 1)

    override fun dispatch(action: SduiAction) = tree.fire(action, source)
}
