package io.github.ammaralghifary.blueprint.defaults

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import io.github.ammaralghifary.blueprint.modifier.LocalSduiColorResolver
import io.github.ammaralghifary.blueprint.modifier.SduiColorResolver

/**
 * Lets payloads under [content] name colours of the current [MaterialTheme], such as `"@on_surface"`, so
 * they follow light and dark. Call it inside your theme.
 */
@Composable
public fun ProvideMaterialColorRoles(content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val resolver = remember(scheme) { scheme.toSduiColorResolver() }
    CompositionLocalProvider(LocalSduiColorResolver provides resolver, content = content)
}

/** The [ColorScheme] roles in snake_case; any other name resolves to null. */
public fun ColorScheme.toSduiColorResolver(): SduiColorResolver = SduiColorResolver { role ->
    when (role) {
        "primary" -> primary
        "on_primary" -> onPrimary
        "primary_container" -> primaryContainer
        "on_primary_container" -> onPrimaryContainer
        "inverse_primary" -> inversePrimary
        "secondary" -> secondary
        "on_secondary" -> onSecondary
        "secondary_container" -> secondaryContainer
        "on_secondary_container" -> onSecondaryContainer
        "tertiary" -> tertiary
        "on_tertiary" -> onTertiary
        "tertiary_container" -> tertiaryContainer
        "on_tertiary_container" -> onTertiaryContainer
        "background" -> background
        "on_background" -> onBackground
        "surface" -> surface
        "on_surface" -> onSurface
        "surface_variant" -> surfaceVariant
        "on_surface_variant" -> onSurfaceVariant
        "surface_tint" -> surfaceTint
        "inverse_surface" -> inverseSurface
        "inverse_on_surface" -> inverseOnSurface
        "error" -> error
        "on_error" -> onError
        "error_container" -> errorContainer
        "on_error_container" -> onErrorContainer
        "outline" -> outline
        "outline_variant" -> outlineVariant
        "scrim" -> scrim
        "surface_bright" -> surfaceBright
        "surface_dim" -> surfaceDim
        "surface_container" -> surfaceContainer
        "surface_container_high" -> surfaceContainerHigh
        "surface_container_highest" -> surfaceContainerHighest
        "surface_container_low" -> surfaceContainerLow
        "surface_container_lowest" -> surfaceContainerLowest
        else -> null
    }
}
