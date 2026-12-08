package io.github.ammaralghifary.blueprint.render

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import io.github.ammaralghifary.blueprint.model.SduiComponent

/**
 * A replacement for the node whose `id` it was filed under.
 *
 * @author Ammar Al Ghifary
 */
public class SduiPatch(
    /** What to draw instead. It is used only when it has the same class as the node it replaces. */
    public val node: SduiComponent,
    /**
     * Above zero, and higher for newer patches; patches that arrived together share one. Inside a patched
     * node only newer patches apply: a later patch of a parent wins over an earlier patch of its child, and
     * one response cannot chain patches into each other.
     */
    public val sequence: Long,
)

/**
 * Where the renderer looks for nodes to replace, by `id`. `blueprint-actions` provides one.
 *
 * @author Ammar Al Ghifary
 */
public interface SduiPatchSource {
    /** The patch for [id], or null. Back it with Compose snapshot state so the node recomposes. */
    public fun patchFor(id: String): SduiPatch?

    /** Told that [patch] was not used because its node is of another type than the node named [id]. */
    public fun reject(id: String, patch: SduiPatch)
}

/** The [SduiPatchSource] of the surrounding tree, or null (the default) when nothing is patched. */
public val LocalSduiPatchSource: ProvidableCompositionLocal<SduiPatchSource?> = staticCompositionLocalOf { null }
