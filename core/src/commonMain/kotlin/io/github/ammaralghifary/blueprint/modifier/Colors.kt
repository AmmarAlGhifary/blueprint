package io.github.ammaralghifary.blueprint.modifier

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified

/**
 * Parses `#RGB`, `#RRGGBB` or `#AARRGGBB` into an ARGB int, or null when malformed.
 * Pure Kotlin (no android.graphics) so it is unit-testable on the JVM.
 */
internal fun parseColorArgb(hex: String?): Int? {
    val s = hex?.trim()?.removePrefix("#") ?: return null
    if (s.isEmpty() || s.any { it.digitToIntOrNull(16) == null }) return null
    return when (s.length) {
        3 -> {
            val (r, g, b) = s.map { it.digitToInt(16) * 17 }
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        6 -> (0xFF000000L or s.toLong(16)).toInt()
        8 -> s.toLong(16).toInt()
        else -> null
    }
}

/** Null-safe hex to [Color]; null for missing or malformed input. */
public fun String?.toColorOrNull(): Color? = parseColorArgb(this)?.let { Color(it) }

/**
 * Like [toColorOrNull], and also reads a theme role written as `@role` through [resolver]. A role is
 * null when there is no resolver, or the resolver does not know it.
 */
public fun String?.toColorOrNull(resolver: SduiColorResolver?): Color? {
    val value = this?.trim() ?: return null
    if (!value.startsWith("@")) return value.toColorOrNull()
    return resolver?.resolve(value.substring(1))?.takeIf { it.isSpecified }
}
