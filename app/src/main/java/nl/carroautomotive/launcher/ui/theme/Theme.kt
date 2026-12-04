package nl.carroautomotive.launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.carroautomotive.launcher.R

/** Carro Automotive huisstijl — afgeleid van carroautomotive.nl (diep zwart, Carro-rood, wit). */
object CarroColors {
    private val l get() = UiPrefs.light

    // Achtergronden en tekst wisselen tussen donker (standaard) en licht.
    val Black get() = if (l) Color(0xFFEDEEF1) else Color(0xFF0A0A0A)
    val Surface get() = if (l) Color(0xFFFFFFFF) else Color(0xFF141414)
    val SurfaceHigh get() = if (l) Color(0xFFF3F4F7) else Color(0xFF1C1C1C)
    val SurfaceHigher get() = if (l) Color(0xFFE4E6EB) else Color(0xFF242424)
    val Border get() = if (l) Color(0xFFD4D6DC) else Color(0xFF2A2A2A)
    val BorderSoft get() = if (l) Color(0x14000000) else Color(0x14FFFFFF)

    val Text get() = if (l) Color(0xFF14171C) else Color(0xFFF5F5F5)
    val TextDim get() = if (l) Color(0xFF55595F) else Color(0xFFA3A3A3)
    val TextMuted get() = if (l) Color(0xFF8A8E95) else Color(0xFF6B6B6B)

    // Accentkleuren uit het gekozen thema (standaard 'Carro'-rood). De namen 'Red…' zijn historisch.
    val Red get() = Color(UiPrefs.palette.accent)
    val RedLight get() = Color(UiPrefs.palette.light)
    val RedOnDark get() = if (l) Color(UiPrefs.palette.dark) else Color(UiPrefs.palette.onDark)
    val RedDark get() = Color(UiPrefs.palette.dark)
    val RedGlow get() = Red.copy(alpha = if (l) 0.22f else 0.4f)

    fun accent(alpha: Float) = Red.copy(alpha = alpha)
    /** Getinte achtergrond van het accent (donker op donker, zacht op licht). */
    fun accentShade(amount: Float) = androidx.compose.ui.graphics.lerp(if (l) Color(0xFFFFFFFF) else Black, Red, if (l) amount * 0.5f else amount)

    val Success = Color(0xFF22C55E)
    val Warning = Color(0xFFF7B731)

    val cardGradient get() = if (l) Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF1F2F5)))
        else Brush.verticalGradient(listOf(Color(0xFF181818), Color(0xFF111111)))
    val redGradient get() = Brush.linearGradient(listOf(RedLight, Red, RedDark))
}

val Outfit = FontFamily(
    Font(R.font.outfit_light, FontWeight.Light),
    Font(R.font.outfit_regular, FontWeight.Normal),
    Font(R.font.outfit_medium, FontWeight.Medium),
    Font(R.font.outfit_semibold, FontWeight.SemiBold),
)

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

private val trim = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)

@Immutable
data class CarroType(
    val clock: TextStyle = TextStyle(fontFamily = Outfit, fontWeight = FontWeight.Light, fontSize = 92.sp, letterSpacing = (-2).sp, lineHeightStyle = trim),
    val speed: TextStyle = TextStyle(fontFamily = Outfit, fontWeight = FontWeight.Medium, fontSize = 44.sp, letterSpacing = (-1).sp, lineHeightStyle = trim),
    val title: TextStyle = TextStyle(fontFamily = Outfit, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, letterSpacing = 0.sp),
    val headline: TextStyle = TextStyle(fontFamily = Outfit, fontWeight = FontWeight.Medium, fontSize = 28.sp),
    val label: TextStyle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 15.sp),
    val body: TextStyle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
    val caption: TextStyle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 1.2.sp),
)

val LocalCarroType = staticCompositionLocalOf { CarroType() }

object CarroShapes {
    val card = 28.dp
    val tile = 22.dp
    val pill = 100.dp
}

@Composable
fun CarroTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = CarroColors.Red,
            onPrimary = Color.White,
            background = CarroColors.Black,
            surface = CarroColors.Surface,
            onSurface = CarroColors.Text,
            onBackground = CarroColors.Text,
            surfaceVariant = CarroColors.SurfaceHigh,
            outline = CarroColors.Border,
        ),
    ) { ScaledToDesign(content) }
}

object Carro {
    val type: CarroType @Composable get() = LocalCarroType.current
}
