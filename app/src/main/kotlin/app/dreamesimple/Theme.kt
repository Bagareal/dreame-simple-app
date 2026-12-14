package app.dreamesimple

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Colours for notices that must stay the same whatever accent the person picks. */
object Notice {
    val goodLight = Color(0xFF1B5E20)
    val goodDark = Color(0xFF81C784)
    val warnLight = Color(0xFF8A4B00)
    val warnDark = Color(0xFFFFB74D)
}

// Black or white, whichever reads better on the colour (the two are equal at a luminance of about 0.18).
/** The same context with the app's own language applied, or the context itself when the app follows the phone. */
fun Context.withLanguage(language: AppLanguage): Context {
    val tag = language.tag ?: return this
    val configuration = Configuration(resources.configuration)
    configuration.setLocale(java.util.Locale.forLanguageTag(tag))
    return createConfigurationContext(configuration)
}

fun readableOn(color: Color) = if (color.luminance() > 0.18f) Color.Black else Color.White

fun mix(from: Color, to: Color, amount: Float) = Color(
    red = from.red + (to.red - from.red) * amount,
    green = from.green + (to.green - from.green) * amount,
    blue = from.blue + (to.blue - from.blue) * amount,
    alpha = 1f,
)

@Composable
fun DreameTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = when (settings.theme) {
        ThemeMode.AUTO -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val accentBase = Color(settings.accent)
    // On a dark background a dark accent would disappear, so it is lightened.
    val accent = if (dark) mix(accentBase, Color.White, 0.35f) else accentBase
    val textOverride = settings.textColor?.let { Color(it) }

    val background = if (dark) Color(0xFF0E1216) else Color(0xFFF2F4F8)
    val surface = if (dark) Color(0xFF181E25) else Color.White
    val text = textOverride ?: if (dark) Color(0xFFF1F3F5) else Color(0xFF1B1F23)

    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = accent,
        onPrimary = readableOn(accent),
        primaryContainer = mix(accent, background, if (dark) 0.72f else 0.88f),
        onPrimaryContainer = text,
        background = background,
        onBackground = text,
        surface = surface,
        surfaceTint = Color.Transparent,
        onSurface = text,
        surfaceVariant = if (dark) Color(0xFF232B34) else Color(0xFFE4E8F0),
        onSurfaceVariant = text,
        outline = mix(text, background, 0.6f),
        error = if (dark) Color(0xFFFF8A80) else Color(0xFFB3261E),
    )

    val typography = Typography(
        displaySmall = TextStyle(fontSize = 44.sp, lineHeight = 48.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp),
        headlineMedium = TextStyle(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
        titleLarge = TextStyle(fontSize = 25.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
        titleMedium = TextStyle(fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = TextStyle(fontSize = 20.sp, lineHeight = 28.sp),
        bodyMedium = TextStyle(fontSize = 17.sp, lineHeight = 24.sp),
        bodySmall = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
        labelLarge = TextStyle(fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold),
    )

    // The text size chosen in the settings multiplies the phone's own text size, so every sp in the app follows it.
    val density = LocalDensity.current
    val base = LocalContext.current
    val localized = remember(base, settings.language) { base.withLanguage(settings.language) }
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale * settings.textScale),
        LocalContext provides localized,
        LocalConfiguration provides localized.resources.configuration,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography,
            shapes = Shapes(
                small = RoundedCornerShape(14.dp),
                medium = RoundedCornerShape(22.dp),
                large = RoundedCornerShape(30.dp),
            ),
            content = content,
        )
    }
}

@Composable
fun goodColor(): Color = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Notice.goodDark else Notice.goodLight

@Composable
fun warnColor(): Color = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Notice.warnDark else Notice.warnLight

/** Text on the dark band at the top of the main screen. The band is always dark, so its text is always light. */
val HeroText = Color.White
val HeroTextSoft = Color(0xFFD3DEDC)

/** The band's colour follows the accent: a very dark tint of it, in both the light and the dark theme. */
@Composable
fun heroColor(): Color {
    val scheme = MaterialTheme.colorScheme
    return mix(Color(0xFF0B1210), scheme.primary, 0.22f)
}
