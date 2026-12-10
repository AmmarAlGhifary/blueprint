package io.github.ammaralghifary.blueprint.defaults

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import io.github.ammaralghifary.blueprint.model.SduiAction
import io.github.ammaralghifary.blueprint.model.SduiComponent
import io.github.ammaralghifary.blueprint.model.SduiIdentifiable
import io.github.ammaralghifary.blueprint.model.SduiModifier
import io.github.ammaralghifary.blueprint.model.SduiPadding
import io.github.ammaralghifary.blueprint.modifier.LocalSduiColorResolver
import io.github.ammaralghifary.blueprint.modifier.toColorOrNull
import io.github.ammaralghifary.blueprint.modifier.toTextStyle
import io.github.ammaralghifary.blueprint.render.SduiScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * `button`: [variant] is `filled|outlined|text` (unknown → filled); disabled when [action] is null. While
 * [io.github.ammaralghifary.blueprint.render.LocalSduiActionContext] reports the action as running it is
 * disabled too, and shows a progress indicator if that lasts.
 *
 * @author Ammar Al Ghifary
 */
@Serializable
public data class SduiButton(
    val text: String,
    val action: SduiAction? = null,
    val variant: String? = null,
    override val modifier: SduiModifier? = null,
    @SerialName("id") override val id: String? = null,
) : SduiComponent, SduiIdentifiable

/**
 * `card`: a container that dispatches [action] when tapped, except while
 * [io.github.ammaralghifary.blueprint.render.LocalSduiActionContext] reports it as running.
 *
 * @author Ammar Al Ghifary
 */
@Serializable
public data class SduiCard(
    val children: List<SduiComponent> = emptyList(),
    val action: SduiAction? = null,
    override val modifier: SduiModifier? = null,
    @SerialName("id") override val id: String? = null,
) : SduiComponent, SduiIdentifiable

@Composable
internal fun RenderButton(c: SduiButton, mod: Modifier, scope: SduiScope) {
    val onClick = { c.action?.let(scope::dispatch); Unit }
    val running = isRunning(c.action)
    val enabled = c.action != null && !running
    val showProgress = showsProgress(c.action, running)
    val label: @Composable () -> Unit = {
        if (showProgress) ButtonProgress()
        Text(c.text, style = c.modifier.toTextStyle(MaterialTheme.typography.labelLarge, LocalSduiColorResolver.current))
    }
    when (c.variant) {
        "outlined" -> OutlinedButton(onClick, mod, enabled = enabled) { label() }
        "text" -> TextButton(onClick, mod, enabled = enabled) { label() }
        else -> Button(onClick, mod, enabled = enabled) { label() }
    }
}

@Composable
internal fun RenderCard(c: SduiCard, mod: Modifier, scope: SduiScope) {
    val action = c.action
    val enabled = !isRunning(action)
    // `mod` already pads outside the card, so give that space back to it and pad the content instead.
    val padding = c.modifier?.padding?.toPaddingValues()
    val surface = if (padding == null) mod else mod.reclaim(padding)
    val clickable = if (action != null) surface.clickable(enabled = enabled) { scope.dispatch(action) } else surface

    // `mod` also draws the background and border; the card must not paint over them or differ in shape.
    val resolver = LocalSduiColorResolver.current
    val background = c.modifier?.backgroundColor.toColorOrNull(resolver)
    val bordered = c.modifier?.borderWidth != null && c.modifier.borderColor.toColorOrNull(resolver) != null
    val radius = c.modifier?.cornerRadius
    val shape = when {
        radius != null -> RoundedCornerShape(radius.safeDp())
        background != null || bordered -> RectangleShape
        else -> CardDefaults.shape
    }
    val colors = if (background == null) {
        CardDefaults.cardColors()
    } else {
        CardDefaults.cardColors(containerColor = Color.Transparent, contentColor = contentColorOn(background))
    }
    Card(clickable, shape = shape, colors = colors) {
        Column(if (padding == null) Modifier else Modifier.padding(padding)) { scope.RenderAll(c.children) }
    }
}

@Composable
private fun contentColorOn(background: Color): Color = MaterialTheme.colorScheme.contentColorFor(background).takeOrElse {
    val opaque = background.compositeOver(MaterialTheme.colorScheme.surface)
    if (opaque.luminance() > 0.5f) Color.Black else Color.White
}

private fun SduiPadding.toPaddingValues() = PaddingValues(
    start = resolvedStart.safeDp(),
    top = resolvedTop.safeDp(),
    end = resolvedEnd.safeDp(),
    bottom = resolvedBottom.safeDp(),
)

// The same bounds as the core modifier mapping.
private fun Int.safeDp(): Dp = coerceIn(0, 16_384).dp

/** The inverse of [Modifier.padding]: what follows measures and draws over the padded area as well. */
private fun Modifier.reclaim(padding: PaddingValues): Modifier = layout { measurable, constraints ->
    val left = padding.calculateLeftPadding(layoutDirection).roundToPx()
    val start = padding.calculateStartPadding(layoutDirection).roundToPx()
    val top = padding.calculateTopPadding().roundToPx()
    val horizontal = left + padding.calculateRightPadding(layoutDirection).roundToPx()
    val vertical = top + padding.calculateBottomPadding().roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal, vertical))
    val width = (placeable.width - horizontal).coerceAtLeast(0)
    val height = (placeable.height - vertical).coerceAtLeast(0)
    layout(width, height) { placeable.placeRelative(-start, -top) }
}
