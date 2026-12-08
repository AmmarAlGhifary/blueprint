package io.github.ammaralghifary.blueprint.modifier

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Turns a theme role such as `on_surface` (sent by the server as `"@on_surface"`) into a [Color].
 * Return null for a role you do not know; the colour field is then ignored.
 *
 * @author Ammar Al Ghifary
 */
public fun interface SduiColorResolver {
    public fun resolve(role: String): Color?
}

/**
 * The resolver the renderer and the stock components use. Without one, every `"@role"` colour is ignored.
 * `blueprint-defaults` installs a Material 3 one with `ProvideMaterialColorRoles`.
 */
public val LocalSduiColorResolver: ProvidableCompositionLocal<SduiColorResolver?> = compositionLocalOf { null }
