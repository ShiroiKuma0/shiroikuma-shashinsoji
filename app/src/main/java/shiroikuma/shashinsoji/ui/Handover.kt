package shiroikuma.shashinsoji.ui

import android.app.Activity
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import shiroikuma.shashinsoji.R
import shiroikuma.shashinsoji.files.Access
import shiroikuma.shashinsoji.sk.SkToast
import java.io.File

/**
 * A directory handed over by another app — 白い熊 百万瞬間's gallery —: it is opened like one chosen
 * here, read, and shown at its bundles. Being asked only opens a reading; nothing is moved without
 * the hand. Back from those bundles leaves the window, and so leads to where the request came from.
 */
object Handover {
    const val ACTION = "shiroikuma.shashinsoji.action.OPEN_DIRECTORY"

    /** The directory, as an absolute path. */
    const val PATH = "path"

    /** Whether the directories below it are read too, for this reading only; without it the app's own setting decides. */
    const val DEEP = "deep"

    /** One photo in it, as an absolute path: its bundle is opened once the directory is read. */
    const val PHOTO = "photo"

    private class Asked(val path: String, val deep: Boolean?, val photo: String?)

    /** What was asked for while the right to all files was missing: it is taken up when the right is there. */
    private var waiting: Asked? = null

    /** The directory that was handed over and is open, and the window it was handed to. */
    var directory: String? = null
        private set
    private var window = 0

    /** The photo whose bundle is to be opened when the reading is done. */
    var photo by mutableStateOf<String?>(null)

    /** Whether [activity] shows a directory that was handed to it: Back from its bundles then leaves the window. */
    fun guest(activity: Activity?): Boolean = activity != null && directory != null && directory == Desk.directory && window == System.identityHashCode(activity)

    fun left() { directory = null; photo = null }

    /** Takes what [intent] asks for, if it asks for a directory. */
    fun take(activity: Activity, intent: Intent?) {
        if (intent?.action != ACTION) return
        val path = intent.getStringExtra(PATH) ?: return
        waiting = Asked(path, if (intent.hasExtra(DEEP)) intent.getBooleanExtra(DEEP, false) else null, intent.getStringExtra(PHOTO))
        resume(activity)
    }

    /** Opens what is waiting, as soon as the photos can be read. */
    fun resume(activity: Activity) {
        val asked = waiting ?: return
        if (!Access.granted()) return
        waiting = null
        val dir = sound(asked.path)
        if (dir == null) { SkToast.show(activity.getString(R.string.handover_no_directory), long = true); return }
        Nav.choosing = false; Nav.quarantine = false; Nav.report = false; Nav.review = false
        Nav.bundle = null; Nav.viewer = null; Nav.compare = null; Nav.split = null; Nav.merge = null; Nav.peek = null
        directory = dir.path
        window = System.identityHashCode(activity)
        photo = asked.photo?.let { runCatching { File(it).canonicalPath }.getOrNull() }
        Desk.open(activity, dir.path, asked.deep)
    }

    /** [path] as a directory that can be read: one that is there, on a storage, and neither hidden nor in a hidden one — the quarantine is. */
    private fun sound(path: String): File? {
        val dir = runCatching { File(path).canonicalFile }.getOrNull() ?: return null
        val volume = Access.volumeOf(dir) ?: return null
        if (!dir.isDirectory) return null
        if (dir.path.removePrefix(volume.path).split('/').any { it.startsWith(".") }) return null
        return dir
    }
}
