package io.github.ammaralghifary.blueprint.defaults

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import io.github.ammaralghifary.blueprint.model.SduiComponent
import io.github.ammaralghifary.blueprint.model.SduiIdentifiable
import io.github.ammaralghifary.blueprint.model.SduiModifier
import io.github.ammaralghifary.blueprint.modifier.LocalSduiColorResolver
import io.github.ammaralghifary.blueprint.modifier.toColorOrNull
import io.github.ammaralghifary.blueprint.render.SduiScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Whether the stock `top_bar` shows its `navigation_icon`. Provide false where the system already offers
 * the way back, for example under gesture navigation.
 */
public val LocalSduiShowNavigationIcon: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { true }

/**
 * `top_bar`: an app bar, usually sent as the screen's `top_bar` so that it stays put while the body
 * scrolls. [alignment] places the [title]: `start|center` (unknown → start). [backgroundColor] and
 * [contentColor] take hex or a theme role such as `"@surface"`. It pads for the status bar.
 *
 * @author Ammar Al Ghifary
 */
@Serializable
public data class SduiTopBar(
    val title: SduiComponent? = null,
    @SerialName("navigation_icon") val navigationIcon: SduiComponent? = null,
    val actions: List<SduiComponent> = emptyList(),
    val alignment: String? = null,
    @SerialName("background_color") val backgroundColor: String? = null,
    @SerialName("content_color") val contentColor: String? = null,
    override val modifier: SduiModifier? = null,
    @SerialName("id") override val id: String? = null,
) : SduiComponent, SduiIdentifiable

@Composable
internal fun RenderTopBar(c: SduiTopBar, mod: Modifier, scope: SduiScope) {
    val resolver = LocalSduiColorResolver.current
    val background = c.backgroundColor.toColorOrNull(resolver) ?: MaterialTheme.colorScheme.surface
    val content = c.contentColor.toColorOrNull(resolver)
        ?: contentColorFor(background).takeOrElse { MaterialTheme.colorScheme.onSurface }
    Surface(mod.fillMaxWidth(), color = background, contentColor = content) {
        TopBarLayout(
            centered = c.alignment == "center",
            modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars).heightIn(min = 64.dp).padding(horizontal = 4.dp),
            navigation = { if (LocalSduiShowNavigationIcon.current) c.navigationIcon?.let { scope.Render(it) } },
            title = { c.title?.let { scope.Render(it) } },
            actions = { scope.RenderAll(c.actions) },
        )
    }
}

// A centred title is centred on the bar, not on the room left between the two sides.
@Composable
private fun TopBarLayout(
    centered: Boolean,
    modifier: Modifier,
    navigation: @Composable () -> Unit,
    title: @Composable () -> Unit,
    actions: @Composable () -> Unit,
) {
    Layout(
        contents = listOf(
            { Box { navigation() } },
            { Row(verticalAlignment = Alignment.CenterVertically) { actions() } },
            { Box(Modifier.padding(horizontal = 12.dp)) { title() } },
        ),
        modifier = modifier,
    ) { (navigationMeasurables, actionMeasurables, titleMeasurables), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val start = navigationMeasurables.single().measure(loose)
        val end = actionMeasurables.single().measure(loose)
        val side = maxOf(start.width, end.width)
        val room = if (!constraints.hasBoundedWidth) {
            Constraints.Infinity
        } else {
            (constraints.maxWidth - if (centered) side * 2 else start.width + end.width).coerceAtLeast(0)
        }
        val middle = titleMeasurables.single().measure(loose.copy(maxWidth = room))
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else start.width + middle.width + end.width
        val height = constraints.constrainHeight(maxOf(start.height, middle.height, end.height))
        layout(width, height) {
            start.placeRelative(0, (height - start.height) / 2)
            end.placeRelative(width - end.width, (height - end.height) / 2)
            middle.placeRelative(if (centered) (width - middle.width) / 2 else start.width, (height - middle.height) / 2)
        }
    }
}
