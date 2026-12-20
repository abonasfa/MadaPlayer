package com.example.ui.theme

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import java.util.Locale

private val MadaDarkColorScheme = darkColorScheme(
    primary = MxBluePrimary,
    onPrimary = Color.White,
    primaryContainer = MxBlueContainer,
    onPrimaryContainer = MxOnBlueContainer,
    secondary = MxBlueAccent,
    onSecondary = Color(0xFF002136),
    secondaryContainer = Color(0xFF14314A),
    onSecondaryContainer = Color(0xFFCDE9FF),
    tertiary = BadgeSwPurple,
    onTertiary = Color.White,
    background = CinemaBackground,
    onBackground = CinemaTextPrimary,
    surface = CinemaSurface,
    onSurface = CinemaTextPrimary,
    surfaceVariant = CinemaSurfaceElevated,
    onSurfaceVariant = CinemaTextSecondary,
    outline = CinemaSurfaceBorder,
    outlineVariant = Color(0xFF1B2738),
    error = ErrorCoral,
    onError = Color.White
)

private val MadaShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MadaPlayerTheme(
    appLanguage: AppLanguage = AppLanguage.SYSTEM,
    content: @Composable () -> Unit
) {
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current

    val targetLocale = remember(appLanguage, baseConfig) {
        when (appLanguage) {
            AppLanguage.SYSTEM -> {
                if (baseConfig.locales.size() > 0) baseConfig.locales[0] else Locale.getDefault()
            }
            AppLanguage.ENGLISH -> Locale("en")
            AppLanguage.ARABIC -> Locale("ar")
        }
    }

    val isRtl = targetLocale.language.equals("ar", ignoreCase = true) ||
        targetLocale.language.equals("he", ignoreCase = true) ||
        targetLocale.language.equals("fa", ignoreCase = true) ||
        targetLocale.language.equals("ur", ignoreCase = true)

    val localizedContext = remember(baseContext, targetLocale) {
        createLocalizedContext(baseContext, targetLocale)
    }

    val localizedConfig = remember(baseConfig, targetLocale) {
        Configuration(baseConfig).apply {
            setLocale(targetLocale)
            setLayoutDirection(targetLocale)
        }
    }

    val layoutDirection = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val typography = remember(isRtl) { buildAppTypography(isArabic = isRtl) }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig,
        LocalLayoutDirection provides layoutDirection
    ) {
        MaterialTheme(
            colorScheme = MadaDarkColorScheme,
            typography = typography,
            shapes = MadaShapes,
            content = content
        )
    }
}

private fun createLocalizedContext(base: Context, locale: Locale): Context {
    val config = Configuration(base.resources.configuration)
    config.setLocale(locale)
    config.setLayoutDirection(locale)
    return base.createConfigurationContext(config)
}
