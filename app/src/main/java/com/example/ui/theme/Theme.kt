package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemeMode

@Immutable
data class WebForgeExtendedColors(
    val isDark: Boolean,
    val isAmoled: Boolean = false,
    val glowBorder: Color,
    val cardBorder: Color,
    val codeBackground: Color,
    val codeGutter: Color,
    val success: Color,
    val accent: Color,
    val softViolet: Color,
    val warning: Color,
    val syntaxTag: Color,
    val syntaxAttrName: Color,
    val syntaxAttrValue: Color,
    val syntaxComment: Color,
)

val LocalWebForgeColors = staticCompositionLocalOf {
    WebForgeExtendedColors(
        isDark = true,
        isAmoled = false,
        glowBorder = WebForgePrimary,
        cardBorder = DarkBorder,
        codeBackground = DarkSurface,
        codeGutter = DarkSurfaceVariant,
        success = WebForgeSuccess,
        accent = WebForgeAccent,
        softViolet = WebForgeSoftViolet,
        warning = WebForgeWarning,
        syntaxTag = SyntaxTag,
        syntaxAttrName = SyntaxAttrName,
        syntaxAttrValue = SyntaxAttrValue,
        syntaxComment = SyntaxComment,
    )
}

private val WebForgeShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

internal fun buildWebForgeColorScheme(
    useDark: Boolean,
    isAmoled: Boolean,
    primarySeed: Color,
    secondarySeed: Color,
    tertiarySeed: Color,
): ColorScheme {
    return if (useDark) {
        val bg = if (isAmoled) AmoledBackground else DarkBackground
        val surf = if (isAmoled) AmoledSurface else DarkSurface
        val surfElevated = if (isAmoled) AmoledSurfaceElevated else DarkSurfaceElevated
        val surfVariant = if (isAmoled) AmoledSurfaceVariant else DarkSurfaceVariant
        val textPrimary = if (isAmoled) AmoledTextPrimary else DarkTextPrimary
        val textSecondary = if (isAmoled) AmoledTextSecondary else DarkTextSecondary
        val border = if (isAmoled) AmoledBorder else DarkBorder

        val safePrimary = ensureContrast(primarySeed, surf, minRatio = 3.2f)
        val safeOnPrimary = accessibleOnColor(safePrimary)
        val safeSecondary = ensureContrast(secondarySeed, surf, minRatio = 4.5f)
        val safeTertiary = ensureContrast(tertiarySeed, surf, minRatio = 4.5f)
        val safeOnSecondary = accessibleOnColor(safeSecondary)
        val safeOnTertiary = accessibleOnColor(safeTertiary)
        val safeOnSurfaceVariant = ensureContrast(textSecondary, surf, minRatio = 4.5f)

        darkColorScheme(
            primary = safePrimary,
            onPrimary = safeOnPrimary,
            primaryContainer = surfElevated,
            onPrimaryContainer = ensureContrast(textPrimary, surfElevated, minRatio = 4.5f),
            secondary = safeSecondary,
            onSecondary = safeOnSecondary,
            secondaryContainer = surfElevated,
            onSecondaryContainer = ensureContrast(safeSecondary, surfElevated, minRatio = 4.5f),
            tertiary = safeTertiary,
            onTertiary = safeOnTertiary,
            background = bg,
            onBackground = ensureContrast(textPrimary, bg, minRatio = 7.0f),
            surface = surf,
            onSurface = ensureContrast(textPrimary, surf, minRatio = 7.0f),
            surfaceVariant = surfVariant,
            onSurfaceVariant = safeOnSurfaceVariant,
            outline = border,
            error = ensureContrast(WebForgeError, surf, minRatio = 4.5f),
            onError = accessibleOnColor(ensureContrast(WebForgeError, surf, minRatio = 4.5f)),
        )
    } else {
        val bg = LightBackground
        val surf = LightSurface
        val surfElevated = LightSurfaceElevated
        val surfVariant = LightSurfaceVariant
        val safePrimary = ensureContrast(primarySeed, surf, minRatio = 4.5f)
        val safeOnPrimary = accessibleOnColor(safePrimary)
        val safeSecondary = ensureContrast(secondarySeed, surf, minRatio = 4.5f)
        val safeOnSecondary = accessibleOnColor(safeSecondary)
        val safeTertiary = ensureContrast(tertiarySeed, surf, minRatio = 4.5f)
        val safeOnTertiary = accessibleOnColor(safeTertiary)
        val safeError = ensureContrast(Color(0xFFC81E45), surf, minRatio = 4.5f)
        val safeOnSurfaceVariant = ensureContrast(LightTextSecondary, surf, minRatio = 4.5f)

        lightColorScheme(
            primary = safePrimary,
            onPrimary = safeOnPrimary,
            primaryContainer = surfElevated,
            onPrimaryContainer = ensureContrast(LightTextPrimary, surfElevated, minRatio = 4.5f),
            secondary = safeSecondary,
            onSecondary = safeOnSecondary,
            secondaryContainer = Color(0xFFD6F4FF),
            onSecondaryContainer = ensureContrast(Color(0xFF003B52), Color(0xFFD6F4FF), minRatio = 4.5f),
            tertiary = safeTertiary,
            onTertiary = safeOnTertiary,
            background = bg,
            onBackground = ensureContrast(LightTextPrimary, bg, minRatio = 7.0f),
            surface = surf,
            onSurface = ensureContrast(LightTextPrimary, surf, minRatio = 7.0f),
            surfaceVariant = surfVariant,
            onSurfaceVariant = safeOnSurfaceVariant,
            outline = LightBorder,
            error = safeError,
            onError = accessibleOnColor(safeError),
        )
    }
}

@Composable
fun WebForgeTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentPresetIndex: Int = 0,
    customAccentArgb: Long? = null,
    useDynamicColor: Boolean = false,
    appFontScale: Float = 1.0f,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val isAmoled = themeMode == ThemeMode.AMOLED
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.AMOLED -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    val preset = WebForgeAccentPresets.getOrElse(accentPresetIndex) { WebForgeAccentPresets.first() }
    val primarySeed = if (customAccentArgb != null) Color(customAccentArgb.toInt()) else preset.primary
    val secondarySeed = if (customAccentArgb != null) {
        if (useDark) WebForgeAccent else Color(0xFF0077B6)
    } else {
        preset.secondary
    }
    val tertiarySeed = preset.tertiary

    val context = LocalContext.current
    val baseDynamicScheme = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching {
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }.getOrNull()
    } else {
        null
    }

    val colorScheme = if (baseDynamicScheme != null) {
        if (isAmoled) {
            baseDynamicScheme.copy(
                background = AmoledBackground,
                onBackground = AmoledTextPrimary,
                surface = AmoledSurface,
                onSurface = AmoledTextPrimary,
                surfaceVariant = AmoledSurfaceVariant,
                onSurfaceVariant = ensureContrast(baseDynamicScheme.onSurfaceVariant, AmoledSurface),
                primaryContainer = AmoledSurfaceElevated,
                outline = AmoledBorder,
            )
        } else {
            baseDynamicScheme
        }
    } else {
        buildWebForgeColorScheme(
            useDark = useDark,
            isAmoled = isAmoled,
            primarySeed = primarySeed,
            secondarySeed = secondarySeed,
            tertiarySeed = tertiarySeed,
        )
    }

    val extendedColors = if (useDark) {
        val codeBg = if (isAmoled) AmoledSurface else DarkSurface
        val gutter = if (isAmoled) AmoledSurfaceVariant else DarkSurfaceVariant
        val border = if (isAmoled) AmoledBorder else DarkBorder
        WebForgeExtendedColors(
            isDark = true,
            isAmoled = isAmoled,
            glowBorder = colorScheme.primary,
            cardBorder = border,
            codeBackground = codeBg,
            codeGutter = gutter,
            success = ensureContrast(WebForgeSuccess, codeBg, minRatio = 4.5f),
            accent = ensureContrast(colorScheme.secondary, codeBg, minRatio = 4.5f),
            softViolet = ensureContrast(WebForgeSoftViolet, codeBg, minRatio = 4.5f),
            warning = ensureContrast(WebForgeWarning, codeBg, minRatio = 4.5f),
            syntaxTag = ensureContrast(SyntaxTag, codeBg, minRatio = 4.5f),
            syntaxAttrName = ensureContrast(SyntaxAttrName, codeBg, minRatio = 4.5f),
            syntaxAttrValue = ensureContrast(SyntaxAttrValue, codeBg, minRatio = 4.5f),
            syntaxComment = ensureContrast(SyntaxComment, codeBg, minRatio = 4.5f),
        )
    } else {
        val codeBg = LightSurface
        WebForgeExtendedColors(
            isDark = false,
            isAmoled = false,
            glowBorder = colorScheme.primary.copy(alpha = 0.78f),
            cardBorder = LightBorder,
            codeBackground = codeBg,
            codeGutter = LightSurfaceVariant,
            success = ensureContrast(Color(0xFF0E9F6E), codeBg, minRatio = 4.5f),
            accent = ensureContrast(colorScheme.secondary, codeBg, minRatio = 4.5f),
            softViolet = colorScheme.primary,
            warning = ensureContrast(Color(0xFFB45309), codeBg, minRatio = 4.5f),
            syntaxTag = SyntaxTagLight,
            syntaxAttrName = SyntaxAttrNameLight,
            syntaxAttrValue = SyntaxAttrValueLight,
            syntaxComment = SyntaxCommentLight,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            runCatching {
                val window = (view.context as? Activity)?.window
                if (window != null) {
                    @Suppress("DEPRECATION")
                    window.statusBarColor = Color.Transparent.toArgb()
                    @Suppress("DEPRECATION")
                    window.navigationBarColor = Color.Transparent.toArgb()
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !useDark
                    controller.isAppearanceLightNavigationBars = !useDark
                }
            }
        }
    }

    val currentDensity = LocalDensity.current
    val effectiveDensity = Density(
        density = currentDensity.density,
        fontScale = (currentDensity.fontScale * appFontScale).coerceIn(0.85f, 2.0f),
    )

    CompositionLocalProvider(
        LocalWebForgeColors provides extendedColors,
        LocalDensity provides effectiveDensity,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = WebForgeTypography,
            shapes = WebForgeShapes,
        ) {
            CompositionLocalProvider(
                LocalContentColor provides colorScheme.onBackground,
                content = content,
            )
        }
    }
}
