package shiroikuma.shashinsoji.files

import android.content.Context
import android.media.MediaScannerConnection
import java.io.File
import shiroikuma.shashinsoji.data.Held
import shiroikuma.shashinsoji.data.Store
import shiroikuma.shashinsoji.diag.Diag

/**
 * Where photos go when they are cleaned away: a hidden directory at the top of their own storage,
 * which no gallery shows. Nothing is removed for good until the quarantine is purged, and until
 * then every photo can be brought back to where it lay. A list of what is held, with where each
 * photo came from, lies beside the photos as "manifest.tsv", so that they can be found without the app.
 */
object Quarantine {
    const val DIRECTORY = ".shashinsoji-quarantine"

    fun directoryOn(volume: File): File = File(volume, DIRECTORY)

    class Moved(val count: Int, val bytes: Long, val failed: Int)

    /** Moves [paths] into the quarantine of their storage, as one batch. */
    fun move(context: Context, paths: List<String>): Moved {
        val store = Store.of(context)
        val batch = System.currentTimeMillis()
        var count = 0
        var bytes = 0L
        var failed = 0
        val gone = ArrayList<String>()
        paths.forEachIndexed { i, path ->
            val file = File(path)
            val volume = Access.volumeOf(file)
            val size = file.length()
            val target = volume?.let { v ->
                val dir = directoryOn(v).apply { mkdirs() }
                File(dir, ".nomedia").let { if (!it.exists()) runCatching { it.createNewFile() } }
                File(dir, "${batch}_${i.toString().padStart(4, '0')}_${file.name}")
            }
            if (target != null && file.exists() && carry(file, target)) {
                store.hold(target.path, path, size, batch, batch)
                count++; bytes += size; gone += path
            } else failed++
        }
        store.forget(gone)
        writeManifests(context)
        tellSystem(context, gone)
        Diag.work(context, "quarantine: $count photos moved, $bytes bytes, $failed failed")
        return Moved(count, bytes, failed)
    }

    /** Brings [held] back to where each lay; a photo whose place is taken meanwhile gets a name beside it. */
    fun restore(context: Context, held: List<Held>): Int {
        val store = Store.of(context)
        val back = ArrayList<Long>()
        val paths = ArrayList<String>()
        held.forEach { h ->
            val from = File(h.stored)
            var to = File(h.original)
            to.parentFile?.mkdirs()
            var n = 1
            while (to.exists()) { to = File(File(h.original).parentFile, File(h.original).nameWithoutExtension + " ($n)." + File(h.original).extension); n++ }
            if (from.exists() && carry(from, to)) { back += h.id; paths += to.path; store.tally(store.owner(h.original), -1, -h.bytes, 0) }
        }
        store.release(back)
        writeManifests(context)
        tellSystem(context, paths)
        Diag.work(context, "quarantine: ${back.size} of ${held.size} photos brought back")
        return back.size
    }

    /** Removes [held] for good. A photo that is already gone counts as removed. */
    fun purge(context: Context, held: List<Held>): Int {
        val store = Store.of(context)
        val gone = held.filter { h -> File(h.stored).let { !it.exists() || it.delete() } }
        store.release(gone.map { it.id })
        store.tally(Store.PURGED, gone.size, gone.sumOf { it.bytes }, 0)
        writeManifests(context)
        Diag.work(context, "quarantine: ${gone.size} of ${held.size} photos purged")
        return gone.size
    }

    private fun carry(from: File, to: File): Boolean {
        if (from.renameTo(to)) return true
        // Across storages a file cannot be renamed; it is copied, and the original goes only once the copy is whole.
        return runCatching {
            from.inputStream().use { input -> to.outputStream().use { input.copyTo(it) } }
            if (to.length() == from.length()) { to.setLastModified(from.lastModified()); from.delete() } else { to.delete(); false }
        }.getOrElse { to.delete(); false }
    }

    private fun writeManifests(context: Context) {
        val held = Store.of(context).held()
        val dirs = (Access.volumes(context).map(::directoryOn).filter { it.isDirectory } + held.mapNotNull { File(it.stored).parentFile }).distinctBy { it.path }
        dirs.forEach { dir ->
            val lines = held.filter { File(it.stored).parentFile?.path == dir.path }.joinToString("") { "${File(it.stored).name}\t${it.original}\t${it.bytes}\t${it.moved}\n" }
            runCatching { File(dir, "manifest.tsv").writeText("stored\toriginal\tbytes\tmoved\n$lines") }
        }
    }

    /** The system's own index of photos learns that these files came or went, so that galleries follow. */
    private fun tellSystem(context: Context, paths: List<String>) {
        if (paths.isNotEmpty()) runCatching { MediaScannerConnection.scanFile(context.applicationContext, paths.toTypedArray(), null, null) }
    }
}
