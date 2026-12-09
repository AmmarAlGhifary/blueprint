package io.github.ammaralghifary.blueprint.defaults

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import io.github.ammaralghifary.blueprint.model.SduiComponent
import io.github.ammaralghifary.blueprint.model.SduiIdentifiable
import io.github.ammaralghifary.blueprint.model.SduiModifier
import io.github.ammaralghifary.blueprint.modifier.LocalSduiColorResolver
import io.github.ammaralghifary.blueprint.modifier.toColorOrNull
import io.github.ammaralghifary.blueprint.modifier.toTextStyle
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * `text`: a run of text. [style] is `display|headline|title|body|label` (unknown → body), [align] is
 * `start|center|end`, and [maxLines] truncates with an ellipsis.
 *
 * @author Ammar Al Ghifary
 */
@Serializable
public data class SduiText(
    val text: String,
    val style: String? = null,
    @SerialName("max_lines") val maxLines: Int? = null,
    val align: String? = null,
    override val modifier: SduiModifier? = null,
    @SerialName("id") override val id: String? = null,
) : SduiComponent, SduiIdentifiable

/**
 * `image`: a remote image. [scale] is `fit|crop|fill` (unknown → fit); a null [contentDescription]
 * marks it decorative. [aspectRatio] is width over height, ignored outside 0.1..10. [shape] `circle` clips to
 * a circle (square unless [aspectRatio] says otherwise); round corners with `modifier.corner_radius`.
 * [fallback] is shown when [url] is null or blank or fails to load, [placeholderColor] (hex or `@role`) while
 * it loads.
 *
 * @author Ammar Al Ghifary
 */
@Serializable
public data class SduiImage(
    val url: String? = null,
    @SerialName("content_description") val contentDescription: String? = null,
    val scale: String? = null,
    override val modifier: SduiModifier? = null,
    @SerialName("aspect_ratio") val aspectRatio: Float? = null,
    val shape: String? = null,
    val fallback: SduiImageFallback? = null,
    @SerialName("placeholder_color") val placeholderColor: String? = null,
    @SerialName("id") override val id: String? = null,
) : SduiComponent, SduiIdentifiable

/**
 * What an `image` shows without a picture: [text] as sent, or else the icon named [icon], on [color]
 * (hex or `@role`).
 *
 * @author Ammar Al Ghifary
 */
@Serializable
public data class SduiImageFallback(
    val color: String? = null,
    val text: String? = null,
    val icon: String? = null,
)

@Composable
internal fun RenderText(c: SduiText, mod: Modifier) {
    val lines = c.maxLines?.coerceAtLeast(1)
    Text(
        text = c.text,
        modifier = mod,
        style = c.modifier.toTextStyle(MaterialTheme.typography.forRole(c.style), LocalSduiColorResolver.current),
        textAlign = textAlignOf(c.align),
        maxLines = lines ?: Int.MAX_VALUE,
        overflow = if (lines != null) TextOverflow.Ellipsis else TextOverflow.Clip,
    )
}

// Far outside this, the other side no longer fits in layout Constraints, which throws.
private val ASPECT_RATIOS = 0.1f..10f

@Composable
internal fun RenderImage(c: SduiImage, mod: Modifier) {
    val circle = c.shape == "circle"
    val ratio = c.aspectRatio?.takeIf { it in ASPECT_RATIOS } ?: if (circle) 1f else null
    var shaped = if (ratio != null) mod.aspectRatio(ratio) else mod
    if (circle) shaped = shaped.clip(CircleShape)

    val url = c.url?.takeIf { it.isNotBlank() }
    var loading by remember(url) { mutableStateOf(true) }
    var failed by remember(url) { mutableStateOf(false) }
    if (url == null || (failed && c.fallback != null)) {
        ImageFallback(c, shaped)
        return
    }
    val placeholder = c.placeholderColor.toColorOrNull(LocalSduiColorResolver.current)
    AsyncImage(
        model = url,
        contentDescription = c.contentDescription,
        modifier = if (loading && placeholder != null) shaped.background(placeholder) else shaped,
        onState = {
            loading = it is AsyncImagePainter.State.Loading
            failed = it is AsyncImagePainter.State.Error
        },
        contentScale = contentScaleOf(c.scale),
    )
}

@Composable
private fun ImageFallback(c: SduiImage, mod: Modifier) {
    val color = c.fallback?.color.toColorOrNull(LocalSduiColorResolver.current)
    var box = if (color != null) mod.background(color) else mod
    c.contentDescription?.let { description ->
        box = box.semantics(mergeDescendants = true) {
            contentDescription = description
            role = Role.Image
        }
    }
    val content = color?.let { contentColorFor(it) }?.takeOrElse { LocalContentColor.current } ?: LocalContentColor.current
    Box(box, contentAlignment = Alignment.Center) {
        val text = c.fallback?.text
        if (!text.isNullOrEmpty()) {
            Text(text, color = content, style = MaterialTheme.typography.titleMedium)
        } else {
            c.fallback?.icon?.let { iconNamed(it) }?.let { Icon(it, null, tint = content) }
        }
    }
}
