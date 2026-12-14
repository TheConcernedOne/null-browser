package app.zen.browser.ui.theme

import android.app.Activity
import android.os.Build
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.zen.browser.ZenBrowserApp
import app.zen.browser.prefs.PrefKeys

// ---------------------------------------------------------------------------------------------------------------
// Tokens. Every screen takes spacing, radii, sizes, elevation and motion from here; colours and type come from
// MaterialTheme, which ZenTheme fills with the Zen roles below.
// ---------------------------------------------------------------------------------------------------------------

object ZenSpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 48.dp
}

object ZenRadius {
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val pill = 100.dp
}

object ZenElevation {
    val flat = 0.dp
    val raised = 1.dp
    val overlay = 3.dp
    val modal = 6.dp
}

object ZenSize {
    /** Minimum touch target (WCAG 2.5.8 / Material). */
    val touchTarget = 48.dp
    val toolbar = 56.dp
    val addressBar = 44.dp
    val icon = 24.dp
    val iconSmall = 18.dp
    val favicon = 28.dp
    val tabRow = 56.dp
    val progress = 2.dp
}

/** Motion: short, ease-out, no overshoot. All durations collapse to 0 when motion is reduced. */
@Immutable
data class ZenMotionSpec(val reduced: Boolean) {
    val shortMs = if (reduced) 0 else 120
    val mediumMs = if (reduced) 0 else 220
    val longMs = if (reduced) 0 else 300

    fun <T> fast(): FiniteAnimationSpec<T> = if (reduced) snap() else tween(shortMs, easing = Standard)
    fun <T> standard(): FiniteAnimationSpec<T> = if (reduced) snap() else tween(mediumMs, easing = Standard)
    fun <T> emphasized(): FiniteAnimationSpec<T> = if (reduced) snap() else tween(longMs, easing = Emphasized)
    fun <T> exit(): FiniteAnimationSpec<T> = if (reduced) snap() else tween(shortMs, easing = Exit)

    companion object {
        /** Quick start, long soft settle. */
        val Emphasized = CubicBezierEasing(0.1f, 0.9f, 0.2f, 1f)
        val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
        val Exit = CubicBezierEasing(0.3f, 0f, 1f, 1f)
    }
}

val LocalZenMotion = staticCompositionLocalOf { ZenMotionSpec(reduced = false) }

/** Read motion tokens in composables: `ZenTheme.motion.standard()`. */
object ZenTheme {
    val motion: ZenMotionSpec
        @Composable get() = LocalZenMotion.current
}

// ---------------------------------------------------------------------------------------------------------------
// Colour. "Zen" is a calm indigo on cool neutrals; "dynamic" follows the wallpaper on Android 12+.
// ---------------------------------------------------------------------------------------------------------------

enum class ThemeMode(val pref: String, val label: String) {
    SYSTEM("system", "Follow system"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromPref(value: String?) = entries.firstOrNull { it.pref == value } ?: SYSTEM
    }
}

enum class ZenPalette(val pref: String, val label: String) {
    ZEN("zen", "Zen"),
    DYNAMIC("dynamic", "Wallpaper colours");

    companion object {
        fun fromPref(value: String?) = entries.firstOrNull { it.pref == value } ?: ZEN
        val dynamicAvailable: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    }
}

/** Fixed private colours retain readable contrast even when the regular theme uses wallpaper colours. */
object ZenPrivateColors {
    val Surface = Color(0xFF21132F)
    val Toolbar = Color(0xFF30203F)
    val Address = Color(0xFF483258)
    val AddressFocused = Color(0xFF59416B)
    val OnSurface = Color(0xFFF5EDFF)
    val OnSurfaceVariant = Color(0xFFDDCBEA)
    val Accent = Color(0xFFDDB8FF)
}

val ZenPrivateColorScheme: ColorScheme = darkColorScheme(
    primary = ZenPrivateColors.Accent,
    onPrimary = Color(0xFF3D1B58),
    primaryContainer = Color(0xFF55346E),
    onPrimaryContainer = ZenPrivateColors.OnSurface,
    secondaryContainer = ZenPrivateColors.AddressFocused,
    onSecondaryContainer = ZenPrivateColors.OnSurface,
    tertiaryContainer = ZenPrivateColors.Address,
    onTertiaryContainer = ZenPrivateColors.OnSurface,
    background = ZenPrivateColors.Surface,
    onBackground = ZenPrivateColors.OnSurface,
    surface = ZenPrivateColors.Surface,
    onSurface = ZenPrivateColors.OnSurface,
    onSurfaceVariant = ZenPrivateColors.OnSurfaceVariant,
    surfaceContainerLowest = ZenPrivateColors.Surface,
    surfaceContainerLow = ZenPrivateColors.Toolbar,
    surfaceContainer = ZenPrivateColors.Toolbar,
    surfaceContainerHigh = ZenPrivateColors.Address,
    surfaceContainerHighest = ZenPrivateColors.AddressFocused,
)

val ZenLightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF4A56B5),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDFE0FF),
    onPrimaryContainer = Color(0xFF0A1563),
    secondary = Color(0xFF5B5D72),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0E0F9),
    onSecondaryContainer = Color(0xFF181A2C),
    tertiary = Color(0xFF77536A),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD7EE),
    onTertiaryContainer = Color(0xFF2D1125),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFBF8FD),
    onBackground = Color(0xFF1B1B21),
    surface = Color(0xFFFBF8FD),
    onSurface = Color(0xFF1B1B21),
    surfaceVariant = Color(0xFFE3E1EC),
    onSurfaceVariant = Color(0xFF46464F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F2F7),
    surfaceContainer = Color(0xFFEFEDF1),
    surfaceContainerHigh = Color(0xFFE9E7EC),
    surfaceContainerHighest = Color(0xFFE4E1E6),
    surfaceDim = Color(0xFFDBD9DE),
    surfaceBright = Color(0xFFFBF8FD),
    outline = Color(0xFF777680),
    outlineVariant = Color(0xFFC7C5D0),
    inverseSurface = Color(0xFF303036),
    inverseOnSurface = Color(0xFFF3EFF4),
    inversePrimary = Color(0xFFBCC2FF),
    scrim = Color(0xFF000000),
)

val ZenDarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFFBCC2FF),
    onPrimary = Color(0xFF1C2683),
    primaryContainer = Color(0xFF333F9B),
    onPrimaryContainer = Color(0xFFDFE0FF),
    secondary = Color(0xFFC4C4DD),
    onSecondary = Color(0xFF2D2F42),
    secondaryContainer = Color(0xFF434559),
    onSecondaryContainer = Color(0xFFE0E0F9),
    tertiary = Color(0xFFE7B9D4),
    onTertiary = Color(0xFF45263B),
    tertiaryContainer = Color(0xFF5D3C52),
    onTertiaryContainer = Color(0xFFFFD7EE),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF131318),
    onBackground = Color(0xFFE4E1E9),
    surface = Color(0xFF131318),
    onSurface = Color(0xFFE4E1E9),
    surfaceVariant = Color(0xFF46464F),
    onSurfaceVariant = Color(0xFFC7C5D0),
    surfaceContainerLowest = Color(0xFF0E0E13),
    surfaceContainerLow = Color(0xFF1B1B21),
    surfaceContainer = Color(0xFF1F1F25),
    surfaceContainerHigh = Color(0xFF2A292F),
    surfaceContainerHighest = Color(0xFF35343A),
    surfaceDim = Color(0xFF131318),
    surfaceBright = Color(0xFF39383F),
    outline = Color(0xFF918F9A),
    outlineVariant = Color(0xFF46464F),
    inverseSurface = Color(0xFFE4E1E9),
    inverseOnSurface = Color(0xFF303036),
    inversePrimary = Color(0xFF4A56B5),
    scrim = Color(0xFF000000),
)

/** Material 3 type scale with slightly tighter titles for dense browser chrome. */
private val ZenTypography = Typography().let { base ->
    base.copy(
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

private val ZenShapes = Shapes(
    extraSmall = RoundedCornerShape(ZenRadius.s / 2),
    small = RoundedCornerShape(ZenRadius.s),
    medium = RoundedCornerShape(ZenRadius.m),
    large = RoundedCornerShape(ZenRadius.l),
    extraLarge = RoundedCornerShape(ZenRadius.xl),
)

/** Style for the address field; matches bodyLarge but never scales below a readable size. */
val AddressTextStyle = TextStyle(fontSize = 16.sp, lineHeight = 22.sp)

@Composable
fun ZenTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { (context.applicationContext as ZenBrowserApp).preferencesRepository }
    val modePref by remember(prefs) { prefs.observe(PrefKeys.THEME, ThemeMode.SYSTEM.pref) }.observeAsState()
    val palettePref by remember(prefs) { prefs.observe(PrefKeys.PALETTE, ZenPalette.ZEN.pref) }.observeAsState()
    val reduceMotionPref by remember(prefs) { prefs.observe(PrefKeys.REDUCE_MOTION, false) }.observeAsState(false)

    val dark = when (ThemeMode.fromPref(modePref)) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val useDynamic = ZenPalette.fromPref(palettePref) == ZenPalette.DYNAMIC && ZenPalette.dynamicAvailable
    val colors = when {
        useDynamic && dark -> dynamicDarkColorScheme(context)
        useDynamic -> dynamicLightColorScheme(context)
        dark -> ZenDarkColors
        else -> ZenLightColors
    }
    val systemAnimationsOff = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val motion = remember(reduceMotionPref, systemAnimationsOff) {
        ZenMotionSpec(reduced = reduceMotionPref || systemAnimationsOff)
    }

    // System bars stay transparent over our own surfaces; only their icon colour follows the theme.
    val activity = context as? Activity
    DisposableEffect(dark, activity) {
        (activity as? ComponentActivity)?.enableEdgeToEdge(
            statusBarStyle = if (dark) SystemBarStyle.dark(Color.Transparent.toArgbInt())
            else SystemBarStyle.light(Color.Transparent.toArgbInt(), Color.Transparent.toArgbInt()),
            navigationBarStyle = if (dark) SystemBarStyle.dark(Color.Transparent.toArgbInt())
            else SystemBarStyle.light(Color.Transparent.toArgbInt(), Color.Transparent.toArgbInt()),
        )
        onDispose { }
    }

    CompositionLocalProvider(LocalZenMotion provides motion) {
        MaterialTheme(colorScheme = colors, typography = ZenTypography, shapes = ZenShapes, content = content)
    }
}

private fun Color.toArgbInt(): Int = android.graphics.Color.argb(
    (alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt()
)
