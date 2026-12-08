package io.github.ammaralghifary.blueprint.model

/**
 * A component the server can name with an `id`, unique per screen. Separate from [SduiComponent] so
 * components compiled against an older release keep working.
 *
 * @author Ammar Al Ghifary
 */
public interface SduiIdentifiable {
    /** The `id` the server sent, or null. */
    public val id: String?
}

internal val SduiComponent.nodeId: String? get() = (this as? SduiIdentifiable)?.id
