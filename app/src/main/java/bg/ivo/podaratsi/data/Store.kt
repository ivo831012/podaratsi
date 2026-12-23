package bg.ivo.podaratsi.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.documentfile.provider.DocumentFile
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Данните: един JSON файл и папка със снимки, само на телефона. */
object Store {
    var db by mutableStateOf(Db())
        private set
    /** Казва се веднъж: например че файлът е бил повреден и е върнато копието. */
    var notice by mutableStateOf("")
    private lateinit var dir: File
    val ready get() = ::dir.isInitialized
    private val file get() = File(dir, "podaratsi.json")
    private val bak get() = File(dir, "podaratsi.bak.json")
    val photos: File get() = File(dir, "photos").apply { mkdirs() }
    /** Първо пускане на тази версия – може да има данни от старата. */
    val fresh get() = !file.exists() && !bak.exists()

    fun init(ctx: Context) { if (!ready) open(ctx.filesDir) }

    @Synchronized
    fun open(d: File) {
        dir = d
        if (fresh) { db = Db(); return }
        read(file)?.let { db = it; if (!bak.exists() || System.currentTimeMillis() - bak.lastModified() > 20 * 3600_000L) runCatching { file.copyTo(bak, true) }; return }
        // Повреденият файл се пази отделно и се връща последното добро копие.
        if (file.exists()) runCatching { file.copyTo(File(dir, "povreden-${System.currentTimeMillis()}.json"), true) }
        val old = read(bak)
        db = old ?: Db()
        notice = if (old != null) "Файлът с данните беше повреден. Върнах последното добро копие – провери последните си промени."
            else "Файлът с данните е повреден и не се отваря. Запазих го на телефона. Ако имаш архив, върни го от Настройки."
        write()
    }

    private fun read(f: File) = if (!f.exists()) null else runCatching { dbOf(f.readText()) }.getOrNull()

    @Synchronized
    fun set(n: Db) { db = n; write() }
    fun update(f: (Db) -> Db) = set(f(db))
    fun prefs(f: (Prefs) -> Prefs) = update { it.copy(prefs = f(it.prefs)) }

    private fun write() {
        val tmp = File(dir, "podaratsi.json.tmp")
        java.io.FileOutputStream(tmp).use { it.write(db.json().toByteArray()); it.flush(); it.fd.sync() }
        tmp.renameTo(file)
    }

    /** Данните от версия 1.0.2 (localStorage на страницата). Връща колко души са прехвърлени. */
    fun migrate(raw: String?): Int {
        val old = raw?.takeIf { it.isNotBlank() }?.let { runCatching { dbOf(it) }.getOrNull() }
        set(old ?: Db())
        return old?.people?.size ?: 0
    }

    // ---------- снимки ----------

    fun photo(name: String) = File(photos, name)

    /** Чете снимка завъртяна правилно и намалена до [max] пиксела. */
    fun decode(open: () -> InputStream?, max: Int): Bitmap? = runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open()?.use { BitmapFactory.decodeStream(it, null, o) }
        if (o.outWidth <= 0) return null
        var s = 1; while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= max) s *= 2
        val raw = open()?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s }) } ?: return null
        val exif = runCatching { open()?.use { ExifInterface(it) } }.getOrNull()
        val deg = exif?.rotationDegrees ?: 0; val flip = exif?.isFlipped ?: false
        val k = minOf(1f, max / maxOf(raw.width, raw.height).toFloat())
        if (k == 1f && deg == 0 && !flip) raw
        else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postScale(if (flip) -k else k, k); postRotate(deg.toFloat()) }, true)
    }.getOrNull()

    fun decode(ctx: Context, u: Uri, max: Int) = decode({ ctx.contentResolver.openInputStream(u) }, max)
    fun decode(b: ByteArray, max: Int) = decode({ ByteArrayInputStream(b) }, max)

    /** Записва снимката и връща името ѝ. */
    fun savePhoto(b: Bitmap): String {
        val name = uid() + ".jpg"
        // Прозрачните картинки от магазини стават на бял, а не на черен фон.
        val flat = if (b.hasAlpha()) Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888).also { android.graphics.Canvas(it).apply { drawColor(-1); drawBitmap(b, 0f, 0f, null) } } else b
        photo(name).outputStream().use { flat.compress(Bitmap.CompressFormat.JPEG, 86, it) }
        return name
    }

    /** Маха снимките, които никой вече не ползва (по-стари от ден, за да може „Отмени“ да ги върне). */
    fun clean() = runCatching {
        val used = db.people.flatMap { p -> p.ideas.map { it.photo } + p.photo }.toSet()
        photos.listFiles()?.filter { it.name !in used && System.currentTimeMillis() - it.lastModified() > 24 * 3600_000L }?.forEach { it.delete() }
    }

    // ---------- архив ----------

    fun backupName() = "podaratsi-${LocalDate.now()}.zip"

    fun backup(out: OutputStream) {
        ZipOutputStream(out.buffered()).use { z ->
            z.putNextEntry(ZipEntry("podaratsi.json")); z.write(db.copy(prefs = db.prefs.copy(backupDir = "", backupLast = "")).json().toByteArray()); z.closeEntry()
            db.people.flatMap { p -> p.ideas.map { it.photo } + p.photo }.filter { it.isNotEmpty() }.distinct().map { photo(it) }.filter { it.exists() }.forEach { f ->
                z.putNextEntry(ZipEntry("photos/" + f.name)); f.inputStream().use { it.copyTo(z) }; z.closeEntry()
            }
        }
    }

    /** Нов архив (.zip) или стар (.json). Сегашните данни се сменят само ако архивът е цял. */
    fun restore(open: () -> InputStream?): Boolean {
        val bytes = open()?.use { s -> ByteArray(2).also { s.read(it) } } ?: return false
        var json: String? = null
        val tmp = File(dir, "restore").apply { deleteRecursively(); mkdirs() }
        try {
            if (bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
                ZipInputStream((open() ?: return false).buffered()).use { z ->
                    while (true) {
                        val e = z.nextEntry ?: break
                        val n = e.name.replace('\\', '/')
                        if (n == "podaratsi.json") json = z.readBytes().toString(Charsets.UTF_8)
                        else if (n.startsWith("photos/") && !e.isDirectory) File(tmp, File(n).name).outputStream().use { z.copyTo(it) }
                    }
                }
            } else json = open()?.use { it.readBytes().toString(Charsets.UTF_8) }
            val d = json?.let { runCatching { dbOf(it) }.getOrNull() } ?: return false
            tmp.listFiles()?.forEach { it.copyTo(photo(it.name), true).setLastModified(System.currentTimeMillis()) }
            val p = db.prefs
            set(d.copy(prefs = d.prefs.copy(theme = p.theme, backupDir = p.backupDir, backupLast = p.backupLast, askedNotif = p.askedNotif)))
            return true
        } finally { tmp.deleteRecursively() }
    }

    /** Седмичен архив в избраната папка; пази последните 4. */
    fun autoBackup(ctx: Context, force: Boolean = false): Boolean {
        val p = db.prefs
        if (p.backupDir.isEmpty() || db.people.isEmpty()) return false
        val last = runCatching { LocalDate.parse(p.backupLast) }.getOrNull()
        if (!force && last != null && last.plusDays(7).isAfter(LocalDate.now())) return false
        return runCatching {
            val d = DocumentFile.fromTreeUri(ctx, Uri.parse(p.backupDir)) ?: return false
            val f = d.createFile("application/zip", backupName().removeSuffix(".zip")) ?: return false
            (ctx.contentResolver.openOutputStream(f.uri) ?: return false).use { backup(it) }
            d.listFiles().filter { it.name?.startsWith("podaratsi-") == true }.sortedByDescending { it.lastModified() }.drop(4).forEach { it.delete() }
            prefs { it.copy(backupLast = LocalDate.now().toString()) }
            true
        }.getOrDefault(false)
    }
}
