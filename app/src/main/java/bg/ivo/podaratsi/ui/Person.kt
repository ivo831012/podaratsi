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

// ================= Човек =================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonScreen(p: Person) {
    val os = Occs.of(p)
    // Бюджетът е за всеки повод поотделно; докосни друг повод, за да видиш неговия.
    var picked by remember(p.id) { mutableStateOf("") }
    val cur = os.firstOrNull { it.label == picked } ?: os.firstOrNull()
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            AppBar("", back = true) {
                IconBtn("edit", "Редактирай") { Ui.sheet = Sheet.PersonEdit(p) }
                IconBtn("more", "Още") { Ui.sheet = Sheet.Menu(p) }
            }
            Row(Modifier.fillMaxWidth().appear().padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.press(if (p.photo.isEmpty()) "Добави снимка" else "Виж снимката", .94f) { if (p.photo.isEmpty()) Ui.sheet = Sheet.PersonEdit(p, "photo") else Ui.photo = p.photo }) {
                    Avatar(p, 72.dp, 28.sp)
                    if (p.photo.isEmpty()) Box(Modifier.align(Alignment.BottomEnd).size(26.dp).clip(CircleShape).background(C.bg).padding(2.dp).clip(CircleShape).background(C.primary), contentAlignment = Alignment.Center) { Ic("camera", C.onPrimary, 14.dp, stroke = 2f) }
                }
                Column(Modifier.weight(1f)) {
                    T(p.name, 26.sp, 700, line = 1.1f, spacing = Tight)
                    Row(Modifier.padding(top = 6.dp)) { Tag(p.group) }
                }
            }
            if (os.isEmpty()) Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth().press { Ui.sheet = Sheet.PersonEdit(p) }.dashed(20.dp).heightIn(min = 96.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Ic("plus", C.ink2, 20.dp); T("  Добави рожден или имен ден", 15.sp, 500, C.ink2)
            } else {
                Row(Modifier.padding(horizontal = 16.dp).height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) { os.take(2).forEach { o -> OccCard(o, o === cur, Modifier.weight(1f).fillMaxHeight()) { picked = o.label } } }
                os.drop(2).forEach { o ->
                    val on = o === cur; val sh = RoundedCornerShape(14.dp)
                    Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp).fillMaxWidth().press(scale = .985f) { picked = o.label }.clip(sh).background(if (on) C.primarySoft else C.surface2).border(1.5.dp, if (on) C.primary else Color.Transparent, sh).padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Ic(o.icon, if (on) C.primaryInk else C.ink2, 18.dp); T("${o.label} · ${o.date.brief()} · ${Occs.after(o.days)}" + (o.age?.let { " · на $it" } ?: ""), 13.5.sp, 400, if (on) C.primaryInk else C.ink2, max = 1)
                    }
                }
            }
            NameDayHint(p)
            Budget(p, cur)
            Sec("Харесва")
            FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                p.likesList.forEach { l -> Like(Catalog.of(l).firstOrNull()?.icon ?: "heart", l) }
                Like("plus", "Добави", dashed = true) { Ui.sheet = Sheet.PersonEdit(p, "likes") }
            }
            Sec("Размери")
            FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val z = p.sizes
                listOf(Triple("shirt", "Дрехи", z.clothes), Triple("shoe", "Обувки", z.shoes), Triple("ring", "Пръстен", z.ring), Triple("ruler", "", z.other)).filter { it.third.isNotBlank() }.forEach { (ic, l, v) -> Like(ic, (if (l.isEmpty()) "" else "$l ") + v) }
                Like(if (z.any) "edit" else "plus", if (z.any) "Промени" else "Добави", dashed = true) { Ui.sheet = Sheet.PersonEdit(p, "sizes") }
            }
            val op = p.open.sortedWith(compareBy({ if (it.status == St.BOUGHT) 0 else 1 }, { it.created }))
            Sec("Идеи", count = op.size) {
                Row(Modifier.press { Ui.sheet = Sheet.IdeaEdit(p.id, null) }.height(44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) { Ic("plus", C.primary, 18.dp); T("Добави", 14.sp, 500, C.primary) }
            }
            if (op.isEmpty()) Blank(null, "Още няма идеи. Добави своя, сподели линк от Chrome или натисни „Предложи идеи“.")
            op.forEachIndexed { n, i -> key(i.id) { IdeaCard(p, i, n = n) } }
            val g = p.givenList
            Sec("Подарено досега", plural(g.size, "подарък", "подаръка"))
            ListCard {
                if (g.isEmpty()) T("Тук ще се появят идеите, които маркираш като „Подарен“.", 14.sp, 400, C.ink3, Modifier.padding(horizontal = 16.dp, vertical = 14.dp))
                g.forEachIndexed { n, i ->
                    if (n > 0) Line()
                    Row(Modifier.fillMaxWidth().press(scale = .985f) { Ui.sheet = Sheet.IdeaEdit(p.id, i) }.heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column(Modifier.width(52.dp).clip(RoundedCornerShape(12.dp)).background(C.surface2).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            T(i.givenDate?.year?.toString() ?: "—", 15.sp, 700); T(i.givenDate?.let { Mon3[it.monthValue - 1] } ?: " ", 11.sp, 400, C.ink3)
                        }
                        if (i.photo.isNotEmpty()) Photo(i.photo, Modifier.size(44.dp).clip(RoundedCornerShape(11.dp)), 160)
                        Column(Modifier.weight(1f)) {
                            T(i.text, 15.sp, 500, max = 2)
                            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) { Ic(Occs.icon(i.occ), C.ink3, 16.dp); T(i.occ.ifEmpty { "Подарък" }, 12.5.sp, 400, C.ink3, max = 1) }
                        }
                        i.price?.let { T(eur(it), 14.sp, 400, C.ink2) }
                    }
                }
            }
            Help("Ще те предупредя, ако нова идея прилича на нещо, което вече си подарил.", icon = "history", modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp))
            Spacer(Modifier.height(110.dp))
        }
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(C.bg.copy(alpha = 0f), C.bg.copy(alpha = .94f), C.bg))).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn("Предложи идеи", "spark", K.TONAL, Modifier.weight(1.1f)) { Ui.go(Scr.Suggest(p.id)) }
            Btn("Идея", "plus", K.FILLED, Modifier.weight(1f)) { Ui.sheet = Sheet.IdeaEdit(p.id, null) }
        }
    }
}

@Composable
private fun OccCard(o: Occ, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val sh = RoundedCornerShape(20.dp); val fg = if (on) C.primaryInk else C.ink2
    Column(modifier.press(onClick = onClick).then(if (on) Modifier else Modifier.soft(sh)).clip(sh).background(if (on) C.primarySoft else C.surface).border(1.5.dp, if (on) C.primary else Color.Transparent, sh).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Ic(o.icon, fg, 18.dp); T(o.label, 13.sp, 500, fg, max = 1) }
        T(o.date.long(), 19.sp, 700, modifier = Modifier.padding(top = 8.dp), max = 1)
        T(Occs.after(o.days) + (o.age?.let { " · става на $it" } ?: ""), 13.sp, if (on) 600 else 400, if (on) C.primaryInk else C.ink3)
    }
}

/** Имен ден по името, ако още не е сложен (например Тодоровден – подвижен). */
@Composable
private fun NameDayHint(p: Person) {
    if (p.nd.isNotEmpty() || p.id in Store.db.prefs.noNameDay) return
    val f = NameDays.of(p.name) ?: return
    val d = Dates.next(f.md, LocalDate.now()) ?: return
    Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.goldSoft).padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Ic("star", C.gold, 18.dp); T("Имен ден: ${f.title}, ${d.long()}", 13.5.sp, 500, C.ink, Modifier.weight(1f))
        Box(Modifier.press { val b = Store.db; Store.set(b.with(p.copy(nd = f.md))); Ui.say("Имен ден е добавен", b) }.padding(horizontal = 8.dp, vertical = 12.dp)) { T("Добави", 13.5.sp, 700, C.gold) }
        Box(Modifier.press("Не предлагай") { Store.prefs { it.copy(noNameDay = it.noNameDay + p.id) } }.padding(10.dp)) { Ic("close", C.ink3, 16.dp) }
    }
}

@Composable
private fun Budget(p: Person, o: Occ?) = Card {
    val sp = Occs.spent(p, o); val pl = Occs.planned(p, o)
    Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Ic("wallet", C.ink2, 18.dp); T("Бюджет" + (o?.let { " за " + Occs.forText(it.label) } ?: " за подарък"), 13.sp, 400, C.ink2, max = 1) }
            T(if (p.hasBudget) eur(p.budget!!) else "—", 28.sp, 700, modifier = Modifier.padding(top = 2.dp), spacing = Tight)
        }
        if (p.hasBudget) Column(horizontalAlignment = Alignment.End) {
            val left = p.budget!! - sp
            T(if (left < 0) "Надхвърлен с" else "Остават", 13.sp, 400, C.ink2); T(eur(kotlin.math.abs(left)), 20.sp, 700, if (left < 0) C.primary else C.teal, Modifier.padding(top = 2.dp))
        } else Box(Modifier.press { Ui.sheet = Sheet.PersonEdit(p, "budget") }.clip(CircleShape).background(C.primarySoft).padding(horizontal = 14.dp, vertical = 12.dp)) { T("Задай бюджет", 14.sp, 600, C.primaryInk) }
    }
    if (p.hasBudget) { val tot = maxOf(p.budget!!, sp + pl); Bar((sp / tot).toFloat(), (pl / tot).toFloat(), C.primary, Modifier.padding(top = 14.dp)) }
    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        listOf(Triple("Похарчено", sp, 1f), Triple("Планирано", pl, .35f)).forEach { (l, v, a) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(C.primary.copy(alpha = a))); T(l, 12.5.sp, 400, C.ink2); T(eur(v), 12.5.sp, 600, C.ink2) }
        }
    }
}

// ================= Предложения =================
@Composable
fun SuggestScreen(p: Person) {
    var f by remember { mutableStateOf("all") }; var n by remember { mutableIntStateOf(5) }; var seed by remember { mutableIntStateOf((System.currentTimeMillis() % 100000).toInt()) }
    val sc = rememberScrollState(); val scope = rememberCoroutineScope()
    val s = remember(p, seed) { Catalog.suggest(p, seed) }; val o = Occs.next(p)
    val list = s.items.filter { f == "all" || (f == "u20" && it.s.price <= 20) || (f == "e" && 'e' in it.s.tags) || (f == "h" && 'h' in it.s.tags) }
    Column(Modifier.fillMaxSize().verticalScroll(sc).navigationBarsPadding()) {
        AppBar("Предложения за ${p.name}", back = true, small = true) { IconBtn("sliders", "Интереси и бюджет") { Ui.sheet = Sheet.PersonEdit(p, "likes") } }
        Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.primarySoft).padding(horizontal = 16.dp, vertical = 14.dp)) {
            val left = p.budget?.let { it - Occs.spent(p, o) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Ic("spark", C.primaryInk, 20.dp)
                T((o?.let { "За " + Occs.forText(it.label) } ?: "За следващия повод") + " · " + (if (left == null) "без бюджет" else if (left > 0) "остават ${eur(left)}" else "бюджетът е изхарчен"), 15.sp, 700, C.primaryInk)
            }
            T(if (s.matched) "Според: " + p.likesList.joinToString(", ") else if (p.likesList.isNotEmpty()) "Не разпознах интересите – ето общи идеи. Опитай „градинарство“, „книги“, „риболов“…" else "Добави какво харесва, за да са предложенията по-точни.", 13.sp, 400, C.primaryInk, Modifier.padding(top = 6.dp), 1.5f)
        }
        ChipRow(Modifier.padding(top = 18.dp, bottom = 14.dp)) { listOf("all" to "Всички", "u20" to "До 20 €", "e" to "Преживявания", "h" to "Ръчна изработка").forEach { (k, l) -> Chip(l, f == k) { f = k; n = 5 } } }
        Column(Modifier.padding(horizontal = 16.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            list.take(n).forEachIndexed { k, x ->
                val mine = p.open.firstOrNull { it.text.equals(x.s.text, true) }; val sh = RoundedCornerShape(22.dp)
                key(x.s.text) {
                    Row(Modifier.fillMaxWidth().appear(k % 5).soft(sh).clip(sh).background(C.surface).padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Tile(x.cat.icon, x.cat.tone)
                        Column(Modifier.weight(1f)) {
                            T(x.s.text, 15.sp, 600, line = 1.3f)
                            T(x.cat.name + (if ('e' in x.s.tags) " · преживяване" else "") + (if ('h' in x.s.tags) " · ръчна изработка" else ""), 12.5.sp, 400, C.ink3, Modifier.padding(top = 4.dp))
                            T("~ " + eur(x.s.price), 14.sp, 600, C.ink2, Modifier.padding(top = 4.dp))
                        }
                        Box(Modifier.press(if (mine == null) "Добави в идеите" else "Махни от идеите", .85f) {
                            val b = Store.db
                            if (mine != null) { Store.set(b.with(p.copy(ideas = p.ideas - mine))); Ui.say("Премахнато от идеите", b) }
                            else { Store.set(b.with(p.copy(ideas = p.ideas + Idea(uid(), x.s.text, x.s.price, created = System.currentTimeMillis(), occ = o?.label ?: "")))); Ui.say("Добавено в идеите за ${p.name}", b) }
                        }.size(48.dp).clip(CircleShape).background(if (mine == null) C.primary else C.tealSoft), contentAlignment = Alignment.Center) { Ic(if (mine == null) "plus" else "check", if (mine == null) C.onPrimary else C.teal) }
                    }
                }
            }
        }
        if (list.isEmpty()) Blank(null, s.limit?.let { "Няма предложения до ${eur(it)} в тази категория." } ?: "Няма предложения в тази категория.")
        if (s.hidden > 0) Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).fillMaxWidth().dashed(16.dp, 1.dp).padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Ic("eyeoff", C.ink2, 20.dp); T("Скрих ${plural(s.hidden, "предложение", "предложения")}, " + (if (s.hidden == 1) "което прилича" else "които приличат") + " на вече подарени – " + s.hiddenOf.joinToString(", ") { "„$it“" } + ".", 13.sp, 400, C.ink2, line = 1.45f)
        }
        if (list.size > 5) Btn(if (n < list.size) "Още предложения" else "Разбъркай отново", "spark", K.OUTLINE, Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp).fillMaxWidth()) {
            if (n < list.size) n += 5 else { n = 5; seed = seed * 7 + 13; scope.launch { sc.animateScrollTo(0) } }
        }
        Spacer(Modifier.height(40.dp))
    }
}

// ================= Настройки =================
@Composable
fun UpdateBanner(modifier: Modifier = Modifier) {
    val u = Ui.update ?: return
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val sh = RoundedCornerShape(20.dp)
    Column(modifier.fillMaxWidth().press(scale = .98f) {
        if (Ui.updProgress != null) return@press
        if (!Updater.canInstall(ctx)) { Ui.say("Разреши на Подаръци да инсталира обновления и натисни пак"); Updater.openInstallPermission(ctx); return@press }
        scope.launch { Ui.updProgress = 0f; val f = Updater.download(ctx, u) { Ui.updProgress = it }; Ui.updProgress = null; if (f != null) Updater.install(ctx, f) else Ui.say("Свалянето не успя – провери интернета") }
    }.clip(sh).background(C.ink).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(C.primary), contentAlignment = Alignment.Center) { Ic("down", C.onPrimary, 18.dp, stroke = 2.2f) }
            Column(Modifier.weight(1f)) { T("Нова версия ${u.version}", 15.sp, 600, C.bg); T(Ui.updProgress?.let { "Свалям… ${(it * 100).toInt()}%" } ?: "Докосни, за да обновиш · данните остават", 12.5.sp, 400, C.bg.copy(alpha = .8f)) }
        }
        val notes = Updater.notes(u.notes); if (notes.isNotEmpty() && Ui.tab == Tab.SETTINGS) T(notes, 13.sp, 400, C.bg.copy(alpha = .8f), Modifier.padding(top = 10.dp), 1.45f)
        Ui.updProgress?.let { x -> Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(6.dp).clip(CircleShape).background(C.bg.copy(alpha = .2f))) { Box(Modifier.fillMaxWidth(x).fillMaxHeight().clip(CircleShape).background(C.primary)) } }
    }
}

@Composable
private fun Head(icon: String, t: String) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Ic(icon, C.ink, 20.dp); T(t, 16.sp, 600) }
@Composable
private fun Para(t: String) = T(t, 14.sp, 400, C.ink2, Modifier.padding(top = 6.dp), 1.5f)

@Composable
fun SettingsScreen(db: Db) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val s = db.prefs
    val save = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip")) { u ->
        if (u != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openOutputStream(u, "wt")!!.use { Store.backup(it) } }.isSuccess }
            Ui.say(if (ok) "Архивът е запазен" else "Архивът не беше запазен")
        }
    }
    val folder = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()) { u ->
        if (u != null) scope.launch {
            runCatching { ctx.contentResolver.takePersistableUriPermission(u, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            Store.prefs { it.copy(backupDir = u.toString(), backupLast = "") }
            val ok = withContext(Dispatchers.IO) { Store.autoBackup(ctx, true) }
            if (!ok && db.people.isNotEmpty()) Store.prefs { it.copy(backupDir = "") }
            Ui.say(if (ok) "Готово – архивът се прави сам всяка седмица" else if (db.people.isEmpty()) "Ще започна, щом добавиш хора" else "Не мога да пиша в тази папка – избери друга")
        }
    }
    val ask = rememberNotifAsk()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AppBar("Настройки")
        UpdateBanner(Modifier.padding(horizontal = 16.dp))
        Card {
            Row(Modifier.fillMaxWidth().press(scale = .99f) { if (!s.remind) ask {}; Store.prefs { it.copy(remind = !it.remind) } }, verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { Head("bell", "Напомняния") }; Switch(s.remind) }
            Para("2 седмици, 3 дни преди повода и в самия ден. Докато няма купен подарък – и 7, 2 и 1 ден преди.")
            if (s.remind) {
                Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    T("В колко часа", 15.sp, 500, modifier = Modifier.weight(1f)); Select((7..22).map { "$it:00" }, s.hour - 7, "Час", Modifier.width(130.dp)) { h -> Store.prefs { it.copy(hour = h + 7) } }
                }
                if (!Remind.allowed(ctx)) Help("Известията са спрени за това приложение. Натисни „Пробно известие“, за да ги разрешиш.", warn = true, icon = "bell")
                Btn("Пробно известие", "bell", K.OUTLINE, Modifier.padding(top = 12.dp).fillMaxWidth()) { ask {
                    if (Remind.allowed(ctx)) Remind.show(ctx, 1, "Рожден ден на Мама – след 14 дни", "Така ще изглеждат напомнянията за поводите.", "") else Ui.say("Разреши известията от настройките на телефона")
                } }
            }
        }
        Card {
            Head("lock", "Архив и възстановяване")
            Para("Данните и снимките са само на този телефон. Избери папка и ще правя архив сам всяка седмица, или го запази сега.")
            Row(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.surface2).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Ic("folder", if (s.backupDir.isEmpty()) C.ink2 else C.teal, 20.dp)
                Column(Modifier.weight(1f)) {
                    T("Всяка седмица", 14.sp, 600)
                    T(if (s.backupDir.isEmpty()) "Изключено" else runCatching { "Последно " + LocalDate.parse(s.backupLast).brief() }.getOrDefault("Включено") + " · пазя 4", 12.5.sp, 400, C.ink2)
                }
                if (s.backupDir.isNotEmpty()) Box(Modifier.press("Изключи седмичния архив") { Store.prefs { it.copy(backupDir = "", backupLast = "") } }.padding(10.dp)) { Ic("close", C.ink3, 18.dp) }
                Box(Modifier.press { folder.launch(null) }.clip(CircleShape).background(C.primarySoft).padding(horizontal = 14.dp, vertical = 10.dp)) { T(if (s.backupDir.isEmpty()) "Избери папка" else "Смени", 13.5.sp, 600, C.primaryInk) }
            }
            Btn("Запази архив сега", "down", K.FILLED, Modifier.padding(top = 14.dp).fillMaxWidth()) { save.launch(Store.backupName()) }
            Btn("Възстанови от архив", "up", K.OUTLINE, Modifier.padding(top = 10.dp).fillMaxWidth()) { Ui.sheet = Sheet.Restore }
        }
        Card {
            Head(if (C.dark) "moon" else "sun", "Тема")
            Seg(listOf(null to "Като телефона", null to "Светла", null to "Тъмна"), listOf("", "light", "dark").indexOf(s.theme).coerceAtLeast(0), Modifier.padding(top = 12.dp)) { i -> Store.prefs { it.copy(theme = listOf("", "light", "dark")[i]) } }
        }
        Card {
            Head("gift", "Подаръци")
            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val op = db.people.sumOf { it.open.size }; val g = db.people.sumOf { it.givenList.size }
                listOf(db.people.size to (if (db.people.size == 1) "човек" else "души"), op to (if (op == 1) "идея" else "идеи"), g to "подарени").forEach { (n, l) ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(C.surface2).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) { T("$n", 20.sp, 700); T(l, 12.sp, 400, C.ink3) }
                }
            }
        }
        Card {
            Head("refresh", "Обновяване")
            Para("Версия ${BuildConfig.VERSION_NAME}")
            if (Ui.update == null) Btn(if (Ui.updBusy) "Проверявам…" else "Провери за нова версия", "refresh", K.OUTLINE, Modifier.padding(top = 12.dp).fillMaxWidth(), enabled = !Ui.updBusy) {
                scope.launch { Ui.updBusy = true; Ui.update = Updater.check(ctx); Ui.updBusy = false; if (Ui.update == null) Ui.say("Имаш последната версия") }
            } else T("Има нова версия – виж най-горе.", 14.sp, 600, C.primary, Modifier.padding(top = 8.dp))
        }
        T("Разработено от Ивайло Анастасов", 13.sp, 500, C.ink3, Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 24.dp), align = TextAlign.Center)
    }
}

/** Иска разрешение за известия (Android 13+), после продължава. */
@Composable
fun rememberNotifAsk(): (() -> Unit) -> Unit {
    val ctx = LocalContext.current; var next by remember { mutableStateOf<(() -> Unit)?>(null) }
    val l = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { next?.invoke(); next = null }
    return { f -> if (android.os.Build.VERSION.SDK_INT >= 33 && !Remind.allowed(ctx)) { next = f; runCatching { l.launch("android.permission.POST_NOTIFICATIONS") }.onFailure { f() } } else f() }
}
