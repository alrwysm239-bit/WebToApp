package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

// Core Brand Palette from WebForge Style Guide
val WebForgePrimary = Color(0xFF5B3DF5)
val WebForgePrimaryBright = Color(0xFF775CFF)
val WebForgeAccent = Color(0xFF00C6FF)
val WebForgeSuccess = Color(0xFF34E0A1)
val WebForgeSoftViolet = Color(0xFF9B7BFF)
val WebForgeWarning = Color(0xFFFFB84D)
val WebForgeError = Color(0xFFFF5C7C)

// Dark Theme Tokens (Default - matches style guide)
val DarkBackground = Color(0xFF0C0A20)
val DarkSurface = Color(0xFF1C1840)
val DarkSurfaceElevated = Color(0xFF252054)
val DarkSurfaceVariant = Color(0xFF151233)
val DarkTextPrimary = Color(0xFFF4F6FF)
val DarkTextSecondary = Color(0xFFB4BAE3)
val DarkBorder = Color(0xFF332D6E)

// AMOLED Pure Black Theme Tokens
val AmoledBackground = Color(0xFF000000)
val AmoledSurface = Color(0xFF0A0A10)
val AmoledSurfaceElevated = Color(0xFF151522)
val AmoledSurfaceVariant = Color(0xFF101018)
val AmoledTextPrimary = Color(0xFFF6F8FF)
val AmoledTextSecondary = Color(0xFFB8BEDF)
val AmoledBorder = Color(0xFF2A2A3D)

// Light Theme Tokens (WCAG AA compliant contrast on #FFFFFF / #F3F4FC)
val LightBackground = Color(0xFFF3F4FC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceElevated = Color(0xFFEAE8FC)
val LightSurfaceVariant = Color(0xFFE2E4F5)
val LightTextPrimary = Color(0xFF110E2E)
val LightTextSecondary = Color(0xFF47496D)
val LightBorder = Color(0xFFC9CDE8)

// Syntax Highlighting Colors
val SyntaxTag = Color(0xFF00C6FF)
val SyntaxAttrName = Color(0xFF9B7BFF)
val SyntaxAttrValue = Color(0xFF34E0A1)
val SyntaxComment = Color(0xFF8388B5)
val SyntaxKeyword = Color(0xFFFF7EB6)
val SyntaxNumber = Color(0xFFFFB84D)
val SyntaxTagLight = Color(0xFF006BA6)
val SyntaxAttrNameLight = Color(0xFF4C2FE0)
val SyntaxAttrValueLight = Color(0xFF08754C)
val SyntaxCommentLight = Color(0xFF5D6287)

data class AccentPreset(
    val id: Int,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
)

val WebForgeAccentPresets: List<AccentPreset> = listOf(
    AccentPreset(0, Color(0xFF5B3DF5), Color(0xFF00C6FF), Color(0xFF34E0A1)), // Electric Violet
    AccentPreset(1, Color(0xFF0088CC), Color(0xFF5B3DF5), Color(0xFF14B87A)), // Cyan Pulse
    AccentPreset(2, Color(0xFF0E9F6E), Color(0xFF00B4D8), Color(0xFF6366F1)), // Emerald Mint
    AccentPreset(3, Color(0xFFE11D48), Color(0xFFF59E0B), Color(0xFF14B87A)), // Coral Rose
    AccentPreset(4, Color(0xFFD97706), Color(0xFF2563EB), Color(0xFF10B981)), // Amber Gold
    AccentPreset(5, Color(0xFF2563EB), Color(0xFF00B4D8), Color(0xFF10B981)), // Ocean Blue
    AccentPreset(6, Color(0xFFC026D3), Color(0xFF06B6D4), Color(0xFF34E0A1)), // Neon Magenta
    AccentPreset(7, Color(0xFF0D9488), Color(0xFF6366F1), Color(0xFF10B981)), // Slate Teal
)

/**
 * Computes WCAG 2.1 relative luminance in [0f, 1f].
 */
fun relativeLuminance(color: Color): Float {
    fun linearize(channel: Float): Float {
        return if (channel <= 0.03928f) {
            channel / 12.92f
        } else {
            ((channel + 0.055f) / 1.055f).toDouble().pow(2.4).toFloat()
        }
    }
    val r = linearize(color.red)
    val g = linearize(color.green)
    val b = linearize(color.blue)
    return 0.2126f * r + 0.7152f * g + 0.0722f * b
}

/**
 * Computes WCAG 2.1 contrast ratio in [1f, 21f].
 */
fun contrastRatio(foreground: Color, background: Color): Float {
    val l1 = relativeLuminance(foreground)
    val l2 = relativeLuminance(background)
    val bright = max(l1, l2)
    val dark = min(l1, l2)
    return (bright + 0.05f) / (dark + 0.05f)
}

/**
 * Returns crisp white or deep ink depending on which yields stronger contrast on [background].
 */
fun accessibleOnColor(background: Color): Color {
    val whiteContrast = contrastRatio(Color.White, background)
    val ink = Color(0xFF0B0A1A)
    val inkContrast = contrastRatio(ink, background)
    return if (whiteContrast >= inkContrast) Color.White else ink
}

/**
 * Adjusts [foreground] toward pure white (if [background] is dark) or deep ink (if [background] is light)
 * until WCAG AA (>= [minRatio], default 4.5f) is satisfied.
 */
fun ensureContrast(
    foreground: Color,
    background: Color,
    minRatio: Float = 4.5f,
): Color {
    if (contrastRatio(foreground, background) >= minRatio) return foreground
    val target = if (relativeLuminance(background) < 0.35f) Color.White else Color(0xFF0B0A1A)
    var step = 0.08f
    while (step <= 1.0f) {
        val candidate = lerp(foreground, target, step)
        if (contrastRatio(candidate, background) >= minRatio) {
            return candidate
        }
        step += 0.06f
    }
    return target
}
