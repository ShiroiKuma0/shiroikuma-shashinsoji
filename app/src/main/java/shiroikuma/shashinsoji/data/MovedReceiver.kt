package shiroikuma.shashinsoji.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import shiroikuma.shashinsoji.diag.Diag

/**
 * Another app — 白い熊 百万瞬間 — says that it moved or renamed photos: the action [ACTION] with
 * the extras "from" and "to", two lists of absolute paths of the same length. The rows of those
 * photos follow them ([Store.move]); a path the app does not know is passed over. Nothing is
 * created, nothing is marked as gone through, nothing is sent back. A false notice can do no more
 * than a move of the files would, which the app recognises by itself too.
 */
class MovedReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION = "shiroikuma.shashinsoji.action.MOVED"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val from = intent.getStringArrayExtra("from") ?: return
        val to = intent.getStringArrayExtra("to") ?: return
        if (from.size != to.size) return
        val moves = from.indices.mapNotNull { i -> if (from[i].startsWith("/") && to[i].startsWith("/")) from[i] to to[i] else null }
        if (moves.isEmpty()) return
        val app = context.applicationContext
        val pending = goAsync()
        Thread {
            try {
                val moved = Store.of(app).move(moves)
                Diag.work(app, "moved by another app: $moved of ${moves.size} rows follow their photos")
            } catch (e: Exception) {
                Diag.work(app, "moved by another app: failed, ${e.javaClass.simpleName}: ${e.message}")
            } finally {
                pending.finish()
            }
        }.start()
    }
}
