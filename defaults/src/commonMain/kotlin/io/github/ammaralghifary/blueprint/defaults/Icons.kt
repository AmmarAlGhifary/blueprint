package io.github.ammaralghifary.blueprint.defaults

import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.ammaralghifary.blueprint.model.SduiAction
import io.github.ammaralghifary.blueprint.model.SduiComponent
import io.github.ammaralghifary.blueprint.model.SduiIdentifiable
import io.github.ammaralghifary.blueprint.model.SduiModifier
import io.github.ammaralghifary.blueprint.modifier.LocalSduiColorResolver
import io.github.ammaralghifary.blueprint.modifier.toColorOrNull
import io.github.ammaralghifary.blueprint.render.SduiScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Icons your app adds to the stock `icon` and `icon_button`, by the name a payload uses. A name that is
 * also a stock one replaces it.
 *
 * ```
 * CompositionLocalProvider(LocalSduiIcons provides mapOf("logo" to Logo)) { BlueprintRenderer(…) }
 * ```
 */
public val LocalSduiIcons: ProvidableCompositionLocal<Map<String, ImageVector>> =
    staticCompositionLocalOf { emptyMap() }

/**
 * `icon`: the icon called [icon], 24dp unless [modifier] sizes it, in [tint] (hex or a theme role
 * such as `"@primary"`) or the surrounding content colour. An unknown name draws nothing; a null [contentDescription] marks it decorative.
 *
 * @author Ammar Al Ghifary
 */
@Serializable
public data class SduiIcon(
    val icon: String,
    @SerialName("content_description") val contentDescription: String? = null,
    val tint: String? = null,
    override val modifier: SduiModifier? = null,
    @SerialName("id") override val id: String? = null,
) : SduiComponent, SduiIdentifiable

/**
 * `icon_button`: a button showing the icon called [icon], disabled like `button`: without an [action] and
 * while it runs. [tint] applies while it is enabled. An unknown name draws nothing, button included.
 *
 * @author Ammar Al Ghifary
 */
@Serializable
public data class SduiIconButton(
    val icon: String,
    @SerialName("content_description") val contentDescription: String,
    val action: SduiAction? = null,
    val tint: String? = null,
    override val modifier: SduiModifier? = null,
    @SerialName("id") override val id: String? = null,
) : SduiComponent, SduiIdentifiable

@Composable
internal fun RenderIcon(c: SduiIcon, mod: Modifier) {
    val vector = iconNamed(c.icon) ?: return
    Icon(vector, c.contentDescription, mod, tint = c.tint.toColorOrNull(LocalSduiColorResolver.current) ?: LocalContentColor.current)
}

@Composable
internal fun RenderIconButton(c: SduiIconButton, mod: Modifier, scope: SduiScope) {
    val vector = iconNamed(c.icon) ?: return
    val running = isRunning(c.action)
    val enabled = c.action != null && !running
    val showProgress = showsProgress(c.action, running)
    IconButton({ c.action?.let(scope::dispatch) }, mod, enabled = enabled) {
        if (showProgress) {
            CircularProgressIndicator(
                Modifier.size(18.dp).semantics { contentDescription = c.contentDescription },
                color = LocalContentColor.current,
                strokeWidth = 2.dp,
            )
        } else {
            val tint = if (enabled) c.tint.toColorOrNull(LocalSduiColorResolver.current) else null
            Icon(vector, c.contentDescription, tint = tint ?: LocalContentColor.current)
        }
    }
}

/** The host's icon of that name, else the stock one, else null. */
@Composable
internal fun iconNamed(name: String): ImageVector? {
    val own = LocalSduiIcons.current
    val canonical = iconAliases[name] ?: name
    return own[name] ?: own[canonical] ?: stockIcons[canonical]?.value
}

private val iconAliases = mapOf("back" to "arrow_back")

internal val stockIcons: Map<String, Lazy<ImageVector>> = stockIconData.mapValues { (name, data) ->
    lazy {
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = data.autoMirror)
            .addPath(addPathNodes(data.path), fill = SolidColor(Color.Black))
            .build()
    }
}
