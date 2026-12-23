package bg.ivo.podaratsi.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

val MonF = listOf("януари", "февруари", "март", "април", "май", "юни", "юли", "август", "септември", "октомври", "ноември", "декември")
val Mon3 = listOf("яну", "фев", "мар", "апр", "май", "юни", "юли", "авг", "сеп", "окт", "ное", "дек")
private val Wd = listOf("пн", "вт", "ср", "чт", "пт", "сб", "нд")
private val WdF = listOf("понеделник", "вторник", "сряда", "четвъртък", "петък", "събота", "неделя")
val DayOfWeek.short get() = Wd[value - 1]
val DayOfWeek.full get() = WdF[value - 1]
fun LocalDate.long() = "$dayOfMonth ${MonF[monthValue - 1]}"
fun LocalDate.brief() = "$dayOfMonth ${Mon3[monthValue - 1]}"

/** Дните в годината: „ММ-ДД“ или подвижни спрямо православния Великден („E-7“). */
object Dates {
    /** Православният Великден по новия календар (за 1900–2099 разликата е 13 дни). */
    fun easter(year: Int): LocalDate {
        val a = year % 4; val b = year % 7; val c = year % 19
        val d = (19 * c + 15) % 30; val e = (2 * a + 4 * b - d + 34) % 7
        val m = (d + e + 114) / 31; val day = (d + e + 114) % 31 + 1
        return LocalDate.of(year, m, day).plusDays(13)
    }

    private val fixed = Regex("^(\\d{2})-(\\d{2})$")
    private val moving = Regex("^E([+-]\\d{1,2})$")
    fun isMoving(md: String) = moving.matches(md)

    fun valid(md: String): Boolean {
        if (isMoving(md)) return true
        val m = fixed.find(md) ?: return false
        val mo = m.groupValues[1].toInt()
        return mo in 1..12 && m.groupValues[2].toInt() in 1..YearMonth.of(2024, mo).lengthOfMonth()
    }

    fun inYear(md: String, year: Int): LocalDate? {
        moving.find(md)?.let { return easter(year).plusDays(it.groupValues[1].toLong()) }
        if (!valid(md)) return null
        val (m, d) = md.split("-").map { it.toInt() }
        // 29 февруари в невисокосна година се празнува на 28-и.
        return LocalDate.of(year, m, minOf(d, YearMonth.of(year, m).lengthOfMonth()))
    }

    fun next(md: String, today: LocalDate): LocalDate? = inYear(md, today.year)?.let { if (it.isBefore(today)) inYear(md, today.year + 1) else it }
    fun prev(md: String, today: LocalDate): LocalDate? = inYear(md, today.year)?.let { if (!it.isBefore(today)) inYear(md, today.year - 1) else it }
}

/** Имени дни. Редът има значение само при повторение на име – печели първият. */
object NameDays {
    class Feast(val md: String, val title: String, val names: List<String>)
    private fun f(md: String, title: String, vararg n: String) = Feast(md, title, n.toList())

    val all = listOf(
        f("01-01", "Васильовден", "васил", "василка", "василена", "васко", "веселин", "веселина", "весела", "весело"),
        f("01-02", "Св. Силвестър", "силвестър", "силвия", "силва"),
        f("01-06", "Йордановден", "йордан", "йорданка", "дана", "данчо", "богдан", "богдана", "божидар", "божидара", "божана", "бояна", "боян", "божана"),
        f("01-07", "Ивановден", "иван", "иванка", "ивана", "ваня", "ванко", "йоан", "йоана", "жан", "жана", "ивайло", "ивелина", "иво", "ивета", "калоян", "йонка"),
        f("01-17", "Антоновден", "антон", "антония", "андон", "тони", "антоанета", "донка", "дончо"),
        f("01-18", "Атанасовден", "атанас", "атанаска", "наско", "таня", "тания"),
        f("01-25", "Св. Григорий", "григор", "григорий"),
        f("02-01", "Трифоновден", "трифон", "трифонка"),
        f("02-10", "Харалампиевден", "харалампи", "ламби"),
        f("02-14", "Св. Валентин", "валентин", "валентина"),
        f("03-09", "Св. 40 мъченици", "младен", "младена"),
        f("E-43", "Тодоровден", "тодор", "тодорка", "теодор", "теодора", "дора", "тошко", "тео"),
        f("03-25", "Благовещение", "благой", "благовест", "благовеста", "блага", "евангелина", "вангел", "благовестка"),
        f("E-8", "Лазаровден", "лазар", "лазарина", "лазара"),
        f("E-7", "Цветница", "цвета", "цветан", "цветана", "цветанка", "цветелина", "цветелин", "цветомир", "цветомира", "цветослав", "роза", "росица", "лили", "лилия", "лиляна",
            "невена", "невен", "виолета", "камелия", "ива", "калина", "калин", "ясен", "явор", "елица", "здравко", "здравка", "теменужка", "ралица", "гергина", "върбан", "върбинка", "маргаритка", "дафина", "детелина", "детелин"),
        f("E+0", "Великден", "велико", "велик", "величко", "величка", "велка", "паскал"),
        f("04-25", "Св. Марко", "марк", "марко"),
        f("E+7", "Томина неделя", "тома", "томислав", "томислава"),
        f("05-02", "Св. цар Борис", "борис", "боряна", "борислав", "борислава", "боби"),
        f("05-06", "Гергьовден", "георги", "георгина", "гергана", "гошо", "жоро", "гюро", "гинка"),
        f("05-11", "Св. Кирил и Методий", "кирил", "кирила", "методий"),
        f("E+39", "Спасовден", "спас", "спаска", "спасена"),
        f("05-21", "Св. Константин и Елена", "константин", "костадин", "костадинка", "коста", "косьо", "елена", "еленка", "лена", "ели", "елеонора"),
        f("06-24", "Еньовден", "еньо", "янко", "янка", "яна", "яни", "биляна", "билян"),
        f("06-29", "Петровден", "петър", "петя", "петра", "петрана", "пепа", "павел", "павлина", "паулина", "павлин", "полина", "поли", "камен", "петрина"),
        f("07-07", "Св. Неделя", "неделя", "неделчо", "недка", "недялка", "недялко", "неда"),
        f("07-11", "Св. Олга", "олга", "оля"),
        f("07-17", "Св. Марина", "марина", "огнян", "огняна", "маргарита"),
        f("07-18", "Св. Емилиан", "емил", "емилия", "емилиян", "емилиана"),
        f("07-20", "Илинден", "илия", "илиян", "илияна", "илиана", "илко", "илинка"),
        f("07-22", "Св. Мария Магдалина", "магдалена", "магда", "магдалина"),
        f("07-27", "Пантелеймоновден", "пантелей", "пантелеймон"),
        f("08-15", "Голяма Богородица", "мария", "мариана", "марияна", "мариян", "марин", "мара", "мариела", "мариета", "маша", "мими", "мира", "мариан", "мариела", "мария-магдалена"),
        f("08-26", "Св. Адриан и Наталия", "наталия", "натали", "наташа", "адриан", "адриана"),
        f("08-30", "Александровден", "александър", "александра", "алекс", "сашо", "саша", "сашка", "алеко", "алекса", "александрина", "сандра"),
        f("09-05", "Св. Захарий и Елисавета", "захари", "елисавета", "елизабет", "елиза"),
        f("09-14", "Кръстовден", "кръстьо", "кръстина", "кръстин", "ставри", "кръстю"),
        f("09-17", "Вяра, Надежда и Любов", "вяра", "надежда", "надя", "любов", "люба", "любка", "любомир", "любомира", "любен", "софия", "софи"),
        f("10-14", "Петковден", "петко", "петкан", "параскева", "петкана", "пенка", "пенко", "пенчо"),
        f("10-18", "Лукинден", "лука", "лъчезар", "лъчезара", "лукан"),
        f("10-26", "Димитровден", "димитър", "димитрина", "митко", "митра", "димана", "димо", "дима", "димчо"),
        f("11-08", "Архангеловден", "михаил", "михаела", "мишо", "гаврил", "гавраил", "ангел", "ангелина", "рафаил", "серафим", "рангел", "ангелка", "радослава", "радослав"),
        f("11-11", "Св. Мина", "мина", "минка", "минчо", "виктор", "виктория", "вики"),
        f("11-24", "Св. Екатерина", "екатерина", "катерина", "катя", "катина", "кети"),
        f("11-30", "Андреевден", "андрей", "андреа", "андрея", "андриана", "първан"),
        f("12-04", "Св. Варвара", "варвара"),
        f("12-05", "Савовден", "сава", "савина", "савка"),
        f("12-06", "Никулден", "никола", "николай", "николина", "нина", "кольо", "никол", "николета", "нели"),
        f("12-09", "Анинден", "анна", "ана", "анка", "ани", "анелия", "анета"),
        f("12-12", "Спиридоновден", "спиридон", "спиро", "спиридонка"),
        f("12-17", "Св. Даниил", "даниел", "даниела", "данаил", "данаила", "дани"),
        f("12-20", "Игнажден", "игнат", "игнатий"),
        f("12-22", "Св. Анастасия", "анастасия", "настя", "анастас"),
        f("12-25", "Рождество Христово", "христо", "христина", "християн", "християна", "кристиан", "кристина", "кристиян", "емануил", "емануела", "ристо"),
        f("12-27", "Стефановден", "стефан", "стефка", "стефани", "стефания", "стоян", "стоянка", "венцислав", "венцислава", "фани", "станка", "станимир", "станимира"),
    )
    private val byName = HashMap<String, Feast>().apply { all.forEach { x -> x.names.forEach { putIfAbsent(it, x) } } }

    fun of(name: String): Feast? = name.trim().lowercase().split(Regex("[\\s,.()]+")).firstNotNullOfOrNull { byName[it] }
    fun title(md: String): String = all.firstOrNull { it.md == md }?.title ?: ""
    /** Подвижните празници – за избора на имен ден. */
    val movingFeasts = all.filter { Dates.isMoving(it.md) }
}

/** Един повод на един човек, с най-близката дата. */
class Occ(val kind: String, val label: String, val icon: String, val md: String, val date: LocalDate, val prev: LocalDate?, val today: LocalDate, val age: Int?) {
    val days = ChronoUnit.DAYS.between(today, date).toInt()
}

object Occs {
    const val BD = "Рожден ден"; const val ND = "Имен ден"; const val XMAS = "Коледа"
    /** Подарък, даден до толкова дни след повода, още е за него. */
    private const val LATE = 14L

    fun of(p: Person, today: LocalDate = LocalDate.now()): List<Occ> = listOfNotNull(
        mk("bd", BD, "cake", p.bd, today, p.birthYear), mk("nd", ND, "star", p.nd, today),
        if (p.xmas) mk("xmas", XMAS, "tree", "12-25", today) else null,
        if (p.oName.isNotBlank()) mk("o", p.oName, "flag", p.oDate, today) else null,
    ).sortedBy { it.days }

    private fun mk(k: String, label: String, icon: String, md: String, today: LocalDate, by: Int = 0): Occ? {
        val d = Dates.next(md, today) ?: return null
        return Occ(k, label, icon, md, d, Dates.prev(md, today), today, if (by in 1900..d.year) d.year - by else null)
    }

    fun next(p: Person, today: LocalDate = LocalDate.now()) = of(p, today).firstOrNull()
    fun icon(label: String) = when (label) { BD -> "cake"; ND -> "star"; XMAS -> "tree"; else -> "flag" }
    /** „бюджет за …“ */
    fun forText(label: String) = when (label) { BD -> "рождения ден"; ND -> "имения ден"; XMAS -> "Коледа"; else -> label.replaceFirstChar { it.lowercase() } }

    /** За този повод ли е подаръкът: по името му; без повод се брои към най-близкия. */
    fun belongs(p: Person, i: Idea, o: Occ): Boolean {
        val first = next(p, o.today)
        if (if (i.occ.isEmpty()) first?.label != o.label else i.occ != o.label) return false
        if (i.status != St.GIVEN) return true
        // Вече подареното е за сегашния кръг само ако не е дадено за миналия (или малко след него).
        val g = i.givenDate ?: return false
        return !g.isAfter(o.date) && (o.prev == null || g.isAfter(o.prev.plusDays(LATE)))
    }

    /** Похарчено за точно този повод (купено и вече дадено за него). */
    fun spent(p: Person, o: Occ?) = p.ideas.filter { it.status != St.IDEA && (o == null || belongs(p, it, o)) }.filter { o != null || it.status == St.BOUGHT }.sumOf { it.price ?: 0.0 }
    fun planned(p: Person, o: Occ?) = p.ideas.filter { it.status == St.IDEA && (o == null || belongs(p, it, o)) }.sumOf { it.price ?: 0.0 }

    /** При „Подарен“ без избран повод: най-близкият по дата, и току-що минал. */
    fun nearestLabel(p: Person, today: LocalDate = LocalDate.now()): String = of(p, today).minByOrNull { o ->
        minOf(o.days.toLong(), o.prev?.let { ChronoUnit.DAYS.between(it, today) }?.takeIf { it <= LATE } ?: Long.MAX_VALUE)
    }?.label ?: "Подарък"

    fun after(days: Int) = when (days) { 0 -> "днес"; 1 -> "утре"; else -> "след $days дни" }
}

/** Коледният списък: по един ред на човек. */
object Xmas {
    enum class State { DONE, IDEA, NONE }
    class Row(val p: Person, val ideas: List<Idea>, val state: State, val occ: Occ)

    fun rows(db: Db, today: LocalDate = LocalDate.now()): List<Row> = db.people.filter { it.xmas }.mapNotNull { p ->
        val o = Occs.of(p, today).firstOrNull { it.kind == "xmas" } ?: return@mapNotNull null
        val l = p.ideas.filter { Occs.belongs(p, it, o) }.sortedByDescending { it.status.ordinal }
        Row(p, l, when { l.any { it.status != St.IDEA } -> State.DONE; l.isNotEmpty() -> State.IDEA; else -> State.NONE }, o)
    }.sortedWith(compareBy({ -it.state.ordinal }, { it.p.name }))

    fun spent(r: List<Row>) = r.sumOf { x -> x.ideas.filter { it.status != St.IDEA }.sumOf { it.price ?: 0.0 } }
    fun planned(r: List<Row>) = r.sumOf { x -> x.ideas.filter { it.status == St.IDEA }.sumOf { it.price ?: 0.0 } }

    fun text(r: List<Row>) = "Коледен списък\n" + r.joinToString("\n") { x ->
        (if (x.state == State.DONE) "✓ " else "○ ") + x.p.name + ": " + (x.ideas.joinToString(", ") { it.text }.ifEmpty { "още няма идея" })
    }
}
