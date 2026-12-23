package bg.ivo.podaratsi.ui

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bg.ivo.podaratsi.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ---------- снимки ----------
private val photoCache = object : LruCache<String, ImageBitmap>(48 * 1024 * 1024) { override fun sizeOf(k: String, v: ImageBitmap) = v.width * v.height * 4 }

@Composable
fun rememberPhoto(name: String, px: Int): ImageBitmap? {
    if (name.isEmpty()) return null
    val key = "$name@$px"
    return key(key) { produceState(photoCache.get(key), key) {
        if (value == null) value = withContext(Dispatchers.IO) {
            runCatching {
                val f = Store.photo(name).path
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeFile(f, o)
                var s = 1; while (minOf(o.outWidth, o.outHeight) / (s * 2) >= px) s *= 2
                BitmapFactory.decodeFile(f, BitmapFactory.Options().apply { inSampleSize = s })?.asImageBitmap()
            }.getOrNull()
        }?.also { photoCache.put(key, it) }
    }.value }
}

@Composable
fun Photo(name: String, modifier: Modifier, px: Int = 256, scale: ContentScale = ContentScale.Crop) {
    val b = rememberPhoto(name, px)
    if (b != null) Image(b, null, modifier, contentScale = scale) else Box(if (scale == ContentScale.Fit) modifier else modifier.background(C.surface2))
}

/** Снимката на човека; без снимка – буквата му. */
@Composable
fun Avatar(p: Person, size: Dp = 48.dp, font: TextUnit = 18.sp, modifier: Modifier = Modifier) {
    val (fg, bg) = avatarColors(p)
    Box(modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        if (p.photo.isNotEmpty()) Photo(p.photo, Modifier.fillMaxSize(), if (size > 60.dp) 400 else 160)
        else T(p.name.trim().take(1).uppercase(), font, 700, fg)
    }
}

// ---------- бутони ----------
enum class K { FILLED, TONAL, OUTLINE, DANGER, GHOST }

@Composable
fun Btn(text: String, icon: String?, kind: K, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val sh = CircleShape
    val (bg, fg) = when (kind) {
        K.FILLED -> C.primary to C.onPrimary; K.TONAL -> C.primarySoft to C.primaryInk; K.OUTLINE -> C.surface to C.ink
        K.DANGER -> Color.Transparent to C.primary; K.GHOST -> Color.Transparent to C.ink2
    }
    Row(
        modifier.press(scale = .96f, enabled = enabled, onClick = onClick)
            .then(if (kind == K.FILLED) Modifier.soft(sh, 5.dp) else Modifier).clip(sh).background(bg)
            .then(when (kind) { K.OUTLINE -> Modifier.border(1.5.dp, C.line, sh); K.DANGER -> Modifier.border(1.5.dp, C.primary.copy(alpha = .4f), sh); else -> Modifier })
            .heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { Ic(icon, fg, 20.dp); Spacer(Modifier.width(8.dp)) }
        T(text, 15.sp, 600, fg, max = 1)
    }
}

@Composable
fun IconBtn(icon: String, label: String, dot: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).press(label, .88f, onClick = onClick), contentAlignment = Alignment.Center) {
        Ic(icon, C.ink)
        if (dot) Box(Modifier.align(Alignment.TopEnd).padding(top = 11.dp, end = 12.dp).size(9.dp).clip(CircleShape).background(C.bg).padding(1.5.dp).clip(CircleShape).background(C.primary))
    }
}

@Composable
fun Chip(text: String, on: Boolean, count: Int? = null, dot: Color? = null, onClick: () -> Unit) {
    val sh = RoundedCornerShape(12.dp)
    val bg by animateColorAsState(if (on) C.ink else C.surface, label = "chip")
    val fg by animateColorAsState(if (on) C.bg else C.ink2, label = "chipf")
    Row(
        Modifier.press(onClick = onClick).height(40.dp).clip(sh).background(bg).border(1.dp, if (on) C.ink else C.line, sh).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (dot != null) Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        T(text, 14.sp, 500, fg, max = 1)
        if (count != null) T("$count", 12.sp, 500, fg.copy(alpha = .75f))
    }
}

@Composable
fun ChipRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) =
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)

/** Маркер с иконка: „Харесва“, размери, интереси за избор. */
@Composable
fun Like(icon: String, text: String, on: Boolean = false, dashed: Boolean = false, onClick: (() -> Unit)? = null) {
    val sh = RoundedCornerShape(12.dp)
    Row(
        (if (onClick != null) Modifier.press(onClick = onClick) else Modifier).heightIn(min = 40.dp).clip(sh)
            .background(if (on) C.primarySoft else if (dashed) Color.Transparent else C.surface)
            .then(if (dashed) Modifier.dashed(12.dp) else Modifier.border(1.dp, if (on) C.primary else C.line, sh)).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Ic(icon, C.primary, 18.dp)
        T(text, 14.sp, 400, if (on) C.primaryInk else if (dashed) C.ink2 else C.ink)
    }
}

fun Modifier.dashed(r: Dp, w: Dp = 1.5.dp) = drawBehind {
    drawRoundRect(C.line, cornerRadius = CornerRadius(r.toPx()), style = Stroke(w.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
}

@Composable
fun Tag(g: String) {
    val (fg, bg) = groupColors(g)
    T(g, 11.5.sp, 600, fg, Modifier.clip(CircleShape).background(bg).padding(horizontal = 8.dp, vertical = 2.dp), max = 1)
}

@Composable
fun Sec(title: String, right: String? = null, modifier: Modifier = Modifier, count: Int? = null, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        T(title, 15.sp, 600)
        if (count != null) T(" · $count", 13.sp, 400, C.ink3)
        Spacer(Modifier.weight(1f))
        if (right != null) T(right, 13.sp, 400, C.ink3)
        action?.invoke()
    }
}

/** Голямата заоблена карта със списък. */
@Composable
fun ListCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val sh = RoundedCornerShape(24.dp)
    Column(modifier.padding(horizontal = 16.dp).fillMaxWidth().soft(sh).clip(sh).background(C.surface), content = content)
}
@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = ListCard(modifier.padding(top = 12.dp)) { Column(Modifier.padding(18.dp), content = content) }

@Composable
fun Line() = Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))

@Composable
fun Blank(title: String?, text: String) = ListCard {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (title != null) T(title, 16.sp, 700, modifier = Modifier.padding(bottom = 4.dp), align = androidx.compose.ui.text.style.TextAlign.Center)
        T(text, 14.5.sp, 400, C.ink2, line = 1.5f, align = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

/** „2 дни“ вдясно на реда. */
@Composable
fun Days(days: Int?) {
    val soon = days != null && days <= 14
    Column(horizontalAlignment = Alignment.End) {
        T(when (days) { null -> "—"; 0 -> "Днес"; else -> "$days" }, if (days == 0) 16.sp else 20.sp, 700, if (soon) C.primary else C.ink, line = 1.05f)
        if (days != 0) T(when (days) { null -> "без повод"; 1 -> "ден"; else -> "дни" }, 12.sp, 400, C.ink3)
    }
}

// ---------- полета ----------
@Composable
fun Lbl(text: String, opt: String? = null, modifier: Modifier = Modifier) = Row(modifier.padding(bottom = 8.dp)) {
    T(text, 13.sp, 600, C.ink2); if (opt != null) T(" · $opt", 13.sp, 400, C.ink3)
}

@Composable
fun Box52(bad: Boolean = false, focus: Boolean = false, modifier: Modifier = Modifier, tall: Boolean = false, content: @Composable RowScope.() -> Unit) {
    val sh = RoundedCornerShape(14.dp)
    val bc by animateColorAsState(if (bad || focus) C.primary else C.line, label = "bc")
    Row(
        modifier.fillMaxWidth().then(if (focus) Modifier.drawBehind {
            val d = 3.dp.toPx()
            drawRoundRect(C.primary.copy(alpha = .18f), androidx.compose.ui.geometry.Offset(-d, -d), androidx.compose.ui.geometry.Size(size.width + 2 * d, size.height + 2 * d), CornerRadius(17.dp.toPx()))
        } else Modifier).clip(sh).background(C.bg).border(1.5.dp, bc, sh).heightIn(min = if (tall) 76.dp else 52.dp).padding(horizontal = 14.dp, vertical = if (tall) 12.dp else 0.dp),
        verticalAlignment = if (tall) Alignment.Top else Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), content = content
    )
}

@Composable
fun Input(
    value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier, bad: Boolean = false, icon: String? = null, suffix: String? = null,
    keyboard: KeyboardType = KeyboardType.Text, tall: Boolean = false, max: Int = 120, focus: FocusRequester? = null, done: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null
) {
    var f by remember { mutableStateOf(false) }
    Box52(bad, f, modifier, tall) {
        if (icon != null) Ic(icon, C.primary, 20.dp)
        Box(Modifier.weight(1f), contentAlignment = if (tall) Alignment.TopStart else Alignment.CenterStart) {
            if (value.isEmpty()) T(hint, 16.sp, 400, C.ink3, max = if (tall) 3 else 1)
            BasicTextField(
                value, { if (it.length <= max) onChange(it) },
                Modifier.fillMaxWidth().then(if (focus != null) Modifier.focusRequester(focus) else Modifier).onFocusChanged { f = it.isFocused },
                textStyle = TextStyle(fontFamily = Roboto, fontWeight = FontWeight.Normal, fontSize = 16.sp, color = C.ink, lineHeight = 22.sp),
                cursorBrush = SolidColor(C.primary), singleLine = !tall,
                keyboardOptions = KeyboardOptions(if (keyboard == KeyboardType.Text) KeyboardCapitalization.Sentences else KeyboardCapitalization.None, keyboardType = keyboard, imeAction = if (tall) ImeAction.Default else if (done != null) ImeAction.Done else ImeAction.Next),
                keyboardActions = if (done != null) KeyboardActions(onDone = { done() }) else KeyboardActions.Default
            )
        }
        if (suffix != null) T(suffix, 16.sp, 600, C.ink2)
        trailing?.invoke()
    }
}

/** Падащ избор в стила на полетата. */
@Composable
fun Select(items: List<String>, index: Int, hint: String, modifier: Modifier = Modifier, icon: String? = null, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Box52(focus = open, modifier = Modifier.press(hint, .985f) { open = true }) {
            if (icon != null) Ic(icon, C.primary, 18.dp)
            T(items.getOrNull(index) ?: hint, 16.sp, 400, if (index in items.indices) C.ink else C.ink3, Modifier.weight(1f), max = 1)
            Ic("chev", C.ink3, 18.dp, Modifier.rotate(90f))
        }
        DropdownMenu(open, { open = false }, Modifier.heightIn(max = 360.dp), containerColor = C.surface, shape = RoundedCornerShape(16.dp)) {
            items.forEachIndexed { i, s ->
                Row(Modifier.press(scale = 1f) { open = false; onPick(i) }.background(if (i == index) C.primarySoft else Color.Transparent).fillMaxWidth().widthIn(min = 120.dp).padding(horizontal = 16.dp, vertical = 12.dp)) {
                    T(s, 16.sp, if (i == index) 600 else 400, if (i == index) C.primaryInk else C.ink)
                }
            }
        }
    }
}

@Composable
fun Seg(items: List<Pair<String?, String>>, on: Int, modifier: Modifier = Modifier, cols: Int = items.size, onPick: (Int) -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.surface2).padding(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items.withIndex().chunked(cols).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { (i, x) ->
                    val sel = i == on; val sh = RoundedCornerShape(12.dp)
                    val bg by animateColorAsState(if (sel) C.surface else C.surface2, label = "seg")
                    Row(
                        Modifier.weight(1f).press { onPick(i) }.then(if (sel) Modifier.soft(sh, 3.dp) else Modifier).clip(sh).background(bg).height(48.dp),
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                    ) {
                        x.first?.let { Ic(it, if (sel) C.primary else C.ink2, 18.dp); Spacer(Modifier.width(6.dp)) }
                        T(x.second, 14.5.sp, if (sel) 600 else 500, if (sel) C.ink else C.ink2, max = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun Switch(on: Boolean) {
    val x by androidx.compose.animation.core.animateDpAsState(if (on) 24.dp else 4.dp, androidx.compose.animation.core.spring(.6f, 600f), label = "sw")
    val bg by animateColorAsState(if (on) C.primary else C.surface3, label = "swb")
    Box(Modifier.size(52.dp, 32.dp).clip(CircleShape).background(bg)) {
        Box(Modifier.padding(start = x, top = 4.dp).size(24.dp).clip(CircleShape).background(if (on) C.onPrimary else C.surface))
    }
}

@Composable
fun Help(text: String, warn: Boolean = false, icon: String? = null, modifier: Modifier = Modifier) = Row(modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    if (icon != null) Ic(icon, if (warn) C.gold else C.ink3, 18.dp)
    T(text, 12.5.sp, if (warn) 500 else 400, if (warn) C.gold else C.ink3)
}
@Composable
fun Err(text: String) = T(text, 12.5.sp, 500, C.primary, Modifier.padding(top = 6.dp))

@Composable
fun Tile(icon: String, tone: Char, size: Dp = 52.dp, r: Dp = 16.dp) {
    val (fg, bg) = toneColors(tone)
    Box(Modifier.size(size).clip(RoundedCornerShape(r)).background(bg), contentAlignment = Alignment.Center) { Ic(icon, fg, if (size < 48.dp) 20.dp else 24.dp) }
}
