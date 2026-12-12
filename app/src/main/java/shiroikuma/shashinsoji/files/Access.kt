package shiroikuma.shashinsoji.files

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import java.io.File

/** The right to read and move the photos where they lie: the system's "all files access". */
object Access {
    fun granted(): Boolean = Environment.isExternalStorageManager()

    /** Opens the system's page where the right is given to this app. */
    fun ask(context: Context) {
        val own = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(own) }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    /** The storages photos can lie on: the phone's own first, then every card. */
    fun volumes(context: Context): List<File> {
        val own = Environment.getExternalStorageDirectory()
        val others = context.getExternalFilesDirs(null).filterNotNull().mapNotNull { volumeOf(it) }.filter { it != own }
        return (listOf(own) + others).distinct()
    }

    /** The storage [file] lies on: "/storage/emulated/0", or "/storage/<card>". */
    fun volumeOf(file: File): File? {
        val own = Environment.getExternalStorageDirectory()
        if (file.path == own.path || file.path.startsWith(own.path + "/")) return own
        val parts = file.path.split('/')
        return if (parts.size >= 3 && parts[1] == "storage") File("/storage/" + parts[2]) else null
    }
}
