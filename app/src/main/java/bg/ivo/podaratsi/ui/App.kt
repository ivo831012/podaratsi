package bg.ivo.podaratsi.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bg.ivo.podaratsi.data.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Филтрите в раздел „Идеи“. */
enum class IF { ALL, FREE, IDEA, BOUGHT }

enum class Tab(val icon: String, val title: String) { PEOPLE("users", "Хора"), OCC("cal", "Поводи"), IDEAS("bulb", "Идеи"), SETTINGS("cog", "Настройки") }

sealed class Scr {
    data object Tabs : Scr()
    data class One(val id: String) : Scr()
    data class Suggest(val id: String) : Scr()
    data object Christmas : Scr()
}

/** Чернова от „Сподели“: линк, име и/или снимка. */
data class Draft(val url: String = "", val text: String = "", val image: Uri? = null)

sealed class Sheet {
    /** [bind] – идеята, която чака новия човек. */
    data class PersonEdit(val p: Person?, val focus: String = "", val bind: Idea? = null, val give: Boolean = false) : Sheet()
    data class IdeaEdit(val pid: String?, val idea: Idea?, val draft: Draft? = null) : Sheet()
    /** „За кого е?“ – свързва идея без човек; с [give] я отбелязва и като подарена. */
    data class Bind(val idea: Idea, val give: Boolean = false) : Sheet()
    data class Menu(val p: Person) : Sheet()
    data object Restore : Sheet()
}

object Ui {
    val stack = mutableStateListOf<Scr>(Scr.Tabs)
    var tab by mutableStateOf(Tab.PEOPLE)
    var filter by mutableStateOf("Всички")
    var search by mutableStateOf(false)
    var query by mutableStateOf("")
    var ideaFilter by mutableStateOf(IF.ALL)
    var sheet by mutableStateOf<Sheet?>(null)
    var photo by mutableStateOf("")
    class Crop(val b: Bitmap, val done: (Bitmap) -> Unit)
    var crop by mutableStateOf<Crop?>(null)
    var confetti by mutableIntStateOf(0)

    class Snack(val text: String, val undo: Db?)
    var snack by mutableStateOf<Snack?>(null)
    fun say(t: String, undo: Db? = null) { snack = Snack(t, undo) }

    var update by mutableStateOf<UpdateInfo?>(null)
    var updBusy by mutableStateOf(false)
    var updProgress by mutableStateOf<Float?>(null)

    val top get() = stack.last()
    fun go(s: Scr) { stack += s }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun open(t: Tab) { while (stack.size > 1) stack.removeAt(stack.lastIndex); tab = t }

    fun share(d: Draft) {
        crop = null; photo = ""
        sheet = Sheet.IdeaEdit((top as? Scr.One)?.id, null, d)
    }

    // ---------- действия ----------
    fun applyStatus(p: Person?, i: Idea, st: St): Idea = when (st) {
        St.GIVEN -> i.copy(status = st, given = i.given.ifEmpty { java.time.LocalDate.now().toString() }, occ = i.occ.ifEmpty { p?.let { Occs.nearestLabel(it) } ?: "" })
        St.BOUGHT -> i.copy(status = st, given = "", occ = i.occ.ifEmpty { p?.let { Occs.next(it) }?.label ?: "" })
        St.IDEA -> i.copy(status = st, given = "")
    }
    fun statusMsg(s: St) = when (s) { St.IDEA -> "Върнато като идея"; St.BOUGHT -> "Маркирано като „Купен“"; St.GIVEN -> "Маркирано като „Подарен“" }

    /** Идея → Купен → Подарен. */
    fun cycle(p: Person?, i: Idea) {
        if (i.status == St.GIVEN) return
        if (p == null && i.status == St.BOUGHT) { sheet = Sheet.Bind(i, give = true); return }
        val before = Store.db; val st = if (i.status == St.IDEA) St.BOUGHT else St.GIVEN
        Store.set(before.place(applyStatus(p, i, st), p?.id))
        if (st == St.GIVEN) confetti++
        say(statusMsg(st), before)
    }
    /** Свързва идеята с човек, за най-близкия му повод. */
    fun bound(d: Db, i: Idea, p: Person, give: Boolean) = d.place(applyStatus(p, i.copy(occ = if (give) "" else Occs.next(p)?.label ?: ""), if (give) St.GIVEN else i.status), p.id)
    fun bind(i: Idea, p: Person, give: Boolean) {
        val before = Store.db
        Store.set(bound(before, i, p, give)); sheet = null
        if (give) confetti++
        say(if (give) "Подарено на ${p.name}" else "Свързано с ${p.name}", before)
    }
    fun deletePerson(p: Person) {
        val before = Store.db
        Store.update { d -> d.copy(people = d.people.filter { it.id != p.id }) }
        sheet = null; open(Tab.PEOPLE); say("Изтрихме „${p.name}“", before)
    }
}

@Composable
fun App() {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { delay(1500); if (Ui.update == null) Ui.update = Updater.check(ctx) }
    BackHandler(Ui.crop != null || Ui.photo.isNotEmpty() || Ui.sheet != null || Ui.stack.size > 1 || Ui.search || Ui.tab != Tab.PEOPLE) {
        when {
            Ui.crop != null -> Ui.crop = null
            Ui.photo.isNotEmpty() -> Ui.photo = ""
            Ui.sheet != null -> Ui.sheet = null
            Ui.stack.size > 1 -> Ui.back()
            Ui.search -> { Ui.search = false; Ui.query = "" }
            else -> Ui.tab = Tab.PEOPLE
        }
    }
    val db = Store.db
    Box(Modifier.fillMaxSize().background(C.bg)) {
        AnimatedContent(Ui.top, transitionSpec = {
            val fwd = targetState != Scr.Tabs && !(initialState is Scr.Suggest)
            (slideInHorizontally(tween(280)) { if (fwd) it / 4 else -it / 4 } + fadeIn(tween(240))) togetherWith (slideOutHorizontally(tween(280)) { if (fwd) -it / 6 else it / 4 } + fadeOut(tween(160)))
        }, label = "scr") { s ->
            when (s) {
                Scr.Tabs -> Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f)) {
                        AnimatedContent(Ui.tab, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) }, label = "tab") { t ->
                            when (t) { Tab.PEOPLE -> HomeScreen(db); Tab.OCC -> OccScreen(db); Tab.IDEAS -> IdeasScreen(db); Tab.SETTINGS -> SettingsScreen(db) }
                        }
                    }
                    Nav()
                }
                is Scr.One -> db.person(s.id)?.let { PersonScreen(it) } ?: LaunchedEffect(Unit) { if (Ui.top == s) Ui.back() }
                is Scr.Suggest -> db.person(s.id)?.let { SuggestScreen(it) } ?: LaunchedEffect(Unit) { if (Ui.top == s) Ui.back() }
                Scr.Christmas -> XmasScreen(db)
            }
        }
        SheetHost()
        Confetti()
        SnackHost()
        if (Ui.photo.isNotEmpty()) PhotoViewer(Ui.photo) { Ui.photo = "" }
        Ui.crop?.let { c -> CropScreen(c.b, { Ui.crop = null }) { b -> Ui.crop = null; c.done(b) } }
        if (Store.notice.isNotEmpty()) Notice()
    }
    // Напомнянията се планират пак при всяка промяна (часът или включването).
    LaunchedEffect(db.prefs.hour, db.prefs.remind) { scope.launch { runCatching { Remind.schedule(ctx) } } }
}

@Composable
private fun Nav() {
    Column(Modifier.fillMaxWidth().background(C.surface)) {
        Line()
        Row(Modifier.navigationBarsPadding().padding(horizontal = 8.dp).padding(top = 8.dp).height(64.dp)) {
            Tab.entries.forEach { t ->
                val on = Ui.tab == t
                val w by androidx.compose.animation.core.animateDpAsState(if (on) 60.dp else 36.dp, spring(.65f, 500f), label = "pill")
                Column(Modifier.weight(1f).press(t.title, .94f) { Ui.tab = t }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(60.dp, 32.dp), contentAlignment = Alignment.Center) {
                        if (on) Box(Modifier.size(w, 32.dp).clip(CircleShape).background(C.primarySoft))
                        Ic(t.icon, if (on) C.primaryInk else C.ink2)
                    }
                    T(t.title, 12.5.sp, if (on) 600 else 500, if (on) C.ink else C.ink2, max = 1)
                }
            }
        }
    }
}

@Composable
private fun SheetHost() {
    val s = Ui.sheet
    // Съдържанието остава, докато листът се прибира.
    var last by remember { mutableStateOf<Sheet?>(null) }
    var n by remember { mutableIntStateOf(0) }
    LaunchedEffect(s) { if (s != null && s != last) { last = s; n++ } else if (s == null) { delay(260); if (Ui.sheet == null) last = null } }
    // Старото съобщение не бива да закрива новия лист.
    LaunchedEffect(s) { if (s != null) Ui.snack = null }
    val show = s ?: last
    AnimatedVisibility(s != null, enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
        Box(Modifier.fillMaxSize().background(C.scrim).press("Затвори", 1f) { Ui.sheet = null })
    }
    Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(s != null, enter = slideInVertically(spring(.82f, 380f)) { it }, exit = slideOutVertically(tween(220)) { it }) {
            val drag = remember { Animatable(0f) }; val sc = rememberCoroutineScope()
            Column(
                Modifier.statusBarsPadding().padding(top = 28.dp).offset { IntOffset(0, drag.value.roundToInt()) }.widthIn(max = 560.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(C.surface).pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
            ) {
                Box(Modifier.fillMaxWidth().height(28.dp).pointerInput(Unit) {
                    detectVerticalDragGestures(onDragEnd = { if (drag.value > 260f) Ui.sheet = null else sc.launch { drag.animateTo(0f) } }) { _, d -> sc.launch { drag.snapTo((drag.value + d).coerceAtLeast(0f)) } }
                }, contentAlignment = Alignment.Center) { Box(Modifier.size(36.dp, 4.dp).clip(CircleShape).background(C.ink3.copy(alpha = .5f))) }
                key(n) {
                    when (show) {
                        is Sheet.PersonEdit -> PersonSheet(show.p, show.focus, show.bind, show.give)
                        is Sheet.Bind -> BindSheet(show.idea, show.give)
                        is Sheet.IdeaEdit -> IdeaSheet(show.pid, show.idea, show.draft)
                        is Sheet.Menu -> MenuSheet(show.p)
                        Sheet.Restore -> RestoreSheet()
                        null -> {}
                    }
                }
            }
        }
    }
}

@Composable
fun SheetHead(t: String) = Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    T(t, 20.sp, 600, modifier = Modifier.weight(1f), max = 1); IconBtn("close", "Затвори") { Ui.sheet = null }
}

@Composable
private fun SnackHost() {
    val s = Ui.snack
    var last by remember { mutableStateOf(s) }
    LaunchedEffect(s) { if (s != null) { last = s; delay(if (s.undo != null) 6000 else 3000); if (Ui.snack === s) Ui.snack = null } }
    val low = Ui.sheet != null
    val bottom = when { low -> 96.dp; Ui.top != Scr.Tabs -> 88.dp; Ui.tab == Tab.IDEAS || Ui.tab == Tab.PEOPLE && Store.db.people.isNotEmpty() -> 156.dp; else -> 88.dp }
    Box(Modifier.fillMaxSize().navigationBarsPadding().imePadding().padding(start = 16.dp, end = 16.dp, bottom = bottom), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(s != null, enter = slideInVertically { it / 2 } + fadeIn(), exit = fadeOut() + slideOutVertically { it / 2 }) {
            val x = s ?: last ?: return@AnimatedVisibility
            val sh = RoundedCornerShape(14.dp)
            Row(Modifier.widthIn(max = 528.dp).fillMaxWidth().soft(sh, 12.dp).clip(sh).background(C.ink).heightIn(min = 52.dp).padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                T(x.text, 14.sp, 400, C.bg, Modifier.weight(1f).padding(vertical = 8.dp))
                if (x.undo != null) Box(Modifier.press { Store.set(x.undo.copy(prefs = Store.db.prefs)); Ui.snack = null }.height(44.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                    T("Отмени", 14.sp, 600, if (C.dark) Color(0xFFB3223A) else Color(0xFFFF8FA1))
                }
            }
        }
    }
}

/** Конфети, когато подаръкът е даден. */
@Composable
private fun Confetti() {
    if (Ui.confetti == 0) return
    val t = remember(Ui.confetti) { Animatable(0f) }
    LaunchedEffect(Ui.confetti) { t.animateTo(1f, tween(1700, easing = LinearEasing)) }
    if (t.value >= 1f) return
    val bits = remember(Ui.confetti) { val r = java.util.Random(); List(70) { FloatArray(6) { r.nextFloat() } } }
    val cols = listOf(C.primary, C.gold, C.teal, C.indigo)
    Canvas(Modifier.fillMaxSize()) {
        val s = t.value * 1.7f
        bits.forEachIndexed { i, b ->
            val x = size.width * (.5f + (b[0] - .5f) * .25f) + (b[1] - .5f) * size.width * 1.1f * s
            val y = size.height * .62f - (450f + b[2] * 650f) * density * .75f * s + 520f * density * s * s
            rotate(b[3] * 360 + s * 500 * (b[4] - .5f), Offset(x, y)) {
                drawRect(cols[i % 4].copy(alpha = (2.2f - t.value * 2.2f).coerceIn(0f, 1f)), Offset(x, y), Size((6 + b[5] * 5) * density, (4 + b[4] * 5) * density))
            }
        }
    }
}

@Composable
private fun Notice() = Box(Modifier.fillMaxSize().background(C.scrim).press(scale = 1f) {}, contentAlignment = Alignment.Center) {
    Column(Modifier.padding(24.dp).clip(RoundedCornerShape(24.dp)).background(C.surface).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        T("Проверих данните", 20.sp, 700)
        T(Store.notice, 15.sp, 400, C.ink2, line = 1.5f)
        Btn("Разбрах", "check", K.FILLED, Modifier.fillMaxWidth()) { Store.notice = "" }
    }
}

fun openUrl(ctx: Context, url: String) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { Ui.say("Не успях да отворя линка") }
}
fun shareText(ctx: Context, t: String) {
    runCatching { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), "Изпрати").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
