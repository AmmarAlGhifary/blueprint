package io.github.ammaralghifary.blueprint.defaults

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import io.github.ammaralghifary.blueprint.model.SduiAction
import io.github.ammaralghifary.blueprint.model.SduiComponent
import io.github.ammaralghifary.blueprint.model.SduiIdentifiable
import io.github.ammaralghifary.blueprint.model.SduiModifier
import io.github.ammaralghifary.blueprint.model.SduiPadding
import io.github.ammaralghifary.blueprint.model.SduiSize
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
    val slot = remember { CardSlot() }
    val surface = if (padding == null) mod else slot.record().then(mod).reclaim(padding, c.modifier, slot)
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
    val default = CardDefaults.cardColors()
    val colors = when {
        background == null -> default
        // Mostly see-through: what is behind decides legibility, and that is unknown here.
        background.alpha < 0.5f ->
            CardDefaults.cardColors(containerColor = Color.Transparent, contentColor = default.contentColor)
        else -> CardDefaults.cardColors(containerColor = Color.Transparent, contentColor = contentColorOn(background))
    }
    Card(clickable, shape = shape, colors = colors) {
        Column(if (padding == null) Modifier else Modifier.padding(padding)) { scope.RenderAll(c.children) }
    }
}

@Composable
private fun contentColorOn(background: Color): Color = MaterialTheme.colorScheme.contentColorFor(background).takeOrElse {
    val opaque = background.compositeOver(MaterialTheme.colorScheme.surface)
    // Above this luminance black has the higher WCAG contrast, below it white.
    if (opaque.luminance() > 0.179f) Color.Black else Color.White
}

private fun SduiPadding.toPaddingValues() = PaddingValues(
    start = resolvedStart.safeDp(),
    top = resolvedTop.safeDp(),
    end = resolvedEnd.safeDp(),
    bottom = resolvedBottom.safeDp(),
)

// The same bounds as the core modifier mapping.
private fun Int.safeDp(): Dp = coerceIn(0, 16_384).dp

/** The constraints the card's modifier chain started with, handed from [record] to [reclaim]. */
private class CardSlot {
    var incoming = Constraints()

    fun record(): Modifier = Modifier.layout { measurable, constraints ->
        incoming = constraints
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
}

/**
 * The inverse of [Modifier.padding]: what follows measures and draws over the padded area as well.
 * A padding that does not fit leaves nothing to add back to, so the result is also capped to what
 * [modifier]'s margin and size leave of [slot].
 */
private fun Modifier.reclaim(padding: PaddingValues, modifier: SduiModifier?, slot: CardSlot): Modifier =
    layout { measurable, constraints ->
        val start = padding.calculateStartPadding(layoutDirection).roundToPx()
        val horizontal = start + padding.calculateEndPadding(layoutDirection).roundToPx()
        val top = padding.calculateTopPadding().roundToPx()
        val vertical = top + padding.calculateBottomPadding().roundToPx()
        val margin = modifier?.margin
        val maxWidth = grownMax(
            constraints.maxWidth,
            horizontal,
            slot.incoming.maxWidth,
            (margin?.resolvedStart?.safeDp()?.roundToPx() ?: 0) + (margin?.resolvedEnd?.safeDp()?.roundToPx() ?: 0),
            modifier?.width?.exactDp()?.roundToPx(),
        )
        val maxHeight = grownMax(
            constraints.maxHeight,
            vertical,
            slot.incoming.maxHeight,
            (margin?.resolvedTop?.safeDp()?.roundToPx() ?: 0) + (margin?.resolvedBottom?.safeDp()?.roundToPx() ?: 0),
            modifier?.height?.exactDp()?.roundToPx(),
        )
        val grown = Constraints.fitPrioritizingWidth(
            minWidth = (constraints.minWidth + horizontal).coerceAtMost(maxWidth),
            maxWidth = maxWidth,
            minHeight = (constraints.minHeight + vertical).coerceAtMost(maxHeight),
            maxHeight = maxHeight,
        )
        val placeable = measurable.measure(grown)
        val width = constraints.constrainWidth(placeable.width - horizontal)
        val height = constraints.constrainHeight(placeable.height - vertical)
        layout(width, height) { placeable.placeRelative(-start, -top) }
    }

private fun grownMax(max: Int, padding: Int, incoming: Int, margin: Int, exact: Int?): Int {
    if (max == Constraints.Infinity) return max
    var slot = if (incoming == Constraints.Infinity) incoming else (incoming - margin).coerceAtLeast(0)
    if (exact != null) slot = minOf(slot, exact)
    return minOf(max + padding, slot)
}

private fun SduiSize.exactDp(): Dp? = if (type == "exact") value?.safeDp() else null
