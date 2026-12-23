package bg.ivo.podaratsi

import android.graphics.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import bg.ivo.podaratsi.data.*
import bg.ivo.podaratsi.ui.*
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h1500dp-420dpi")
class ShotTest {
    @get:Rule val r = createAndroidComposeRule<MainActivity>()
    private fun shot(n: String) {
        repeat(4) { ShadowLooper.idleMainLooper(); r.mainClock.advanceTimeBy(600) }; ShadowLooper.idleMainLooper()
        captureScreenRoboImage("shots/$n.png")
    }
    private fun pic(face: Boolean): Bitmap {
        val b = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888); val c = Canvas(b); val p = Paint(1)
        c.drawColor(if (face) Color.rgb(150, 190, 215) else Color.WHITE)
        if (face) { p.color = Color.rgb(90, 60, 45); c.drawCircle(600f, 380f, 230f, p); p.color = Color.rgb(240, 200, 170); c.drawCircle(600f, 430f, 180f, p); p.color = Color.rgb(70, 120, 90); c.drawOval(250f, 640f, 950f, 1200f, p) }
        else { p.color = Color.rgb(60, 110, 170); c.drawRoundRect(380f, 250f, 820f, 780f, 60f, 60f, p); p.color = Color.rgb(90, 160, 90); c.drawCircle(600f, 200f, 150f, p) }
        return b
    }
    private fun run(t: String) {
        val main = Thread.currentThread()
        Thread { Thread.sleep(420000); java.io.File("shots").mkdirs(); java.io.File("shots/hang-$t.png").writeText(main.stackTrace.joinToString("\n")); Runtime.getRuntime().halt(3) }.apply { isDaemon = true }.start()
        r.mainClock.autoAdvance = false
        while (Ui.stack.size > 1) Ui.stack.removeAt(1); Ui.tab = Tab.PEOPLE; Ui.sheet = null; Ui.snack = null; Ui.filter = "Всички"
        Store.set(Db()); C.dark = t == "dark"; Store.prefs { it.copy(theme = t) }
        shot("$t-00-empty")
        val d = dbOf(javaClass.getResource("/sample.json")!!.readText())
        val face = Store.savePhoto(Bitmap.createBitmap(pic(true), 150, 0, 900, 900)); val pot = Store.savePhoto(pic(false))
        val m = d.people[0].let { it.copy(photo = face, birthYear = 1961, sizes = Sizes("M / 40", "38", "17", "не носи вълна"), ideas = it.ideas.mapIndexed { i, x -> if (i == 0) x.copy(photo = pot, url = "https://www.emag.bg/saksia/pd/D1/") else x }) }
        val todor = Person("t", "Тодор", "Приятели", tint = 3, xmas = true, likes = "риболов")
        Store.set(d.copy(people = listOf(m) + d.people.drop(1) + todor, prefs = Prefs(theme = t)))
        shot("$t-01-home")
        Ui.go(Scr.One("p1")); shot("$t-02-person")
        Ui.sheet = Sheet.IdeaEdit("p1", Store.db.person("p1")!!.ideas[0]); shot("$t-03-idea")
        Ui.sheet = null; shot("tmp"); Ui.sheet = Sheet.IdeaEdit("p1", null); shot("$t-04-idea-new")
        Ui.sheet = null; shot("tmp"); Ui.sheet = Sheet.PersonEdit(Store.db.person("p1")); shot("$t-05-edit")
        Ui.sheet = null; shot("tmp"); Ui.sheet = Sheet.PersonEdit(Store.db.person("p1"), "budget"); shot("$t-05b-edit")
        Ui.sheet = null; shot("tmp"); Ui.sheet = Sheet.Menu(Store.db.person("p1")!!); shot("$t-06-menu")
        Ui.sheet = null; shot("tmp"); Ui.go(Scr.Suggest("p1")); shot("$t-07-suggest")
        Ui.back(); Ui.back(); Ui.go(Scr.One("t")); shot("$t-08-todor")
        Ui.back(); Ui.go(Scr.Christmas); shot("$t-09-xmas")
        Ui.back(); Ui.tab = Tab.OCC; shot("$t-10-occ")
        Ui.tab = Tab.IDEAS; shot("$t-11-ideas")
        Ui.update = UpdateInfo("2.0.99", 99, "Поправки по снимките", "https://x", 9000000L); Ui.tab = Tab.SETTINGS; shot("$t-12-settings"); Ui.update = null
        if (t == "light") { Ui.tab = Tab.PEOPLE; Ui.crop = Ui.Crop(pic(true)) {}; shot("$t-13-crop"); Ui.crop = null; Ui.photo = pot; shot("$t-14-view"); Ui.photo = ""; Ui.sheet = Sheet.PersonEdit(null); shot("$t-15-new") }
    }
    @Test fun light() = run("light")
    @Test fun dark() = run("dark")
}
