package bg.ivo.podaratsi.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import bg.ivo.podaratsi.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import kotlin.math.roundToInt

/** Снимка от камерата или галерията, вече намалена и изправена. */
private class Picker(val camera: () -> Unit, val gallery: () -> Unit)

@Composable
private fun rememberPicker(max: Int, onPick: (Bitmap) -> Unit): Picker {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    val file = remember { File(File(ctx.cacheDir, "shot").apply { mkdirs() }, "shot.jpg") }
    fun take(u: Uri) { scope.launch { val b = withContext(Dispatchers.IO) { Store.decode(ctx, u, max) }; if (b != null) onPick(b) else Ui.say("Не успях да прочета снимката") } }
    val uri = remember { runCatching { FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file) }.getOrDefault(Uri.EMPTY) }
    val cam = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) take(uri) }
    val gal = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) take(u) }
    return Picker(
        { runCatching { cam.launch(uri) }.onFailure { Ui.say("Няма приложение за камера") } },
        { runCatching { gal.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }.onFailure { Ui.say("Галерията не се отвори") } })
}

@Composable
private fun ColumnScope.Body(scroll: androidx.compose.foundation.ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.weight(1f, fill = false).verticalScroll(scroll).padding(horizontal = 20.dp).padding(bottom = 8.dp), content = content)

@Composable
private fun Foot(text: String, onSave: () -> Unit) = Row(Modifier.navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Btn("Отказ", null, K.GHOST) { Ui.sheet = null }
    Btn(text, "check", K.FILLED, Modifier.weight(1f), onClick = onSave)
}

@Composable
private fun Fld(label: String, opt: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Column(modifier.padding(top = 14.dp)) { Lbl(label, opt); content() }

/** Изтриване с второ натискане. */
@Composable
private fun Danger(text: String, onClick: () -> Unit) {
    var sure by remember { mutableStateOf(false) }
    LaunchedEffect(sure) { if (sure) { delay(4000); sure = false } }
    Btn(if (sure) "Натисни пак, за да изтриеш" else text, "trash", K.DANGER, Modifier.fillMaxWidth().padding(top = 20.dp)) { if (sure) onClick() else sure = true }
}

/** Ден и месец (по желание и година). */
@Composable
private fun DateRow(md: String, onChange: (String) -> Unit, year: String? = null, onYear: (String) -> Unit = {}, yearHint: String = "Година") {
    // Пази и половин избор (само ден), докато се допълни.
    var d by remember(md) { mutableIntStateOf(md.substringAfter('-', "").toIntOrNull() ?: 0) }
    var m by remember(md) { mutableIntStateOf(md.substringBefore('-').toIntOrNull() ?: 0) }
    fun put() { if (d > 0 && m > 0) onChange("%02d-%02d".format(m, minOf(d, java.time.YearMonth.of(2024, m).lengthOfMonth()))) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Select((1..31).map { "$it" }, d - 1, "Ден", Modifier.weight(1f)) { d = it + 1; put() }
        Select(MonF, m - 1, "Месец", Modifier.weight(if (year == null) 1.6f else 1.45f)) { m = it + 1; put() }
        if (year != null) Input(year, { s -> onYear(s.filter { it.isDigit() }.take(4)) }, yearHint, Modifier.weight(1.05f), keyboard = KeyboardType.Number)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnScope.PersonSheet(p: Person?, focus: String, bind: Idea? = null, give: Boolean = false) {
    val ctx = LocalContext.current; val fm = LocalFocusManager.current
    var name by remember { mutableStateOf(p?.name ?: "") }; var nameErr by remember { mutableStateOf(false) }
    var group by remember { mutableStateOf(p?.group ?: Ui.filter.takeIf { it in Groups } ?: Groups[0]) }
    var bd by remember { mutableStateOf(p?.bd ?: "") }; var by by remember { mutableStateOf(p?.birthYear?.takeIf { it > 0 }?.toString() ?: "") }; var byErr by remember { mutableStateOf(false) }
    var nd by remember { mutableStateOf(p?.nd ?: "") }; var ndAuto by remember { mutableStateOf(false) }
    var xmas by remember { mutableStateOf(p?.xmas ?: true) }
    var oName by remember { mutableStateOf(p?.oName ?: "") }; var oDate by remember { mutableStateOf(p?.oDate ?: "") }; var oErr by remember { mutableStateOf(false) }
    var likes by remember { mutableStateOf(p?.likes ?: "") }
    var budget by remember { mutableStateOf(p?.budget?.let { num(it) } ?: "") }; var bErr by remember { mutableStateOf(false) }
    var photo by remember { mutableStateOf(p?.photo ?: "") }
    var sizes by remember { mutableStateOf(p?.sizes ?: Sizes()) }
    val pick = rememberPicker(1600) { b -> Ui.crop = Ui.Crop(b) { c -> photo = Store.savePhoto(c) } }
    val ask = rememberNotifAsk()
    val scroll = rememberScrollState(); val scope = rememberCoroutineScope()
    val pos = remember { HashMap<String, Int>() }; val fr = remember { mapOf("name" to FocusRequester(), "likes" to FocusRequester(), "budget" to FocusRequester(), "sizes" to FocusRequester()) }
    fun mark(k: String) = Modifier.onGloballyPositioned { pos[k] = it.positionInParent().y.roundToInt() }
    LaunchedEffect(Unit) {
        delay(350)
        if (focus.isNotEmpty() && focus != "photo") { scroll.animateScrollTo(((pos[focus] ?: 0) - 60).coerceAtLeast(0)); runCatching { fr[focus]?.requestFocus() } }
        else if (p == null && focus.isEmpty()) runCatching { fr["name"]?.requestFocus() }
    }
    fun save() {
        val n = name.trim(); val b = if (budget.isBlank()) null else parseMoney(budget); val y = by.toIntOrNull() ?: 0
        nameErr = n.isEmpty(); oErr = oName.isBlank() != oDate.isEmpty(); bErr = budget.isNotBlank() && b == null; byErr = by.isNotEmpty() && y !in 1900..LocalDate.now().year
        val bad = when { nameErr -> "name"; byErr -> "bd"; oErr -> "o"; bErr -> "budget"; else -> null }
        if (bad != null) { scope.launch { scroll.animateScrollTo(((pos[bad] ?: 0) - 60).coerceAtLeast(0)) }; return }
        fm.clearFocus()
        val clean = likes.split(',', ';', '\n').map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", ")
        val cur = p?.let { Store.db.person(it.id) }
        val r = (cur ?: Person(uid(), n, tint = Store.db.people.size)).copy(name = n, group = group, bd = bd, birthYear = if (bd.isEmpty()) 0 else y, nd = nd, xmas = xmas, oName = oName.trim(), oDate = oDate, likes = clean,
            budget = b?.takeIf { it > 0 }, photo = photo, sizes = Sizes(sizes.clothes.trim(), sizes.shoes.trim(), sizes.ring.trim(), sizes.other.trim()))
        if (cur != null) { Store.update { it.with(r) }; Ui.sheet = null; Ui.say("Промените са запазени") }
        else {
            Store.update { d -> d.copy(people = d.people + r).let { if (bind != null) Ui.bound(it, bind, r, give) else it } }
            if (bind != null && give) Ui.confetti++
            Ui.open(Tab.PEOPLE); Ui.go(Scr.One(r.id)); Ui.sheet = null; Ui.say(if (bind != null) "Добавих „$n“ и свързах идеята" else "Добавих „$n“")
        }
        if (Store.db.prefs.remind && !Store.db.prefs.askedNotif && Occs.of(r).isNotEmpty()) { Store.prefs { it.copy(askedNotif = true) }; ask {} }
    }
    SheetHead(if (p == null) "Нов човек" else "Редакция")
    Body(scroll) {
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.press("Снимка на човека", .94f) { pick.gallery() }) {
                if (photo.isNotEmpty() || name.isNotBlank()) Avatar(Person("", name.ifBlank { "?" }, group, tint = p?.tint ?: 0, photo = photo), 84.dp, 32.sp)
                else Box(Modifier.size(84.dp).clip(CircleShape).background(C.surface2), contentAlignment = Alignment.Center) { Ic("camera", C.ink3, 30.dp) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Small("camera", "Снимай", Modifier.weight(1f)) { pick.camera() }; Small("image", "Галерия", Modifier.weight(1f)) { pick.gallery() } }
                if (photo.isNotEmpty()) Row(Modifier.press { photo = "" }.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { Ic("trash", C.ink3, 16.dp); T("Махни снимката", 13.sp, 500, C.ink2) }
                else T("Снимката е по желание", 12.5.sp, 400, C.ink3)
            }
        }
        Fld("Име", modifier = mark("name")) {
            Input(name, { name = it; nameErr = false
                val f = NameDays.of(it)
                if (f != null && (nd.isEmpty() || ndAuto)) { nd = f.md; ndAuto = true } else if (f == null && ndAuto) { nd = ""; ndAuto = false }
            }, "Например Мама или Иван", bad = nameErr, max = 40, focus = fr["name"])
            if (nameErr) Err("Напиши име.")
        }
        Fld("Група") { Seg(Groups.map { null to it }, Groups.indexOf(group), cols = 2) { group = Groups[it] } }
        Fld("Рожден ден", modifier = mark("bd")) {
            DateRow(bd, { bd = it }, by, { by = it; byErr = false })
            val y = by.toIntOrNull(); val o = Dates.next(bd, LocalDate.now())
            if (byErr) Err("Годината е между 1900 и ${LocalDate.now().year}.")
            else if (y != null && y in 1900..LocalDate.now().year && o != null) Help("${o.long().replaceFirstChar { it.uppercase() }} ${o.year}: става на ${o.year - y} г.") else Help("Годината е по желание – за да пише на колко става.")
            if (bd.isNotEmpty()) Clear("Без рожден ден") { bd = ""; by = "" }
        }
        Fld("Имен ден") {
            val f = NameDays.title(nd)
            if (Dates.isMoving(nd)) Box52 { Ic("star", C.gold, 18.dp); T("$f · тази година е ${Dates.inYear(nd, LocalDate.now().year)!!.long()}", 15.sp, modifier = Modifier.weight(1f), max = 2) }
            else DateRow(nd, { nd = it; ndAuto = false })
            if (ndAuto && nd.isNotEmpty()) Help("Попълнен по името: $f" + (if (Dates.isMoving(nd)) " – датата се мести с Великден." else ", ${Dates.next(nd, LocalDate.now())!!.long()}."))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (nd.isNotEmpty()) Clear("Без имен ден") { nd = ""; ndAuto = false }
                if (!Dates.isMoving(nd)) Moving { nd = it; ndAuto = false }
            }
        }
        Row(Modifier.padding(top = 14.dp).press(scale = .985f) { xmas = !xmas }) { Box52 { Ic("tree", C.teal, 20.dp); T("Подарък и за Коледа", 15.sp, modifier = Modifier.weight(1f).padding(vertical = 14.dp)); Switch(xmas) } }
        Fld("Собствен повод", "по желание", mark("o")) {
            Input(oName, { oName = it; oErr = false }, "Годишнина, сватба, размяна в офиса", max = 40); Spacer(Modifier.height(8.dp)); DateRow(oDate, { oDate = it; oErr = false })
            if (oErr) Err("Попълни и името, и датата на повода.")
            if (oDate.isNotEmpty() || oName.isNotEmpty()) Clear("Без собствен повод") { oName = ""; oDate = ""; oErr = false }
        }
        Fld("Какво харесва", modifier = mark("likes")) {
            Input(likes, { likes = it }, "градинарство, чай, книги", max = 300, focus = fr["likes"])
            val cur = likes.split(',', ';').map { it.trim().lowercase() }
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Catalog.interests.forEach { t ->
                    val on = t.lowercase() in cur
                    Like(if (on) "check" else Catalog.of(t).firstOrNull()?.icon ?: "heart", t, on) {
                        val l = likes.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }
                        likes = (if (on) l.filterNot { it.equals(t, true) } else l + (if (l.isEmpty()) t else t.lowercase())).joinToString(", ")
                    }
                }
            }
        }
        Fld("Размери", "по желание", mark("sizes")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Input(sizes.clothes, { sizes = sizes.copy(clothes = it) }, "Дрехи", Modifier.weight(1f), max = 12, focus = fr["sizes"])
                Input(sizes.shoes, { sizes = sizes.copy(shoes = it) }, "Обувки", Modifier.weight(1f), max = 12)
                Input(sizes.ring, { sizes = sizes.copy(ring = it) }, "Пръстен", Modifier.weight(1f), max = 12)
            }
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Дрехи" to sizes.clothes, "Обувки" to sizes.shoes, "Пръстен" to sizes.ring).forEach { (l, v) -> T(if (v.isEmpty()) "" else l, 11.5.sp, 400, C.ink3, Modifier.weight(1f).padding(start = 14.dp)) } }
            Spacer(Modifier.height(4.dp)); Input(sizes.other, { sizes = sizes.copy(other = it) }, "Друго: панталон 32/34, не носи вълна…", max = 80)
        }
        Fld("Бюджет за подарък", modifier = mark("budget")) {
            Input(budget, { budget = it; bErr = false }, "50", suffix = "€", keyboard = KeyboardType.Decimal, bad = bErr, max = 9, focus = fr["budget"], done = { save() })
            if (bErr) Err("Въведи сума, например 60.") else Help("За всеки повод поотделно – Коледа не намалява бюджета за рождения ден.")
        }
        if (p != null) Danger("Изтрий човека") { Ui.deletePerson(p) }
    }
    Foot("Запази") { save() }
}

@Composable
private fun Small(icon: String, t: String, modifier: Modifier = Modifier, onClick: () -> Unit) = Row(modifier.press(onClick = onClick).clip(CircleShape).background(C.primarySoft).heightIn(min = 44.dp).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
    Ic(icon, C.primaryInk, 18.dp); Spacer(Modifier.width(6.dp)); T(t, 14.sp, 600, C.primaryInk, max = 1)
}
@Composable
private fun Clear(t: String, onClick: () -> Unit) = Box(Modifier.press(onClick = onClick).padding(vertical = 8.dp)) { T(t, 13.sp, 600, C.primary) }

@Composable
private fun Moving(onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Clear("Подвижен празник…") { open = true }
        androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = C.surface, shape = RoundedCornerShape(16.dp)) {
            NameDays.movingFeasts.forEach { f ->
                Column(Modifier.press(scale = 1f) { open = false; onPick(f.md) }.fillMaxWidth().padding(horizontal = 16.dp, vertical = 9.dp)) { T(f.title, 15.sp, 500); T(Dates.next(f.md, LocalDate.now())!!.let { "${it.long()} ${it.year}" }, 12.5.sp, 400, C.ink3) }
            }
        }
    }
}

// ================= Идея =================
@Composable
fun ColumnScope.IdeaSheet(pid: String?, idea: Idea?, draft: Draft?) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val clip = LocalClipboardManager.current; val fm = LocalFocusManager.current
    val people = remember { Store.db.people.sortedWith(compareBy({ Occs.next(it)?.days ?: 9999 }, { it.name })) }
    val owner = Store.db.person(pid)
    // null = без човек; може да се свърже и по-късно.
    var selId by remember { mutableStateOf(owner?.id) }; val sel = Store.db.person(selId)
    var text by remember { mutableStateOf(idea?.text ?: draft?.text ?: "") }; var textErr by remember { mutableStateOf(false) }
    var price by remember { mutableStateOf(idea?.price?.let { num(it) } ?: "") }; var priceErr by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf(idea?.note ?: "") }
    var url by remember { mutableStateOf(idea?.url ?: draft?.url ?: "") }
    var photo by remember { mutableStateOf(idea?.photo ?: "") }
    var status by remember { mutableStateOf(idea?.status ?: St.IDEA) }
    var given by remember { mutableStateOf(idea?.givenDate) }
    val occs = sel?.let { Occs.of(it) } ?: emptyList()
    var occ by remember(selId) { mutableStateOf(if (idea != null && sel?.id == owner?.id) idea.occ else occs.firstOrNull()?.label ?: "") }
    var busy by remember { mutableStateOf(false) }; var msg by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    val pick = rememberPicker(1400) { photo = Store.savePhoto(it) }
    val link = PageReader.extractUrl(url.trim().let { if (it.isNotEmpty() && !it.startsWith("http", true) && it.contains('.') && !it.contains(' ')) "https://$it" else it })
    val fr = remember { FocusRequester() }

    /** Името, цената и снимката от страницата – само в празните полета. */
    fun read(u: String, shared: Boolean = false) {
        if (busy) return
        busy = true; msg = null; fm.clearFocus()
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { PageReader.read(u) } }
            val x = r.getOrNull()
            if (x == null) msg = (when ((r.exceptionOrNull() as? FetchError)?.kind) {
                FailKind.NET -> "Няма връзка. Линкът е запазен – опитай пак по-късно."; FailKind.GONE -> "Страницата вече не съществува."
                else -> "${PageReader.storeOf(u)} не дава данните. Линкът остава – допълни името и цената."
            }) to true
            else {
                val got = ArrayList<String>()
                if (text.isBlank() || shared) { text = x.name.take(120); got += "името" }
                if (price.isBlank()) x.eur?.let { price = num(it); got += "цената" }
                if (photo.isEmpty() && x.image != null) {
                    val b = withContext(Dispatchers.IO) { PageReader.image(x.image)?.let { Store.decode(it, 1400) } }
                    if (b != null && photo.isEmpty()) { photo = withContext(Dispatchers.IO) { Store.savePhoto(b) }; got += "снимката" }
                }
                msg = if (got.isEmpty()) "Нищо ново – полетата вече са попълнени." to false else "Попълних " + (if (got.size > 1) got.dropLast(1).joinToString(", ") + " и " + got.last() else got[0]) + " от ${PageReader.storeOf(u)}." to false
            }
            busy = false
        }
    }
    LaunchedEffect(Unit) {
        if (draft?.image != null) {
            val f = withContext(Dispatchers.IO) { Store.decode(ctx, draft.image, 1400)?.let { Store.savePhoto(it) } }
            if (f != null) photo = f else Ui.say("Не успях да прочета снимката")
        }
        if (draft != null && draft.url.isNotEmpty()) read(draft.url, shared = true)
        else if (idea == null) { delay(350); runCatching { fr.requestFocus() } }
    }
    fun save() {
        val t = text.trim(); val pr = if (price.isBlank()) null else parseMoney(price)
        textErr = t.isEmpty(); priceErr = price.isNotBlank() && pr == null
        if (textErr || priceErr) return
        fm.clearFocus()
        val before = Store.db; val prev = idea?.status
        var i = (idea ?: Idea(uid(), t, created = System.currentTimeMillis())).copy(text = t, price = pr, note = note.trim(), url = link ?: url.trim(), photo = photo, occ = occ, given = if (status == St.GIVEN) given?.toString() ?: "" else "")
        i = Ui.applyStatus(sel, i, status)
        val moved = idea != null && owner?.id != sel?.id
        Store.set(before.place(i, sel?.id)); Ui.sheet = null
        if (status == St.GIVEN && prev != St.GIVEN) Ui.confetti++
        Ui.say(when { idea == null -> if (sel == null) "Добавено в общите идеи" else "Добавено в идеите за ${sel.name}"; prev != status -> Ui.statusMsg(status); moved -> if (sel == null) "Вече е без човек" else if (owner == null) "Свързано с ${sel.name}" else "Преместено при ${sel.name}"; else -> "Идеята е запазена" }, before)
    }

    SheetHead(if (idea == null) "Нова идея" else "Редакция на идея")
    Body {
        Lbl("За кого", modifier = Modifier.padding(top = 6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // При свързана идея човекът е пръв, а „Без човек“ – веднага след него.
            val none: @Composable () -> Unit = {
                val on = sel == null
                Row(Modifier.press { selId = null; if (status == St.GIVEN) status = St.BOUGHT }.clip(CircleShape).background(if (on) C.primarySoft else C.surface).border(if (on) 2.dp else 1.dp, if (on) C.primary else C.line, CircleShape).height(46.dp).padding(start = 6.dp, end = 14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(C.surface2), contentAlignment = Alignment.Center) { Ic("bulb", C.ink2, 18.dp) }
                    T("Без човек", 14.5.sp, 500, if (on) C.primaryInk else C.ink, max = 1); if (on) Ic("check", C.primaryInk, 18.dp)
                }
            }
            if (owner == null) none()
            people.sortedBy { if (it.id == owner?.id) 0 else 1 }.forEach { q ->
                val on = q.id == sel?.id
                Row(Modifier.press { selId = q.id }.clip(CircleShape).background(if (on) C.primarySoft else C.surface).border(if (on) 2.dp else 1.dp, if (on) C.primary else C.line, CircleShape).height(46.dp).padding(start = 6.dp, end = 14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Avatar(q, 34.dp, 14.sp); T(q.name, 14.5.sp, 500, if (on) C.primaryInk else C.ink, Modifier.widthIn(max = 170.dp), max = 1); if (on) Ic("check", C.primaryInk, 18.dp) }
                if (q.id == owner?.id) none()
            }
        }
        if (sel == null) Help("Идеята остава в общия списък. Можеш да я свържеш с човек и по-късно.")
        // Снимката: голяма горе, докосни за цял екран.
        if (photo.isNotEmpty()) Box(Modifier.padding(top = 14.dp).fillMaxWidth().height(210.dp).clip(RoundedCornerShape(20.dp)).background(if (C.dark) C.surface2 else Color.White).border(1.dp, C.line, RoundedCornerShape(20.dp))) {
            Photo(photo, Modifier.fillMaxSize().press("Виж снимката", 1f) { Ui.photo = photo }, 1000, ContentScale.Fit)
            Row(Modifier.align(Alignment.BottomEnd).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(Triple("camera", "Снимай") { pick.camera() }, Triple("image", "Друга снимка") { pick.gallery() }, Triple("trash", "Махни снимката") { photo = "" }).forEach { (ic, l, f) ->
                Box(Modifier.press(l, .88f, onClick = f).size(42.dp).clip(CircleShape).background(Color(0xFF221B19).copy(alpha = .72f)), contentAlignment = Alignment.Center) { Ic(ic, Color.White, 20.dp) } } }
        }
        Fld("Идея") {
            Input(text, { text = it; textErr = false }, "Какво да подариш?", bad = textErr, focus = fr)
            if (textErr) Err("Напиши идеята.")
            val hit = if (text.trim().length >= 3) sel?.givenList?.firstOrNull { it.id != idea?.id && Catalog.similar(text, it.text) } else null
            if (hit != null) Help("Прилича на „${hit.text}“, подарено ${hit.givenDate?.let { "през ${it.year}" } ?: "преди"}.", warn = true, icon = "history")
        }
        Fld("Линк", "от магазина") {
            Input(url, { url = it; msg = null }, "Постави адреса на продукта", icon = "link", keyboard = KeyboardType.Uri, max = 2000, done = { link?.let { read(it) } }, trailing = {
                if (url.isEmpty()) Box(Modifier.press { clip.getText()?.text?.let { t -> PageReader.extractUrl(t) }?.let { url = it; read(it) } ?: Ui.say("Няма копиран линк") }.padding(vertical = 12.dp)) { T("Постави", 14.sp, 600, C.primary) }
                else Box(Modifier.press("Изчисти линка") { url = ""; msg = null }.padding(8.dp)) { Ic("close", C.ink3, 18.dp) }
            })
            if (link != null) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Small("ext", "Отвори в магазина", Modifier.weight(1.45f)) { openUrl(ctx, link) }
                Small("down", if (busy) "Чета…" else "Попълни", Modifier.weight(1f)) { read(link) }
            }
            if (busy) Help("Чета страницата на ${link?.let { PageReader.storeOf(it) } ?: "магазина"}…") else msg?.let { (m, w) -> Help(m, warn = w, icon = if (w) "history" else "check") }
            if (url.isEmpty()) Help("Или от Chrome: „Сподели“ → Подаръци.")
        }
        if (photo.isEmpty()) Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Triple("camera", "Снимай") { pick.camera() }, Triple("image", "От галерията") { pick.gallery() }).forEach { (ic, l, f) ->
                Row(Modifier.weight(1f).press(onClick = f).dashed(14.dp).heightIn(min = 52.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) { Ic(ic, C.primary, 20.dp); Spacer(Modifier.width(8.dp)); T(l, 14.5.sp, 500, C.ink2) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Fld("Цена", modifier = Modifier.weight(1f)) { Input(price, { price = it; priceErr = false }, "0", suffix = "€", keyboard = KeyboardType.Decimal, bad = priceErr, max = 10) }
            val labels = (occs.map { it.label } + occ).filter { it.isNotEmpty() }.distinct()
            if (sel != null) Fld("Повод", modifier = Modifier.weight(1.4f)) { Select(labels + "Без повод", if (occ.isEmpty()) labels.size else labels.indexOf(occ), "Повод", icon = if (occ.isEmpty()) "cal" else Occs.icon(occ)) { occ = labels.getOrElse(it) { "" } } }
        }
        if (priceErr) Err("Въведи цена с цифри, например 24.")
        val o = occs.firstOrNull { it.label == occ }
        if (sel != null && o != null) Help("Купено за ${Occs.forText(occ)}: " + eur(Occs.spent(sel, o)) + (if (sel.hasBudget) " от ${eur(sel.budget!!)}" else ""))
        Fld("Бележка") { Input(note, { note = it }, "Размер, цвят, къде се продава…", tall = true, max = 500) }
        if (sel != null && sel.sizes.any) Help("Размери: " + listOf("дрехи" to sel.sizes.clothes, "обувки" to sel.sizes.shoes, "пръстен" to sel.sizes.ring, "" to sel.sizes.other).filter { it.second.isNotBlank() }.joinToString(" · ") { (it.first + " " + it.second).trim() }, icon = "ruler")
        Fld("Статус") { Seg(listOf("bulb" to "Идея", "cart" to "Купен", "gift" to "Подарен").take(if (sel == null) 2 else 3), status.ordinal) { status = St.entries[it] } }
        AnimatedVisibility(status == St.GIVEN) {
            val g = given ?: LocalDate.now(); val now = LocalDate.now(); val years = (now.year downTo now.year - 25).toList()
            Fld("Кога е подарен") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    fun put(m: Int, y: Int) { given = java.time.YearMonth.of(y, m).let { ym -> if (m == now.monthValue && y == now.year) now else ym.atDay(15) }.let { if (it.isAfter(now)) now else it } }
                    Select(MonF, g.monthValue - 1, "Месец", Modifier.weight(1.4f)) { put(it + 1, g.year) }
                    Select(years.map { "$it" }, years.indexOf(g.year), "Година", Modifier.weight(1f)) { put(g.monthValue, years[it]) }
                }
            }
        }
        if (idea != null) Danger("Изтрий идеята") { val b = Store.db; Store.set(b.drop(idea.id)); Ui.sheet = null; Ui.say("Идеята е изтрита", b) }
    }
    Foot("Запази идеята") { save() }
}

// ================= За кого е =================
@Composable
fun ColumnScope.BindSheet(idea: Idea, give: Boolean) {
    val people = Store.db.people.map { it to Occs.next(it) }.sortedWith(compareBy({ it.second?.days ?: 9999 }, { it.first.name }))
    SheetHead(if (give) "На кого го подари?" else "За кого е?")
    Row(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.surface2).padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (idea.photo.isNotEmpty()) Photo(idea.photo, Modifier.size(44.dp).clip(RoundedCornerShape(11.dp)), 160)
        else Box(Modifier.size(44.dp).clip(RoundedCornerShape(11.dp)).background(C.surface), contentAlignment = Alignment.Center) { Ic("gift", C.primary, 22.dp) }
        T(idea.text, 15.sp, 600, modifier = Modifier.weight(1f), max = 2)
        idea.price?.let { T(eur(it), 15.sp, 700, max = 1) }
    }
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
        people.forEachIndexed { n, (p, o) ->
            // За да не подариш същото втори път.
            val had = p.givenList.firstOrNull { Catalog.similar(idea.text, it.text) }
            Row(Modifier.fillMaxWidth().appear(n).press(scale = .985f) { Ui.bind(idea, p, give) }.heightIn(min = 68.dp).padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Avatar(p, 44.dp, 17.sp)
                Column(Modifier.weight(1f)) {
                    T(p.name, 16.sp, 600, max = 1)
                    if (had != null) T("Вече си подарил „${had.text}“", 13.sp, 500, C.gold, max = 2)
                    else T(o?.let { "${it.label}, ${it.date.long()}" } ?: "Няма зададен повод", 13.sp, 400, C.ink3, max = 1)
                }
                Days(o?.days)
            }
        }
    }
    Row(Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) { Btn("Нов човек", "plus", K.TONAL, Modifier.fillMaxWidth()) { Ui.sheet = Sheet.PersonEdit(null, bind = idea, give = give) } }
}

@Composable
fun ColumnScope.MenuSheet(p: Person) {
    SheetHead(p.name); var sure by remember { mutableStateOf(false) }
    Column(Modifier.navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 12.dp)) {
        listOf<Triple<String, String, () -> Unit>>(Triple("edit", "Редактирай") { Ui.sheet = Sheet.PersonEdit(p) }, Triple("plus", "Нова идея") { Ui.sheet = Sheet.IdeaEdit(p.id, null) }, Triple("spark", "Предложи идеи") { Ui.sheet = null; Ui.go(Scr.Suggest(p.id)) },
            Triple("trash", if (sure) "Натисни пак, за да изтриеш ${p.name}" else "Изтрий човека") { if (sure) Ui.deletePerson(p) else sure = true }).forEachIndexed { i, (ic, t, f) ->
            val c = if (i == 3) C.primary else C.ink
            Row(Modifier.fillMaxWidth().press(scale = .98f, onClick = f).heightIn(min = 56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) { Ic(ic, c); T(t, 16.sp, 400, c) }
        }
    }
}

@Composable
fun ColumnScope.RestoreSheet() {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val n = Store.db.people.size; val f = Store.db.free.size
    val now = plural(n, "човек", "души") + (if (f > 0) " и " + plural(f, "идея", "идеи") + " без човек" else "")
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) scope.launch {
            val b = Store.db
            val ok = withContext(Dispatchers.IO) { runCatching { Store.restore { ctx.contentResolver.openInputStream(u) } }.getOrDefault(false) }
            if (ok) { Ui.sheet = null; Ui.open(Tab.PEOPLE); Ui.filter = "Всички"; Ui.say("Възстановени: " + plural(Store.db.people.size, "човек", "души"), b) } else Ui.say("Файлът не е архив от „Подаръци“")
        }
    }
    SheetHead("Възстановяване")
    T(if (Store.db.empty) "Избери архив (.zip) или стар архив (.json) от предишната версия." else "Данните от архива ще заменят сегашните ($now). След това можеш да натиснеш „Отмени“.", 15.sp, 400, C.ink2, Modifier.padding(horizontal = 20.dp), 1.5f)
    Foot("Избери архив") { open.launch(arrayOf("*/*")) }
}

// ================= Снимки на цял екран =================
@Composable
fun PhotoViewer(name: String, close: () -> Unit) {
    var z by remember { mutableFloatStateOf(1f) }; var o by remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize().background(Color(0xFF0E0A0B)).pointerInput(Unit) {
        detectTransformGestures { _, pan, zoom, _ -> z = (z * zoom).coerceIn(1f, 5f); o = if (z == 1f) Offset.Zero else Offset((o.x + pan.x).coerceIn(-size.width * (z - 1) / 2, size.width * (z - 1) / 2), (o.y + pan.y).coerceIn(-size.height * (z - 1) / 2, size.height * (z - 1) / 2)) }
    }) {
        Photo(name, Modifier.fillMaxSize().graphicsLayer { scaleX = z; scaleY = z; translationX = o.x; translationY = o.y }, 1400, ContentScale.Fit)
        Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp).press("Затвори", .88f, onClick = close).size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = .16f)), contentAlignment = Alignment.Center) { Ic("close", Color.White) }
    }
}

/** Нагласяне на лицето в кръгчето: местиш с пръст, приближаваш с два. */
@Composable
fun CropScreen(b: Bitmap, cancel: () -> Unit, done: (Bitmap) -> Unit) {
    val img = remember(b) { b.asImageBitmap() }
    var z by remember { mutableFloatStateOf(1f) }; var c by remember { mutableStateOf(Offset(b.width / 2f, b.height / 2f)) }
    var side by remember { mutableIntStateOf(1) }
    val min = minOf(b.width, b.height).toFloat()
    /** Страната на изрязания квадрат в пикселите на снимката. */
    fun crop() = min / z
    fun clamp(p: Offset): Offset { val h = crop() / 2; return Offset(p.x.coerceIn(h, b.width - h), p.y.coerceIn(h, b.height - h)) }
    Column(Modifier.fillMaxSize().background(Color(0xFF0E0A0B)).pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }.systemBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        T("Намести снимката", 20.sp, 600, Color.White, Modifier.padding(top = 20.dp))
        T("Мести с един пръст, приближи с два", 14.sp, 400, Color.White.copy(alpha = .75f), Modifier.padding(top = 4.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Canvas(Modifier.padding(24.dp).widthIn(max = 420.dp).fillMaxWidth().aspectRatio(1f).onGloballyPositioned { side = it.size.width }.clipToBounds().pointerInput(b) {
                detectTransformGestures { _, pan, zoom, _ -> z = (z * zoom).coerceIn(1f, 5f); val k = crop() / side; c = clamp(Offset(c.x - pan.x * k, c.y - pan.y * k)) }
            }) {
                val q = crop(); val p = clamp(c); val k = size.width / q
                drawImage(img, IntOffset.Zero, IntSize(b.width, b.height), IntOffset((-(p.x - q / 2) * k).roundToInt(), (-(p.y - q / 2) * k).roundToInt()), IntSize((b.width * k).roundToInt(), (b.height * k).roundToInt()))
                val hole = Path().apply { fillType = PathFillType.EvenOdd; addRect(Rect(Offset.Zero, size)); addOval(Rect(Offset.Zero, size)) }
                drawPath(hole, Color(0xFF0E0A0B).copy(alpha = .66f)); drawCircle(Color.White, size.width / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
            }
        }
        Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.press(onClick = cancel).heightIn(min = 52.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) { T("Отказ", 15.sp, 600, Color.White) }
            Btn("Готово", "check", K.FILLED, Modifier.weight(1f)) {
                val q = crop(); val p = clamp(c); val s = q.roundToInt().coerceIn(1, min.toInt()); val x = (p.x - q / 2).roundToInt().coerceIn(0, b.width - s); val y = (p.y - q / 2).roundToInt().coerceIn(0, b.height - s)
                val cut = Bitmap.createBitmap(b, x, y, s, s)
                done(if (s > 640) Bitmap.createScaledBitmap(cut, 640, 640, true) else cut)
            }
        }
    }
}
