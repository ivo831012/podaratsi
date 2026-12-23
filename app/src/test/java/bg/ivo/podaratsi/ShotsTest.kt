package bg.ivo.podaratsi

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import bg.ivo.podaratsi.data.*
import bg.ivo.podaratsi.ui.*
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h851dp-xhdpi")
class ShotsTest {
    @get:Rule val r = createAndroidComposeRule<MainActivity>()
    private fun shot(n: String) { r.mainClock.advanceTimeBy(1200); r.waitForIdle(); r.onRoot().captureRoboImage("shots/$n.png") }
    private fun ui(f: () -> Unit) { r.runOnUiThread(f); r.mainClock.advanceTimeBy(1200); r.waitForIdle() }
    private fun tap(t: String, n: Int = -1) {
        val l = r.onAllNodes((hasText(t) or hasContentDescription(t)) and hasAnyAncestorOrSelfClick())
        val c = l.fetchSemanticsNodes().size; assertTrue("няма „$t“", c > 0)
        l[if (n < 0) c - 1 else n].performClick(); r.mainClock.advanceTimeBy(1200); r.waitForIdle()
    }
    private fun hasAnyAncestorOrSelfClick() = hasClickAction() or hasAnyAncestor(hasClickAction())
    private fun reset(d: Db) = ui { Ui.sheet = null; Ui.snack = null; Ui.ideaFilter = IF.ALL; Ui.search = false; Ui.query = ""; Store.set(d); Ui.open(Tab.IDEAS) }
    private fun pic(c: Int): String {
        val b = Bitmap.createBitmap(500, 500, Bitmap.Config.ARGB_8888)
        Canvas(b).apply { drawColor(0xFFF2E6D8.toInt()); drawCircle(250f, 280f, 150f, Paint().apply { color = c }) }
        return Store.savePhoto(b)
    }
    private fun sample(): Db {
        val d = dbOf(javaClass.getResource("/sample.json")!!.readText())
        return d.copy(free = listOf(
            Idea("f1", "Ваза от цветно стъкло", 32.0, "зелената или синята", photo = pic(0xFF2E8B7A.toInt()), url = "https://www.emag.bg/vaza/pd/D1/", created = 30),
            Idea("f2", "Пъзел 1000 части", 14.5, status = St.BOUGHT, created = 20),
            Idea("f3", "Билет за концерт", created = 10)))
    }

    @Test fun flow() {
        reset(Db()); shot("01-prazno")
        tap("Нова идея"); shot("02-nova-bez-hora")
        r.onAllNodes(hasSetTextAction())[0].performTextInput("Кана за вода"); tap("Запази идеята")
        assertEquals("Кана за вода", Store.db.free.single().text); shot("03-parva-ideya")
        tap("Свържи с човек"); shot("04-svarzhi-bez-hora")
        tap("Нов човек"); r.onAllNodes(hasSetTextAction())[0].performTextInput("Ани"); tap("Запази")
        assertTrue(Store.db.free.isEmpty()); assertEquals("Кана за вода", Store.db.people.single().ideas.single().text); shot("05-nov-chovek-s-ideya")

        val d = sample(); reset(d); shot("10-idei")
        tap("Без човек", 0); shot("11-filtar-bez-chovek"); tap("Всички", 0)
        tap("Свържи с човек", 0); shot("12-za-kogo")
        tap("Мама"); assertEquals(2, Store.db.free.size); assertTrue(Store.db.person("p1")!!.ideas.any { it.id == "f1" && it.occ.isNotEmpty() }); shot("13-svarzano")
        tap("Отмени"); assertEquals(d.free, Store.db.free); assertEquals(d.people, Store.db.people)
        tap("Ваза от цветно стъкло"); shot("14-redakciya-bez-chovek")
        tap("Иван"); shot("15-izbran-ivan"); tap("Запази идеята"); assertTrue(Store.db.person("p2")!!.ideas.any { it.id == "f1" })
        tap("Ваза от цветно стъкло"); shot("16-svarzana"); r.onNodeWithText("Без човек", useUnmergedTree = false).let { }
        ui { Store.set(Store.db.place(Store.db.person("p2")!!.ideas.first { it.id == "f1" }, null)); Ui.sheet = null }
        // Купена идея без човек → „Подарен“ пита на кого.
        reset(d); tap("Купен, избери на кого го подари"); shot("17-na-kogo")
        tap("Иван"); assertEquals(St.GIVEN, Store.db.person("p2")!!.ideas.first { it.id == "f2" }.status); shot("18-podareno")
        // Свързана → без човек от редакцията
        reset(d); tap("Челник"); tap("Без човек"); tap("Запази идеята"); assertTrue(Store.db.free.any { it.id == "i5" }); assertTrue(Store.db.person("p2")!!.ideas.none { it.id == "i5" }); shot("19-bez-chovek")
        // Изтриване
        reset(d); tap("Билет за концерт"); ui { }; r.onAllNodes(hasText("Изтрий идеята"))[0].performScrollTo(); tap("Изтрий идеята"); tap("Натисни пак, за да изтриеш"); assertEquals(2, Store.db.free.size)
        reset(d); ui { Ui.open(Tab.PEOPLE); Ui.search = true; Ui.query = "ваза" }; shot("20-tarsene")
        // Споделено от Chrome
        reset(d); ui { Ui.share(Draft(text = "Лампа за четене")) }; shot("21-spodeleno"); assertNull((Ui.sheet as Sheet.IdeaEdit).pid)
        reset(d); ui { Store.prefs { it.copy(theme = "dark") } }; shot("30-tamna-idei"); tap("Свържи с човек", 0); shot("31-tamna-za-kogo")
    }

    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 1.3f) fun small() { reset(sample()); shot("40-malak-idei"); tap("Свържи с човек", 0); shot("41-malak-za-kogo") }
}
