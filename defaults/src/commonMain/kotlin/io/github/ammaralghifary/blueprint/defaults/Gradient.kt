package io.github.ammaralghifary.blueprint.defaults

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import io.github.ammaralghifary.blueprint.model.SduiComponent
import io.github.ammaralghifary.blueprint.model.SduiIdentifiable
import io.github.ammaralghifary.blueprint.model.SduiModifier
import io.github.ammaralghifary.blueprint.modifier.LocalSduiColorResolver
import io.github.ammaralghifary.blueprint.modifier.toColorOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * `gradient`: a linear gradient, usually a scrim over an image. In a `box` it covers the box unless
 * `modifier` gives it a size; elsewhere it needs one. [direction] is `vertical` (top to bottom, the default)
 * or `horizontal` (start to end). With fewer than two [stops], or a colour that does not resolve, it draws
 * nothing.
 *
 * @author Ammar Al Ghifary
 */
@Serializable
public data class SduiGradient(
    val direction: String? = null,
    val stops: List<SduiGradientStop> = emptyList(),
    override val modifier: SduiModifier? = null,
    @SerialName("id") override val id: String? = null,
) : SduiComponent, SduiIdentifiable

/**
 * One colour of a `gradient`: [color] (hex or `@role`) at [offset] from 0 to 1, its opacity multiplied
 * by [alpha].
 *
 * @author Ammar Al Ghifary
 */
@Serializable
public data class SduiGradientStop(
    val offset: Float,
    val color: String,
    val alpha: Float = 1f,
)

@Composable
internal fun RenderGradient(c: SduiGradient, mod: Modifier) {
    val resolver = LocalSduiColorResolver.current
    val stops = c.stops.sortedBy { it.offset }.mapNotNull { stop ->
        stop.color.toColorOrNull(resolver)?.let {
            stop.offset.coerceIn(0f, 1f) to it.copy(alpha = it.alpha * stop.alpha.coerceIn(0f, 1f))
        }
    }
    if (stops.size < 2 || stops.size < c.stops.size) {
        Spacer(mod)
        return
    }
    val colorStops = stops.toTypedArray()
    val brush = if (c.direction == "horizontal") {
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        Brush.horizontalGradient(
            *colorStops,
            startX = if (rtl) Float.POSITIVE_INFINITY else 0f,
            endX = if (rtl) 0f else Float.POSITIVE_INFINITY,
        )
    } else {
        Brush.verticalGradient(*colorStops)
    }
    Spacer(mod.background(brush))
}
