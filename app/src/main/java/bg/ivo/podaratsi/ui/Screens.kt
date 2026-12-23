package bg.ivo.podaratsi.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bg.ivo.podaratsi.BuildConfig
import bg.ivo.podaratsi.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun AppBar(title: String, back: Boolean = false, small: Boolean = false, actions: @Composable RowScope.() -> Unit = {}) =
    Row(Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 60.dp).padding(start = if (back) 6.dp else 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (back) IconBtn("back", "Назад") { Ui.back() }
        T(title, if (small) 18.sp else 22.sp, if (small) 500 else 600, modifier = Modifier.weight(1f), max = 1, spacing = Tight)
        actions()
    }

private fun sorted(db: Db) = db.people.map { it to Occs.next(it) }.sortedWith(compareBy({ it.second?.days ?: Int.MAX_VALUE }, { it.first.name }))

// ================= Хора =================
@Composable
fun HomeScreen(db: Db) {
    if (db.people.isEmpty()) { EmptyScreen(); return }
    val all = sorted(db); val q = Ui.query.trim().lowercase()
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            AppBar("Подаръци") {
                IconBtn(if (Ui.search) "close" else "search", if (Ui.search) "Затвори търсенето" else "Търсене") { Ui.search = !Ui.search; Ui.query = "" }
                IconBtn("bell", "Поводи", dot = all.any { (it.second?.days ?: 99) <= 14 }) { Ui.tab = Tab.OCC }
            }
            if (Ui.search) {
                val fr = remember { androidx.compose.ui.focus.FocusRequester() }
                LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
                Input(Ui.query, { Ui.query = it }, "Име, интерес или идея", Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp), icon = "search", focus = fr)
            } else Greeting()
            if (q.isEmpty()) {
                UpdateBanner(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
                all.firstOrNull { it.second != null }?.let { Hero(it.first, it.second!!) }
                XmasBanner(db)
            }
            ChipRow(Modifier.padding(top = 18.dp, bottom = 6.dp)) {
                (listOf("Всички") + Groups.filter { g -> g != "Друго" || db.people.any { it.group == g } }).forEach { g ->
                    Chip(g, Ui.filter == g, if (g == "Всички") db.people.size else db.people.count { it.group == g }, if (g == "Всички") null else groupDot(g)) { Ui.filter = g }
                }
            }
            val shown = all.filter { Ui.filter == "Всички" || it.first.group == Ui.filter }.filter { (p, _) ->
                q.isEmpty() || p.name.lowercase().contains(q) || p.likes.lowercase().contains(q) || p.ideas.any { it.text.lowercase().contains(q) || it.note.lowercase().contains(q) }
            }
            val hit = if (q.isEmpty()) emptyList() else db.free.filter { it.text.lowercase().contains(q) || it.note.lowercase().contains(q) }
            if (shown.isNotEmpty() || hit.isEmpty()) Sec(if (q.isEmpty()) "Наближават" else "Резултати", if (q.isEmpty()) "по дата" else plural(shown.size, "човек", "души"))
            if (shown.isEmpty()) {
                if (hit.isNotEmpty()) {} else if (q.isNotEmpty()) Blank("Нищо не намерих", "Няма човек или идея с „${Ui.query.trim()}“.") else Blank("Няма никого в „${Ui.filter}“", "Добави човек и избери тази група.")
            } else ListCard { shown.forEachIndexed { i, (p, o) -> if (i > 0) Line(); PersonRow(p, o, i) } }
            if (hit.isNotEmpty()) {
                Sec("Идеи без човек", plural(hit.size, "идея", "идеи")); hit.forEachIndexed { n, i -> key(i.id) { IdeaCard(null, i, true, n) } }
            }
            Spacer(Modifier.height(96.dp))
        }
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(C.bg.copy(alpha = 0f), C.bg.copy(alpha = .92f), C.bg))).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn("Бърза идея", "bolt", K.TONAL, Modifier.weight(1f)) { Ui.sheet = Sheet.IdeaEdit(null, null) }
            Btn("Човек", "plus", K.FILLED, Modifier.weight(1f)) { Ui.sheet = Sheet.PersonEdit(null) }
        }
    }
}

@Composable
private fun Greeting() {
    val h = LocalTime.now().hour; val g = if (h < 11) "Добро утро!" else if (h < 18) "Добър ден!" else "Добър вечер!"
    val today = LocalDate.now(); val x = java.time.temporal.ChronoUnit.DAYS.between(today, Dates.next("12-25", today)!!)
    T(when (x) { 0L -> "Весела Коледа!"; 1L -> "$g До Коледа остава 1 ден."; else -> "$g До Коледа остават $x дни." }, 14.5.sp, 400, C.ink2, Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp))
}

@Composable
private fun Hero(p: Person, n: Occ) {
    val sh = RoundedCornerShape(28.dp)
    Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().appear().soft(sh, 10.dp).clip(sh).background(Brush.linearGradient(listOf(C.hero1, C.hero2)))) {
        Canvas(Modifier.align(Alignment.TopEnd).offset(30.dp, (-30).dp).size(170.dp)) { icon("gift", Color.White.copy(alpha = .13f), 1.6f) }
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Ic("bell", Color.White.copy(alpha = .9f), 18.dp); T("НАЙ-БЛИЗЪК ПОВОД", 12.5.sp, 600, Color.White.copy(alpha = .9f), spacing = 1.sp)
            }
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    T(n.label + (if (n.kind == "bd" || n.kind == "nd") "\nна " else "\nза ") + p.name, 22.sp, 700, Color.White, line = 1.15f, spacing = Tight)
                    val feast = if (n.kind == "nd") NameDays.title(n.md).let { if (it.isEmpty()) "" else "$it · " } else ""
                    T(feast + n.date.dayOfWeek.short + ", " + n.date.long() + (n.age?.let { " · става на $it" } ?: ""), 14.sp, 400, Color.White.copy(alpha = .9f), Modifier.padding(top = 4.dp))
                }
                Spacer(Modifier.width(14.dp))
                val frac = if (n.days == 0) 1f else maxOf(.04f, 1f - n.days / 20f)
                val a = remember { Animatable(0f) }; LaunchedEffect(frac) { a.animateTo(frac, tween(900, easing = FastOutSlowInEasing)) }
                Box(Modifier.size(84.dp).clip(CircleShape).background(Color.White.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize().padding(3.dp)) {
                        drawArc(Color.White.copy(alpha = .25f), 0f, 360f, false, style = Stroke(4.dp.toPx()))
                        drawArc(Color.White, -90f, 360f * a.value, false, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        T(if (n.days == 0) "Днес" else "${n.days}", if (n.days == 0) 19.sp else 30.sp, 700, Color.White, line = 1f)
                        if (n.days > 0) T(if (n.days == 1) "ден" else "дни", 12.sp, 400, Color.White.copy(alpha = .9f))
                    }
                }
            }
            val op = p.open.size; val bought = p.open.count { it.status == St.BOUGHT }
            Row(Modifier.padding(top = 14.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HChip("bulb", if (op == 0) "Няма идеи" else plural(op, "идея", "идеи"))
                if (bought > 0) HChip("cart", plural(bought, "купена", "купени"))
                if (p.hasBudget) HChip("wallet", num(Occs.spent(p, n)) + " / " + eur(p.budget!!))
            }
            Row(Modifier.padding(top = 14.dp).fillMaxWidth().press(scale = .97f) { Ui.go(Scr.One(p.id)) }.clip(CircleShape).background(Color.White).heightIn(min = 48.dp).padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                T("Виж идеите за ${p.name}", 15.sp, 600, Color(0xFF8E1E40), Modifier.weight(1f, fill = false), max = 1); Spacer(Modifier.width(6.dp)); Ic("chev", Color(0xFF8E1E40), 20.dp)
            }
        }
    }
}
@Composable
private fun HChip(icon: String, t: String) = Row(Modifier.clip(CircleShape).background(Color.White.copy(alpha = .16f)).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    Ic(icon, Color.White, 18.dp); T(t, 13.sp, 500, Color.White, max = 1)
}

/** Коледният списък – на началния екран от средата на ноември, винаги в „Поводи“. */
@Composable
fun XmasBanner(db: Db, always: Boolean = false) {
    val rows = Xmas.rows(db); val o = rows.firstOrNull()?.occ ?: return
    if (!always && o.days > 45) return
    val done = rows.count { it.state == Xmas.State.DONE }; val sh = RoundedCornerShape(22.dp)
    Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).fillMaxWidth().appear(1).press(scale = .98f) { Ui.go(Scr.Christmas) }.soft(sh).clip(sh).background(C.tealSoft).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(C.teal), contentAlignment = Alignment.Center) { Ic("tree", if (C.dark) Color(0xFF0B2A26) else Color.White) }
        Column(Modifier.weight(1f)) {
            T("Коледен списък", 16.sp, 600)
            T(if (done == rows.size) "Всичко е купено" else "Купени $done от ${rows.size}", 13.5.sp, 400, C.ink2)
            Bar(done.toFloat() / rows.size, 0f, C.teal, Modifier.padding(top = 8.dp), 6)
        }
        Ic("chev", C.teal, 20.dp)
    }
}

@Composable
fun Bar(a: Float, b: Float, col: Color, modifier: Modifier = Modifier, h: Int = 12) {
    val x = remember { Animatable(0f) }; LaunchedEffect(a) { x.animateTo(a.coerceIn(0f, 1f), tween(700, easing = FastOutSlowInEasing)) }
    Canvas(modifier.fillMaxWidth().height(h.dp).clip(RoundedCornerShape(8.dp)).background(if (h < 10) col.copy(alpha = .2f) else C.surface2)) {
        drawRect(col.copy(alpha = .35f), size = size.copy(width = size.width * (x.value + b).coerceAtMost(1f)))
        drawRect(col, size = size.copy(width = size.width * x.value))
    }
}

@Composable
private fun PersonRow(p: Person, n: Occ?, i: Int) {
    Row(Modifier.fillMaxWidth().appear(i).press(scale = .985f) { Ui.go(Scr.One(p.id)) }.heightIn(min = 76.dp).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Avatar(p)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                T(p.name, 16.sp, 600, modifier = Modifier.weight(1f, fill = false), max = 1); Tag(p.group)
            }
            OccLine(n?.icon ?: "cal", if (n == null) "Няма зададен повод" else "${n.label} · ${n.date.brief()}" + (n.age?.let { " · на $it" } ?: ""))
            val op = p.open.size; val sp = Occs.spent(p, n)
            Row(Modifier.padding(top = 4.dp)) {
                if (op == 0) T("Още няма идеи", 12.5.sp, 600, C.gold) else T(plural(op, "идея", "идеи"), 12.5.sp, 400, C.ink3)
                if (p.hasBudget) T(" · " + (if (sp > 0) "${num(sp)} от ${eur(p.budget!!)}" else "бюджет ${eur(p.budget!!)}"), 12.5.sp, 400, C.ink3, max = 1)
            }
        }
        Days(n?.days)
    }
}
@Composable
private fun OccLine(icon: String, t: String) = Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Ic(icon, C.ink2, 18.dp); T(t, 13.5.sp, 400, C.ink2, max = 1)
}

@Composable
private fun EmptyScreen() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AppBar("Подаръци")
        Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp).padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val inf = rememberInfiniteTransition(label = "gift"); val r by inf.animateFloat(-3f, 3f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "r")
            Box(Modifier.size(190.dp).appear(), contentAlignment = Alignment.Center) {
                Box(Modifier.size(150.dp).clip(CircleShape).background(C.primarySoft))
                Ic("gift", C.primary, 104.dp, Modifier.graphicsLayerRotate(r), 1.5f)
            }
            T("Още няма никого тук", 24.sp, 700, modifier = Modifier.padding(top = 14.dp), spacing = Tight, align = TextAlign.Center)
            T("Добави близките си и записвай идеи, щом ти хрумнат. Ще ти напомня навреме за всеки повод.", 15.sp, 400, C.ink2, Modifier.padding(top = 8.dp), 1.5f, TextAlign.Center)
            Btn("Добави първия човек", "plus", K.FILLED, Modifier.fillMaxWidth().padding(top = 24.dp)) { Ui.sheet = Sheet.PersonEdit(null) }
            Btn("Възстанови от архив", "up", K.OUTLINE, Modifier.fillMaxWidth().padding(top = 10.dp)) { Ui.sheet = Sheet.Restore }
        }
        ListCard(Modifier.padding(top = 26.dp, bottom = 24.dp)) {
            listOf(Triple("cake", 'r', "Рождени дни" to "Отброявам дните до всеки рожден ден"), Triple("star", 'y', "Имени дни" to "Попълвам ги сам по името"),
                Triple("link", 'b', "Споделяне от магазин" to "„Сподели“ от Chrome прави готова идея със снимка"), Triple("tree", 'g', "Коледа и собствени поводи" to "Годишнини, сватби, размени в офиса")).forEachIndexed { i, (ic, tone, x) ->
                if (i > 0) Line()
                Row(Modifier.appear(i + 1).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Tile(ic, tone, 44.dp, 14.dp); Column { T(x.first, 14.5.sp, 600); T(x.second, 12.5.sp, 400, C.ink3) }
                }
            }
        }
    }
}

// ================= Поводи =================
@Composable
fun OccScreen(db: Db) {
    val rows = db.people.flatMap { p -> Occs.of(p).map { p to it } }.sortedWith(compareBy({ it.second.days }, { it.first.name }))
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AppBar("Поводи")
        if (rows.isEmpty()) Blank("Още няма поводи", "Добави хора с рожден ден, имен ден, Коледа или собствен повод.")
        XmasBanner(db, always = true)
        val (soon, later) = rows.partition { it.second.days <= 30 }
        listOf("Следващите 30 дни" to soon, "По-нататък" to later).forEach { (t, l) ->
            if (l.isNotEmpty()) {
                Sec(t, plural(l.size, "повод", "повода"))
                ListCard {
                    l.forEachIndexed { i, (p, o) ->
                        if (i > 0) Line()
                        Row(Modifier.fillMaxWidth().appear(i).press(scale = .985f) { Ui.go(Scr.One(p.id)) }.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Avatar(p)
                            Column(Modifier.weight(1f)) {
                                T(p.name, 16.sp, 600, max = 1)
                                OccLine(o.icon, o.label + (if (o.kind == "nd") NameDays.title(o.md).let { if (it.isEmpty()) "" else " · $it" } else "") + (o.age?.let { " · става на $it" } ?: ""))
                                T("${o.date.dayOfWeek.full}, ${o.date.long()} ${o.date.year}", 12.5.sp, 400, C.ink3, Modifier.padding(top = 4.dp))
                            }
                            Days(o.days)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ================= Коледен списък =================
@Composable
fun XmasScreen(db: Db) {
    val ctx = LocalContext.current; val rows = Xmas.rows(db)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        AppBar("Коледен списък", back = true, small = true) { if (rows.isNotEmpty()) IconBtn("share", "Изпрати списъка") { shareText(ctx, Xmas.text(rows)) } }
        val o = rows.firstOrNull()?.occ
        if (o == null) Blank("Никой не е в списъка", "Включи „Подарък и за Коледа“ при хората, на които подаряваш.")
        else {
            val done = rows.count { it.state == Xmas.State.DONE }; val sh = RoundedCornerShape(28.dp)
            Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().appear().soft(sh, 10.dp).clip(sh).background(Brush.linearGradient(if (C.dark) listOf(Color(0xFF14514A), Color(0xFF0B2A33)) else listOf(Color(0xFF0B7F73), Color(0xFF0A4F5C))))) {
                Canvas(Modifier.align(Alignment.TopEnd).offset(24.dp, (-14).dp).size(170.dp)) { icon("tree", Color.White.copy(alpha = .13f), 1.4f) }
                Column(Modifier.padding(18.dp)) {
                    T(if (o.days == 0) "ВЕСЕЛА КОЛЕДА!" else "КОЛЕДА · " + Occs.after(o.days).uppercase(), 12.5.sp, 600, Color.White.copy(alpha = .9f), spacing = 1.sp)
                    T(if (done == rows.size) "Всичко е купено" else "$done от ${rows.size} купени", 28.sp, 700, Color.White, Modifier.padding(top = 6.dp), spacing = Tight)
                    Row(Modifier.padding(top = 14.dp).fillMaxWidth().height(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        rows.sortedByDescending { it.state == Xmas.State.DONE }.forEach { Box(Modifier.weight(1f).fillMaxHeight().clip(CircleShape).background(Color.White.copy(alpha = when (it.state) { Xmas.State.DONE -> 1f; Xmas.State.IDEA -> .45f; else -> .2f }))) }
                    }
                    Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        listOf("Похарчено" to Xmas.spent(rows), "Планирано" to Xmas.planned(rows)).forEach { (l, v) -> Column { T(l, 13.sp, 400, Color.White.copy(alpha = .85f)); T(eur(v), 19.sp, 700, Color.White) } }
                    }
                }
            }
            listOf(Xmas.State.NONE to "Още няма идея", Xmas.State.IDEA to "За купуване", Xmas.State.DONE to "Готови").forEach { (st, title) ->
                val l = rows.filter { it.state == st }
                if (l.isNotEmpty()) {
                    Sec(title, plural(l.size, "човек", "души"))
                    ListCard {
                        l.forEachIndexed { i, r ->
                            if (i > 0) Line()
                            Column(Modifier.appear(i).animateContentSize()) {
                                Row(Modifier.fillMaxWidth().press(scale = .985f) { Ui.go(Scr.One(r.p.id)) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Avatar(r.p, 42.dp, 16.sp)
                                    T(r.p.name, 16.sp, 600, modifier = Modifier.weight(1f), max = 1)
                                    if (r.ideas.isEmpty()) Row(Modifier.press { Ui.sheet = Sheet.IdeaEdit(r.p.id, null) }.clip(CircleShape).background(C.primarySoft).padding(horizontal = 14.dp, vertical = 9.dp)) { T("Добави идея", 13.5.sp, 600, C.primaryInk) }
                                }
                                r.ideas.forEach { x ->
                                    Row(Modifier.fillMaxWidth().press(scale = .985f) { Ui.sheet = Sheet.IdeaEdit(r.p.id, x) }.padding(start = 72.dp, end = 16.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        if (x.photo.isNotEmpty()) Photo(x.photo, Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)), 160)
                                        Column(Modifier.weight(1f)) { T(x.text, 14.5.sp, 400, max = 2); x.price?.let { T(eur(it), 13.sp, 600, C.ink2) } }
                                        StatusPill(r.p, x)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ================= Идеи =================
@Composable
fun StatusPill(p: Person?, i: Idea) {
    val (fg, bg) = when (i.status) { St.IDEA -> C.ink2 to C.surface2; St.BOUGHT -> C.gold to C.goldSoft; St.GIVEN -> C.teal to C.tealSoft }
    val hap = androidx.compose.ui.platform.LocalHapticFeedback.current
    val pop = remember { Animatable(1f) }; var seen by remember { mutableStateOf(i.status) }
    LaunchedEffect(i.status) { if (seen != i.status) { seen = i.status; pop.snapTo(.8f); pop.animateTo(1f, spring(.35f, 500f)) } }
    Box(Modifier.press(i.status.title + (if (i.status == St.IDEA) ", маркирай като „Купен“" else if (i.status == St.BOUGHT) (if (p == null) ", избери на кого го подари" else ", маркирай като „Подарен“") else ""), .9f, enabled = i.status != St.GIVEN) {
        hap.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); Ui.cycle(p, i)
    }.padding(top = 6.dp, bottom = 4.dp)) {
        Row(Modifier.graphicsLayerScale(pop.value).clip(CircleShape).background(bg).padding(start = 8.dp, end = 10.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Ic(when (i.status) { St.IDEA -> "bulb"; St.BOUGHT -> "cart"; St.GIVEN -> "check" }, fg, 14.dp, stroke = 2.2f); T(i.status.title, 12.sp, 600, fg, max = 1)
        }
    }
}

@Composable
fun IdeaCard(p: Person?, i: Idea, withName: Boolean = false, n: Int = 0) {
    val sh = RoundedCornerShape(20.dp)
    val store = if (i.url.isNotEmpty()) PageReader.storeOf(i.url) else ""
    val note = listOf(i.note.lines().first().ifEmpty { if (i.occ.isNotEmpty()) "за " + Occs.forText(i.occ) else "" }).filter { it.isNotBlank() }.joinToString(" · ")
    Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().appear(n).press(scale = .98f) { Ui.sheet = Sheet.IdeaEdit(p?.id, i) }.soft(sh).clip(sh).background(C.surface).heightIn(min = 72.dp)
        .padding(start = if (i.photo.isEmpty()) 16.dp else 10.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (i.photo.isNotEmpty()) Photo(i.photo, Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)), 200)
        Column(Modifier.weight(1f)) {
            T(i.text, 15.sp, 600, max = 3)
            if (withName && p != null) Row(Modifier.padding(top = 5.dp, bottom = 1.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Avatar(p, 20.dp, 10.5.sp); T(p.name, 13.sp, 500, C.ink2, max = 1) }
            if (note.isNotEmpty()) T(note, 13.sp, 400, C.ink3, Modifier.padding(top = 3.dp), max = 1)
            if (store.isNotEmpty()) Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) { Ic("link", C.primary, 14.dp); T(store, 12.5.sp, 500, C.primary, max = 1) }
            if (p == null) Row(Modifier.press("Свържи с човек", .94f) { Ui.sheet = Sheet.Bind(i) }.padding(top = 6.dp, bottom = 4.dp).clip(CircleShape).background(C.primarySoft).heightIn(min = 34.dp).padding(start = 10.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Ic("users", C.primaryInk, 16.dp, stroke = 2f); T("Свържи", 13.sp, 600, C.primaryInk, max = 1) }
        }
        Column(horizontalAlignment = Alignment.End) { i.price?.let { T(eur(it), 16.sp, 700, max = 1) }; StatusPill(p, i) }
    }
}

/** Всички идеи на едно място: първо тези без човек, после за близките по ред на поводите. */
@Composable
fun IdeasScreen(db: Db) {
    val mine = sorted(db).flatMap { (p, _) -> p.open.sortedBy { if (it.status == St.BOUGHT) 0 else 1 }.map { p to it } }
    val free = db.free.sortedByDescending { it.created }
    val all = free + mine.map { it.second }
    val f = Ui.ideaFilter
    fun ok(i: Idea) = when (f) { IF.IDEA -> i.status == St.IDEA; IF.BOUGHT -> i.status == St.BOUGHT; else -> true }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            AppBar("Идеи")
            ChipRow(Modifier.padding(top = 4.dp, bottom = 4.dp)) {
                Chip("Всички", f == IF.ALL, all.size) { Ui.ideaFilter = IF.ALL }
                Chip("Без човек", f == IF.FREE, free.size) { Ui.ideaFilter = IF.FREE }
                Chip("За купуване", f == IF.IDEA, all.count { it.status == St.IDEA }) { Ui.ideaFilter = IF.IDEA }
                Chip("Купени", f == IF.BOUGHT, all.count { it.status == St.BOUGHT }) { Ui.ideaFilter = IF.BOUGHT }
            }
            val a = free.filter { ok(it) }; val b = if (f == IF.FREE) emptyList() else mine.filter { ok(it.second) }
            if (a.isNotEmpty()) { Sec("Без човек", plural(a.size, "идея", "идеи")); a.forEachIndexed { n, i -> key(i.id) { IdeaCard(null, i, true, n) } } }
            if (b.isNotEmpty()) { Sec("За близките", plural(b.size, "идея", "идеи")); b.forEachIndexed { n, (p, i) -> key(i.id) { IdeaCard(p, i, true, a.size + n) } } }
            if (a.isEmpty() && b.isEmpty()) Box(Modifier.padding(top = 10.dp)) {
                when {
                    all.isEmpty() -> Blank("Още няма идеи", "Запиши всичко, което ти хареса, дори да не знаеш за кого е. После го свържи с човек.")
                    f == IF.FREE -> Blank("Всяка идея си има човек", "Тук стоят идеите, които още не си решил за кого са.")
                    f == IF.BOUGHT -> Blank("Още нищо не е купено", "Докосни „Идея“ вдясно на картата, когато купиш подаръка.")
                    else -> Blank("Всичко е купено", "Няма идеи, които чакат.")
                }
            }
            Spacer(Modifier.height(96.dp))
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(C.bg.copy(alpha = 0f), C.bg.copy(alpha = .92f), C.bg))).padding(horizontal = 16.dp, vertical = 12.dp)) {
            Btn("Нова идея", "plus", K.FILLED, Modifier.fillMaxWidth()) { Ui.sheet = Sheet.IdeaEdit(null, null) }
        }
    }
}
