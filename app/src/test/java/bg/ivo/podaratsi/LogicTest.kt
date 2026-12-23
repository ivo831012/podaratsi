package bg.ivo.podaratsi

import bg.ivo.podaratsi.data.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate

class LogicTest {
    private fun d(s: String) = LocalDate.parse(s)
    private fun idea(t: String, pr: Double, st: St, occ: String = "", given: String = "") = Idea(uid(), t, pr, status = st, occ = occ, given = given)

    @Test fun easterAndMovingFeasts() {
        assertEquals(d("2024-05-05"), Dates.easter(2024)); assertEquals(d("2025-04-20"), Dates.easter(2025))
        assertEquals(d("2026-04-12"), Dates.easter(2026)); assertEquals(d("2027-05-02"), Dates.easter(2027))
        // Тодоровден: 28.02.2026 и 20.03.2027; Цветница: 05.04.2026 и 25.04.2027.
        assertEquals(d("2026-02-28"), Dates.inYear(NameDays.of("Тодор")!!.md, 2026)); assertEquals(d("2027-03-20"), Dates.inYear("E-43", 2027))
        assertEquals(d("2026-04-05"), Dates.inYear(NameDays.of("Цветелина Петрова")!!.md, 2026))
        assertEquals(d("2027-04-25"), Dates.next("E-7", d("2026-12-23")))
        assertEquals(d("2027-02-28"), Dates.next("02-29", d("2026-12-23")))
        assertTrue(NameDays.all.all { Dates.valid(it.md) })
    }

    @Test fun nameDays() {
        assertEquals("Архангеловден", NameDays.of("Михаил")!!.title); assertEquals("Александровден", NameDays.of("леля Александра")!!.title)
        assertEquals("08-15", NameDays.of("Мария")!!.md); assertNull(NameDays.of("Мама"))
        NameDays.all.forEach { f -> f.names.forEach { assertEquals("$it", it.lowercase(), it) } }
    }

    @Test fun budgetIsPerOccasion() {
        val today = d("2026-12-23")
        val p = Person("p", "Мама", bd = "01-08", birthYear = 1961, xmas = true, budget = 60.0, ideas = listOf(
            idea("Саксия", 24.0, St.BOUGHT, "Рожден ден"), idea("Шал", 35.0, St.BOUGHT, "Коледа"), idea("Чай", 18.0, St.IDEA, "Рожден ден"),
            idea("Кана", 40.0, St.GIVEN, "Рожден ден", "2026-01-15"), idea("Без повод", 5.0, St.BOUGHT)))
        val os = Occs.of(p, today); val x = os.first { it.kind == "xmas" }; val b = os.first { it.kind == "bd" }
        assertEquals(40.0, Occs.spent(p, x), 1e-9)   // шалът и купеното без повод (Коледа е най-близо)
        assertEquals(24.0, Occs.spent(p, b), 1e-9)   // без кана от миналия рожден ден и без Коледа
        assertEquals(18.0, Occs.planned(p, b), 1e-9)
        assertEquals(66, b.age); assertEquals(16, b.days)
        // Даден днес за утрешната Коледа още се брои; даден на 26-и е за миналата.
        val q = p.copy(ideas = listOf(idea("Шал", 35.0, St.GIVEN, "Коледа", "2026-12-24")))
        assertEquals(35.0, Occs.spent(q, Occs.of(q, d("2026-12-25")).first { it.kind == "xmas" }), 1e-9)
        assertEquals(0.0, Occs.spent(q, Occs.of(q, d("2026-12-26")).first { it.kind == "xmas" }), 1e-9)
        assertEquals("Коледа", Occs.nearestLabel(p, d("2026-12-26")))
    }

    @Test fun oldDataIsRead() {
        val db = dbOf("""{"people":[{"id":"a","name":"Мама","group":"Семейство","bd":"01-08","nd":"08-15","xmas":true,"oName":"","oDate":"","likes":["чай","книги"],"budget":60,"tint":1,
            "ideas":[{"id":"i","text":"Кана","price":40,"status":"given","occ":"Рожден ден","year":2026,"gm":0,"created":5},{"id":"j","text":"Шал","price":"","status":"bought"}]},{"name":"","group":"нещо","budget":""}]}""")
        val p = db.people[0]
        assertEquals("чай, книги", p.likes); assertEquals(60.0, p.budget!!, 1e-9); assertEquals("2026-01-15", p.ideas[0].given); assertNull(p.ideas[1].price)
        assertEquals("Без име", db.people[1].name); assertEquals("Друго", db.people[1].group); assertNull(db.people[1].budget)
        val full = Db(listOf(p.copy(photo = "x.jpg", birthYear = 1961, nd = "E-7", sizes = Sizes("M", "38"), ideas = listOf(p.ideas[1].copy(url = "https://x.bg", photo = "y.jpg")))), Prefs("dark", sent = mapOf("k" to 3), noNameDay = setOf("a")))
        assertEquals(full, dbOf(full.json()))
        assertTrue(runCatching { dbOf("{}") }.isFailure)
    }

    @Test fun reminders() {
        val p = Person("p", "Мама", bd = "01-08", birthYear = 1961, ideas = listOf(idea("Чай", 18.0, St.IDEA, "Рожден ден")))
        fun due(p: Person, day: String, sent: Map<String, Int> = emptyMap()) = Remind.due(Db(listOf(p), Prefs(sent = sent)), d(day))
        assertTrue(due(p, "2026-12-24").isEmpty())
        val m = due(p, "2026-12-25").single()
        assertEquals(14, m.stage); assertEquals("Рожден ден на Мама – след 14 дни", m.title); assertTrue(m.text.contains("Чай") && m.text.contains("66"))
        assertTrue(due(p, "2026-12-26", mapOf(m.key to 14)).isEmpty())
        assertEquals(7, due(p, "2027-01-01", mapOf(m.key to 14)).single().stage)
        val b = p.copy(ideas = p.ideas.map { it.copy(status = St.BOUGHT) })
        assertTrue(due(b, "2027-01-01").isEmpty()); assertEquals(3, due(b, "2027-01-05").single().stage)
        assertEquals("Днес: Рожден ден на Мама", due(b, "2027-01-08", mapOf(m.key to 3)).single().title)
        val x = Remind.due(Db(listOf(Person("a", "Иван", xmas = true, ideas = listOf(idea("Челник", 20.0, St.BOUGHT, "Коледа"))), Person("b", "Ани", xmas = true))), d("2026-12-23")).single()
        assertNull(x.person); assertTrue(x.text.contains("1 от 2") && x.text.contains("Ани"))
    }

    @Test fun christmasList() {
        val db = Db(listOf(Person("a", "Иван", xmas = true, ideas = listOf(idea("Челник", 20.0, St.BOUGHT, "Коледа"))), Person("b", "Ани", xmas = true, bd = "12-24", ideas = listOf(idea("Шал", 9.0, St.IDEA, "Рожден ден"))), Person("c", "Без")))
        val r = Xmas.rows(db, d("2026-12-23"))
        assertEquals(listOf("Ани", "Иван"), r.map { it.p.name }); assertEquals(Xmas.State.NONE, r[0].state); assertEquals(20.0, Xmas.spent(r), 1e-9)
        assertTrue(Xmas.text(r).contains("✓ Иван: Челник"))
    }

    @Test fun ideasWithoutAPerson() {
        val a = idea("Ваза", 25.0, St.IDEA).copy(photo = "v.jpg", url = "https://x.bg", note = "синя"); val b = idea("Пъзел", 12.0, St.BOUGHT)
        val m = Person("m", "Мама", bd = "01-08", photo = "m.jpg"); val i = Person("i", "Иван")
        val db = Db(listOf(m, i)).place(a, null).place(b, null)
        assertEquals(listOf(a, b), db.free); assertEquals(setOf("v.jpg", "m.jpg"), db.photos); assertEquals(db, dbOf(db.json()))
        // Свързване, преместване и обратно – идеята е винаги само на едно място.
        val x = db.place(a.copy(occ = "Рожден ден"), "m")
        assertEquals(listOf(b), x.free); assertEquals("Рожден ден", x.person("m")!!.ideas.single().occ)
        val y = x.place(a, "i"); assertTrue(y.person("m")!!.ideas.isEmpty()); assertEquals(a, y.person("i")!!.ideas.single())
        assertEquals(listOf(b, a), y.place(a, null).free); assertTrue(y.place(a, null).person("i")!!.ideas.isEmpty())
        assertEquals("нова", db.place(a.copy(text = "нова"), null).free[0].text)
        assertTrue(db.drop(a.id).drop(b.id).free.isEmpty()); assertTrue(Db().empty); assertFalse(Db(free = listOf(a)).empty)
        assertTrue(dbOf("""{"people":[]}""").free.isEmpty())
    }

    @Test fun suggestions() {
        val p = Person("p", "Иван", likes = "планина, кафе", budget = 30.0, ideas = listOf(idea("Челник", 20.0, St.GIVEN, "Коледа", "2025-12-15")))
        val r = Catalog.suggest(p, 3)
        assertTrue(r.matched && r.items.all { it.s.price <= 33 }); assertTrue(r.items.none { it.s.text == "Челник" }); assertEquals(listOf("Челник"), r.hiddenOf)
        assertTrue(Catalog.of("вино").any { it.name == "Вино" }); assertTrue(Catalog.of("виновен").none { it.name == "Вино" })
    }

    @Test fun pageWithAndWithoutPrice() {
        val a = PageReader.parse("""<script type="application/ld+json">{"@type":"Product","name":"Слушалки","image":"https://x.bg/a.jpg","offers":{"price":"195.58","priceCurrency":"BGN"}}</script>""")!!
        assertEquals(100.0, a.eur!!, 1e-9); assertEquals("https://x.bg/a.jpg", a.image)
        val b = PageReader.parse("""<title>Ваза | Магазин</title><meta property="og:title" content="Ваза"><meta property="og:image" content="/v.jpg">""")!!
        assertEquals("Ваза", b.name); assertNull(b.eur); assertEquals("/v.jpg", b.image)
        assertNull(PageReader.parse("""<meta property="og:title" content="X"><meta property="product:price:amount" content="5"><meta property="product:price:currency" content="USD">""")!!.eur)
        assertEquals("https://www.emag.bg/a/pd/D1/", PageReader.extractUrl("Виж https://www.emag.bg/a/pd/D1/ !"))
    }

    @Test fun storeSurvivesABrokenFile() {
        val dir = File.createTempFile("pod", "").let { it.delete(); it.mkdirs(); it }
        Store.open(dir); assertTrue(Store.fresh)
        assertEquals(1, Store.migrate("""{"people":[{"id":"a","name":"Мама","ideas":[]}]}""")); assertFalse(Store.fresh)
        Store.open(dir); assertEquals("Мама", Store.db.people[0].name)
        File(dir, "podaratsi.json").writeText("{\"people\":[{")
        Store.open(dir); assertEquals("Мама", Store.db.people[0].name); assertTrue(Store.notice.isNotEmpty()); Store.notice = ""
        // Архив и връщане, със снимка; повреден архив не пипа нищо.
        Store.photo("s.jpg").writeText("снимка"); Store.update { it.with(it.people[0].copy(photo = "s.jpg")) }
        val out = java.io.ByteArrayOutputStream(); Store.backup(out)
        Store.photo("s.jpg").delete(); Store.set(Db())
        assertFalse(Store.restore { "PK повреден".byteInputStream() }); assertTrue(Store.db.people.isEmpty())
        assertTrue(Store.restore { out.toByteArray().inputStream() })
        assertEquals("Мама", Store.db.people[0].name); assertEquals("снимка", Store.photo("s.jpg").readText())
        assertTrue(Store.restore { """{"people":[{"name":"Иван"}]}""".byteInputStream() }); assertEquals("Иван", Store.db.people[0].name)
    }
}
