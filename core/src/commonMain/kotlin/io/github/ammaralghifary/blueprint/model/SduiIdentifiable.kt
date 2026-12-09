package io.github.ammaralghifary.blueprint.model

/**
 * A component the server can name with an `id`, unique per screen. Separate from [SduiComponent] so
 * components compiled against an older release keep working.
 *
 * Opting in also changes how a malformed optional field is treated: an optional, nullable object of plain
 * values whose JSON does not match its descriptor is dropped before decoding and reported as
 * [DecodeErrorKind.FieldIgnored]. A field that relies on a lenient or shorthand serializer of its own (such
 * as a `JsonTransformingSerializer` accepting `"pad": 5`) is therefore dropped too: send the full object, or
 * do not implement this interface on that model.
 *
 * @author Ammar Al Ghifary
 */
public interface SduiIdentifiable {
    /** The `id` the server sent, or null. */
    public val id: String?
}

internal val SduiComponent.nodeId: String? get() = (this as? SduiIdentifiable)?.id
