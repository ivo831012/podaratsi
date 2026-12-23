package bg.ivo.podaratsi.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import bg.ivo.podaratsi.R
import bg.ivo.podaratsi.data.Person
import java.math.BigDecimal
import java.math.RoundingMode

/** Цветовете от дизайна – светла и тъмна тема. */
object C {
    var dark by mutableStateOf(false)
    private fun c(l: Long, d: Long) = Color(if (dark) d else l)
    val bg get() = c(0xFFFBF8F4, 0xFF151213)
    val surface get() = c(0xFFFFFFFF, 0xFF1F1A1C)
    val surface2 get() = c(0xFFF4EEE8, 0xFF2A2426)
    val surface3 get() = c(0xFFEAE2DA, 0xFF342D30)
    val line get() = c(0xFFE8DFD6, 0xFF362E31)
    val ink get() = c(0xFF221B19, 0xFFF4EEEB)
    val ink2 get() = c(0xFF6B605A, 0xFFBBAFAA)
    val ink3 get() = c(0xFF7D726B, 0xFF968A86)
    val primary get() = c(0xFFC8364E, 0xFFFF7086)
    val onPrimary get() = c(0xFFFFFFFF, 0xFF2E0712)
    val primarySoft get() = c(0xFFFBE4E7, 0xFF3E1B23)
    val primaryInk get() = c(0xFF9E1F37, 0xFFFFB4C0)
    val hero1 get() = c(0xFFC8364E, 0xFF7A1F35)
    val hero2 get() = c(0xFF8E1E40, 0xFF3F1022)
    val gold get() = c(0xFF965E00, 0xFFF2B54A)
    val goldSoft get() = c(0xFFFFF0D2, 0xFF3A2C12)
    val teal get() = c(0xFF0B7F73, 0xFF56D3C1)
    val tealSoft get() = c(0xFFD8F1ED, 0xFF123430)
    val indigo get() = c(0xFF4553C9, 0xFF9AA5FF)
    val indigoSoft get() = c(0xFFE3E6FB, 0xFF23274A)
    val scrim get() = Color(0xFF18100E).copy(alpha = if (dark) .65f else .45f)
}

@OptIn(ExperimentalTextApi::class)
private fun roboto(w: Int) = Font(R.font.roboto, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
val Roboto = FontFamily(roboto(400), roboto(500), roboto(600), roboto(700))

@Composable
fun T(
    text: String, size: TextUnit = 15.sp, weight: Int = 400, color: Color = C.ink, modifier: Modifier = Modifier, line: Float = 1.35f,
    align: TextAlign? = null, max: Int = Int.MAX_VALUE, spacing: TextUnit = TextUnit.Unspecified
) = Text(
    text, modifier, textAlign = align, maxLines = max, overflow = TextOverflow.Ellipsis,
    style = TextStyle(fontFamily = Roboto, fontWeight = FontWeight(weight), fontSize = size, color = color, lineHeight = size * line, letterSpacing = spacing, fontFeatureSettings = "tnum")
)
val Tight = (-0.01).em

/** Натискане с пружина. */
@Composable
fun Modifier.press(label: String? = null, scale: Float = .97f, enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val on by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (on) scale else 1f, spring(dampingRatio = .5f, stiffness = 700f), label = "press")
    return this.graphicsLayer { scaleX = s; scaleY = s }
        .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
        .clickable(src, null, enabled, role = Role.Button, onClick = onClick)
}

fun Modifier.soft(shape: Shape, e: Dp = 6.dp) = shadow(e, shape, ambientColor = Color(0xFF3C1E14).copy(alpha = .35f), spotColor = Color(0xFF3C1E14).copy(alpha = .35f))

/** Появяване отдолу, едно след друго. */
@Composable
fun Modifier.appear(i: Int = 0): Modifier {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(320, delayMillis = 35 * minOf(i, 10))) }
    return graphicsLayer { alpha = a.value; translationY = (1 - a.value) * 18.dp.toPx() }
}

fun num(v: Double): String = BigDecimal(v).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().replace('.', ',')
fun eur(v: Double) = num(v) + " €"
fun parseMoney(s: String): Double? = s.replace(" ", "").replace("€", "").replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0 && it < 1e7 }
fun plural(n: Int, one: String, many: String) = if (n == 1) "1 $one" else "$n $many"

fun groupColors(g: String): Pair<Color, Color> = when (g) {
    "Семейство" -> C.primaryInk to C.primarySoft; "Приятели" -> C.teal to C.tealSoft; "Работа" -> C.indigo to C.indigoSoft; else -> C.gold to C.goldSoft
}
fun groupDot(g: String) = when (g) { "Семейство" -> C.primary; "Приятели" -> C.teal; "Работа" -> C.indigo; else -> C.gold }
fun avatarColors(p: Person) = if (p.group == "Семейство" && p.tint % 2 != 0) C.gold to C.goldSoft else groupColors(p.group)
fun toneColors(t: Char) = when (t) { 'g' -> C.teal to C.tealSoft; 'y' -> C.gold to C.goldSoft; 'b' -> C.indigo to C.indigoSoft; else -> C.primaryInk to C.primarySoft }
fun Modifier.graphicsLayerScale(s: Float) = graphicsLayer { scaleX = s; scaleY = s }
fun Modifier.graphicsLayerRotate(r: Float) = graphicsLayer { rotationZ = r }
