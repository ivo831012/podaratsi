package bg.ivo.podaratsi.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Състоянието на един подарък. */
enum class St(val key: String, val title: String) {
    IDEA("idea", "Идея"), BOUGHT("bought", "Купен"), GIVEN("given", "Подарен");
    companion object { fun of(s: String?) = entries.firstOrNull { it.key == s } ?: IDEA }
}

data class Idea(
    val id: String,
    val text: String,
    val price: Double? = null,
    val note: String = "",
    val status: St = St.IDEA,
    /** За кой повод е: „Рожден ден“, „Коледа“…; празно = за следващия. */
    val occ: String = "",
    /** Кога е подарен (ISO); при старите записи се знае само месецът. */
    val given: String = "",
    val created: Long = 0,
    /** Име на файла в папката със снимки. */
    val photo: String = "",
    val url: String = "",
) {
    val givenDate: LocalDate? get() = runCatching { LocalDate.parse(given) }.getOrNull()
}

/** Размери – за да не се налага да питаш. */
data class Sizes(val clothes: String = "", val shoes: String = "", val ring: String = "", val other: String = "") {
    val any get() = listOf(clothes, shoes, ring, other).any { it.isNotBlank() }
}

data class Person(
    val id: String,
    val name: String,
    val group: String = Groups[0],
    /** „ММ-ДД“. */
    val bd: String = "",
    val birthYear: Int = 0,
    /** „ММ-ДД“ или спрямо Великден: „E-7“ (Цветница). */
    val nd: String = "",
    val xmas: Boolean = false,
    val oName: String = "",
    val oDate: String = "",
    val likes: String = "",
    val budget: Double? = null,
    val tint: Int = 0,
    val ideas: List<Idea> = emptyList(),
    val photo: String = "",
    val sizes: Sizes = Sizes(),
) {
    val hasBudget get() = budget != null && budget > 0
    val likesList get() = likes.split(',', ';', '\n').map { it.trim() }.filter { it.isNotEmpty() }
    val open get() = ideas.filter { it.status != St.GIVEN }
    val givenList get() = ideas.filter { it.status == St.GIVEN }.sortedWith(compareByDescending<Idea> { it.given }.thenByDescending { it.created })
}

val Groups = listOf("Семейство", "Приятели", "Работа", "Друго")

data class Prefs(
    /** "", "light", "dark". */
    val theme: String = "",
    val remind: Boolean = true,
    val hour: Int = 10,
    /** Напомнянията, които вече са излезли: „човек:повод:дата“ → най-близкият етап в дни. */
    val sent: Map<String, Int> = emptyMap(),
    val backupDir: String = "",
    val backupLast: String = "",
    /** Хора, при които е отказано предложението за имен ден. */
    val noNameDay: Set<String> = emptySet(),
    val askedNotif: Boolean = false,
)

/** [free] са идеите, които още не са за определен човек. */
data class Db(val people: List<Person> = emptyList(), val prefs: Prefs = Prefs(), val free: List<Idea> = emptyList()) {
    val empty get() = people.isEmpty() && free.isEmpty()
    val photos get() = (people.flatMap { p -> p.ideas.map { it.photo } + p.photo } + free.map { it.photo }).filter { it.isNotEmpty() }.toSet()
    /** Слага идеята при човека [pid] (null = без човек) и я маха от предишното ѝ място. */
    fun place(i: Idea, pid: String?): Db {
        fun List<Idea>.put(here: Boolean) = when {
            !here -> filter { it.id != i.id }
            any { it.id == i.id } -> map { if (it.id == i.id) i else it }
            else -> this + i
        }
        return copy(people = people.map { it.copy(ideas = it.ideas.put(it.id == pid)) }, free = free.put(pid == null))
    }
    fun drop(id: String) = copy(people = people.map { p -> p.copy(ideas = p.ideas.filter { it.id != id }) }, free = free.filter { it.id != id })
    fun person(id: String?) = people.firstOrNull { it.id == id }
    fun with(p: Person) = copy(people = people.map { if (it.id == p.id) p else it })
}

fun uid(): String = java.lang.Long.toString(System.currentTimeMillis(), 36) + (0..4).map { "abcdefghijkmnpqrstuvwxyz23456789".random() }.joinToString("")

// ---------- JSON (чете и архивите от старата версия) ----------

private fun JSONObject.s(k: String): String = if (isNull(k)) "" else optString(k, "")
private fun JSONObject.d(k: String): Double? = if (isNull(k)) null else when (val v = opt(k)) {
    is Number -> v.toDouble()
    is String -> v.replace(',', '.').trim().toDoubleOrNull()
    else -> null
}?.takeIf { it.isFinite() && it >= 0 }

private fun JSONArray?.objects(): List<JSONObject> = this?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } } ?: emptyList()

private fun ideaOf(o: JSONObject): Idea {
    val st = St.of(o.s("status"))
    // Старите записи пазят само година и месец (от 0).
    val given = o.s("given").ifEmpty {
        val y = o.optInt("year"); if (st != St.GIVEN || y < 1900) "" else {
            val m = if (o.has("gm") && !o.isNull("gm")) o.optInt("gm") + 1 else 1
            "%04d-%02d-15".format(y, m.coerceIn(1, 12))
        }
    }
    return Idea(o.s("id").ifEmpty { uid() }, o.s("text"), o.d("price"), o.s("note"), st, o.s("occ"), if (st == St.GIVEN) given else "",
        o.optLong("created"), o.s("photo"), o.s("url"))
}

private fun personOf(o: JSONObject, i: Int): Person {
    val g = o.s("group")
    val likes = o.opt("likes").let { l -> if (l is JSONArray) (0 until l.length()).joinToString(", ") { l.optString(it) } else o.s("likes") }
    val z = o.optJSONObject("sizes") ?: JSONObject()
    return Person(
        o.s("id").ifEmpty { uid() }, o.s("name").trim().ifEmpty { "Без име" }, if (g in Groups) g else if (g.isEmpty()) Groups[0] else "Друго",
        o.s("bd").takeIf { Dates.valid(it) } ?: "", o.optInt("by"), o.s("nd").takeIf { Dates.valid(it) } ?: "", o.optBoolean("xmas"),
        o.s("oName"), o.s("oDate").takeIf { Dates.valid(it) } ?: "", likes, o.d("budget")?.takeIf { it > 0 }, if (o.has("tint")) o.optInt("tint") else i,
        o.optJSONArray("ideas").objects().map { ideaOf(it) }, o.s("photo"), Sizes(z.s("c"), z.s("s"), z.s("r"), z.s("o"))
    )
}

/** Хвърля грешка, ако текстът не е архив от „Подаръци“. */
fun dbOf(text: String): Db {
    val o = JSONObject(text)
    val a = o.getJSONArray("people")
    val s = o.optJSONObject("prefs") ?: JSONObject()
    val sent = s.optJSONObject("sent")?.let { m -> m.keys().asSequence().associateWith { m.optInt(it) } } ?: emptyMap()
    val nn = s.optJSONArray("noNd")?.let { x -> (0 until x.length()).map { x.optString(it) }.toSet() } ?: emptySet()
    return Db(
        a.objects().mapIndexed { i, p -> personOf(p, i) },
        Prefs(s.s("theme"), s.optBoolean("remind", true), s.optInt("hour", 10).coerceIn(0, 23), sent, s.s("bkdir"), s.s("bklast"), nn, s.optBoolean("asked")),
        o.optJSONArray("free").objects().map { ideaOf(it) }.map { if (it.status == St.GIVEN) it.copy(status = St.BOUGHT, given = "") else it }
    )
}

private fun Idea.json() = JSONObject().put("id", id).put("text", text).put("price", price ?: JSONObject.NULL).put("note", note).put("status", status.key)
    .put("occ", occ).put("given", given).put("created", created).put("photo", photo).put("url", url)

fun Db.json(): String = JSONObject().apply {
    put("v", 2); put("app", "Подаръци")
    put("people", JSONArray().apply {
        people.forEach { p ->
            put(JSONObject().put("id", p.id).put("name", p.name).put("group", p.group).put("bd", p.bd).put("by", p.birthYear).put("nd", p.nd).put("xmas", p.xmas)
                .put("oName", p.oName).put("oDate", p.oDate).put("likes", p.likes).put("budget", p.budget ?: JSONObject.NULL).put("tint", p.tint).put("photo", p.photo)
                .put("sizes", JSONObject().put("c", p.sizes.clothes).put("s", p.sizes.shoes).put("r", p.sizes.ring).put("o", p.sizes.other))
                .put("ideas", JSONArray().apply { p.ideas.forEach { put(it.json()) } }))
        }
    })
    put("free", JSONArray().apply { free.forEach { put(it.json()) } })
    put("prefs", JSONObject().put("theme", prefs.theme).put("remind", prefs.remind).put("hour", prefs.hour).put("bkdir", prefs.backupDir).put("bklast", prefs.backupLast)
        .put("asked", prefs.askedNotif).put("noNd", JSONArray(prefs.noNameDay.toList()))
        .put("sent", JSONObject().apply { prefs.sent.forEach { (k, v) -> put(k, v) } }))
}.toString()
