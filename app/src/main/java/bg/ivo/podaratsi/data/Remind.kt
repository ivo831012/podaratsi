package bg.ivo.podaratsi.data

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import bg.ivo.podaratsi.MainActivity
import bg.ivo.podaratsi.R
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Напомнянията: веднъж на ден се проверява кой повод наближава. Работят и при затворено приложение. */
object Remind {
    private const val CH = "occasions"

    /** Етапите в дни; тези в [ifNotBought] излизат само докато няма купен подарък. */
    private val stages = listOf(14, 7, 3, 2, 1, 0)
    private val ifNotBought = setOf(14, 7, 2, 1)

    /** Какво да се каже днес. [person] = null за общото коледно напомняне. */
    data class Msg(val key: String, val stage: Int, val title: String, val text: String, val person: String?)

    fun due(db: Db, today: LocalDate): List<Msg> {
        val out = ArrayList<Msg>()
        fun stageOf(days: Int) = stages.filter { it >= days }.minOrNull()
        fun fresh(key: String, stage: Int) = (db.prefs.sent[key] ?: Int.MAX_VALUE) > stage
        for (p in db.people) for (o in Occs.of(p, today)) {
            if (o.kind == "xmas") continue
            val st = stageOf(o.days) ?: continue
            val key = "${p.id}:${o.kind}:${o.date}"
            if (!fresh(key, st)) continue
            val mine = p.ideas.filter { Occs.belongs(p, it, o) }
            val got = mine.filter { it.status != St.IDEA }
            if (got.isNotEmpty() && st in ifNotBought) continue
            val whose = if (o.kind == "o") "${o.label} · ${p.name}" else "${o.label} на ${p.name}"
            val age = o.age?.let { " Става на $it." } ?: ""
            out += Msg(key, st, if (o.days == 0) "Днес: $whose" else "$whose – ${Occs.after(o.days)}", when {
                got.isNotEmpty() -> (if (o.days == 0) "Подаръкът е готов: " else "Купено: ") + got.joinToString(", ") { it.text } + "." + age
                mine.isNotEmpty() -> "Още нищо не е купено. Имаш ${if (mine.size == 1) "идея: ${mine[0].text}" else "${mine.size} идеи"}." + age
                else -> (if (o.days == 0) "Не забравяй да се обадиш." else "Още няма идея – виж предложенията.") + age
            }, p.id)
        }
        // Коледа – едно общо напомняне за всички.
        val rows = Xmas.rows(db, today)
        rows.firstOrNull()?.occ?.let { o ->
            val st = stageOf(o.days) ?: return@let
            val key = "xmas:${o.date}"
            val left = rows.filter { it.state != Xmas.State.DONE }
            if (!fresh(key, st) || (left.isEmpty() && st in ifNotBought)) return@let
            out += Msg(key, st, if (o.days == 0) "Весела Коледа!" else "Коледа – ${Occs.after(o.days)}",
                if (left.isEmpty()) "Всички ${rows.size} подаръка са купени." else "Купени са ${rows.size - left.size} от ${rows.size}. Остават: " + left.take(5).joinToString(", ") { it.p.name } + (if (left.size > 5) "…" else "."), null)
        }
        return out
    }

    fun check(ctx: Context) {
        Store.init(ctx)
        val db = Store.db
        if (!db.prefs.remind) return
        val today = LocalDate.now()
        val l = due(db, today)
        if (l.isEmpty() || !allowed(ctx)) return
        l.forEach { show(ctx, it.key.hashCode(), it.title, it.text, it.person ?: "xmas") }
        // Помни се само за бъдещите дати.
        Store.prefs { p -> p.copy(sent = (p.sent + l.associate { it.key to it.stage }).filterKeys { k -> k.substringAfterLast(':') >= today.toString() }) }
    }

    fun allowed(ctx: Context) = ctx.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

    fun show(ctx: Context, id: Int, title: String, text: String, open: String) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "Поводи", NotificationManager.IMPORTANCE_HIGH).apply { description = "Рождени и имени дни, Коледа и собствени поводи" })
        val pi = PendingIntent.getActivity(ctx, id, Intent(ctx, MainActivity::class.java).putExtra("open", open).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(ctx, CH).setSmallIcon(R.drawable.ic_notif).setColor(0xFFC8364E.toInt()).setContentTitle(title).setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text)).setContentIntent(pi).setAutoCancel(true).build()
        runCatching { nm.notify(id, n) }
    }

    fun schedule(ctx: Context) {
        Store.init(ctx)
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(ctx, 1, Intent(ctx, DailyReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        am.cancel(pi)
        var t = LocalDate.now().atTime(Store.db.prefs.hour, 0)
        if (!t.isAfter(LocalDateTime.now())) t = t.plusDays(1)
        val ms = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
    }
}

class DailyReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Remind.schedule(ctx)
        val wait = goAsync()
        Thread { try { Remind.check(ctx); Store.autoBackup(ctx) } finally { wait.finish() } }.start()
    }
}

/** След рестарт, обновяване или смяна на часа алармата се слага пак. Изпуснатото се казва веднага, ако часът е минал. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Remind.schedule(ctx)
        if (intent.action == Intent.ACTION_BOOT_COMPLETED && LocalDateTime.now().hour >= Store.db.prefs.hour) Remind.check(ctx)
    }
}
