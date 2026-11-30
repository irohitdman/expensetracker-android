package app.expenseslog.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.expenseslog.R

/** Kharcha colours ("A2", approved screens 2026-10-29). Light only, like the designs. */
object K {
    val ground = Color(0xFFFFFFFF)
    val card = Color(0xFFF1F2F4)
    val ink = Color(0xFF14171C)
    val ink2 = Color(0xFF2A2F37)
    val text2 = Color(0xFF5A6271)
    val text3 = Color(0xFF6B7280)
    val hint = Color(0xFF8E95A2)
    val chip = Color(0xFFF1F2F4)
    val line = Color(0xFFECEEF2)
    val ring = Color(0xFFC5CAD3)
    val future = Color(0xFFE6E9EE)
    val accent = Color(0xFFFF6A1F)
    /** A2 icon tiles: icon colour, and the tile on the page (inside cards the tile is [ground]). */
    val tileIcon = Color(0xFF14171C)
    val tilePage = Color(0xFFF3F4F7)
    val accentSoft = Color(0xFFF1F2F4)
    val accentText = Color(0xFF14171C)
    val brandOrange = Color(0xFFFF6A1F)
    val debit = Color(0xFF14171C)
    val credit = Color(0xFF14804A)
    val upBg = Color(0xFFFCE9E6)
    val upFg = Color(0xFFB42318)
    val downBg = Color(0xFFE7F4EC)
    val downFg = Color(0xFF0E6A33)
    val danger = Color(0xFFC0362C)
    val barPast = Color(0xFFB1B8C3)
    val barZero = Color(0xFFE6E9EE)
    val barFuture = Color(0xFFF1F2F4)
    val monthBar = Color(0xFFD5D9DF)
}

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun geist(w: Int) = Font(
    R.font.geist_variable, FontWeight(w),
    variationSettings = FontVariation.Settings(FontVariation.weight(w)),
)

/** Geist (OFL, bundled as a variable font), the brand typeface for UI text. */
val Geist = FontFamily(geist(400), geist(500), geist(600), geist(700))

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun geistMono(w: Int) = Font(
    R.font.geist_mono_variable, FontWeight(w),
    variationSettings = FontVariation.Settings(FontVariation.weight(w)),
)

/** Geist Mono (OFL), for amounts and numbers (Rohit, 2026-11-01, after the charts benchmark). */
val GeistMono = FontFamily(geistMono(400), geistMono(500), geistMono(600), geistMono(700))

const val TNUM = "tnum"

object KType {
    val display = TextStyle(fontFamily = Geist, fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.03).em)
    val title = TextStyle(fontFamily = Geist, fontSize = 30.sp, lineHeight = 35.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.03).em)
    val screenTitle = TextStyle(fontFamily = Geist, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.01).em)
    val bigTitle = TextStyle(fontFamily = Geist, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.03).em)
    val section = TextStyle(fontFamily = Geist, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.02).em)
    val cardTitle = TextStyle(fontFamily = Geist, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.01).em)
    val row = TextStyle(fontFamily = Geist, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold)
    val rowMedium = TextStyle(fontFamily = Geist, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium)
    val body = TextStyle(fontFamily = Geist, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal)
    val meta = TextStyle(fontFamily = Geist, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal)
    val chip = TextStyle(fontFamily = Geist, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold)
    val tiny = TextStyle(fontFamily = Geist, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)
    val button = TextStyle(fontFamily = Geist, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
    val amount = TextStyle(fontFamily = Geist, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TNUM)
    val hero = TextStyle(fontFamily = Geist, fontSize = 52.sp, lineHeight = 56.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.04).em, fontFeatureSettings = TNUM)
    // Geist Mono trial for amounts was parked by Rohit (2026-11-01, "not a fan"). The trial screens
    // (Home, Spending, Add, transaction) still use these names; they point back to Geist. To retry,
    // use GeistMono here (16sp Medium, -0.02em; hero 52sp Medium, -0.05em).
    val amountMono = amount
    val heroMono = hero
    /** Small numbers: chart labels, chips with amounts, counts. */
    val num = TextStyle(fontFamily = Geist, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TNUM)
    val mono = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 19.sp)
}

object KShape {
    val card = RoundedCornerShape(24.dp)
    val sheet = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    val pill = RoundedCornerShape(50)
    val tile = RoundedCornerShape(20.dp)
    val field = RoundedCornerShape(16.dp)
}

/** Text uses the exact canvas sizes (Rohit, 2026-11-09; the old 0.9 scale-down is gone). */
const val TEXT_SCALE = 1f

@Composable
fun KharchaTheme(content: @Composable () -> Unit) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, density.fontScale * TEXT_SCALE),
    ) { KharchaMaterial(content) }
}

@Composable
private fun KharchaMaterial(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            background = K.ground, surface = K.ground, surfaceContainer = K.card, surfaceContainerLow = K.card,
            surfaceContainerHigh = K.card, surfaceContainerLowest = K.card, surfaceVariant = K.chip,
            onBackground = K.ink, onSurface = K.ink, onSurfaceVariant = K.text2, outline = K.ring, outlineVariant = K.line,
            primary = K.ink, onPrimary = Color.White, primaryContainer = K.accentSoft, onPrimaryContainer = K.accentText,
            secondary = K.ink, onSecondary = Color.White, error = K.danger,
        ),
        typography = Typography(
            bodyLarge = KType.body, bodyMedium = KType.body, bodySmall = KType.meta,
            titleLarge = KType.section, titleMedium = KType.cardTitle, labelLarge = KType.button,
            labelMedium = KType.chip, headlineSmall = KType.section,
        ),
        shapes = Shapes(small = KShape.pill, medium = KShape.field, large = KShape.card),
        content = content,
    )
}
