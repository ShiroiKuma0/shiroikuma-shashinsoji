package shiroikuma.shashinsoji.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import shiroikuma.shashinsoji.R
import shiroikuma.shashinsoji.data.Held
import shiroikuma.shashinsoji.data.Store
import shiroikuma.shashinsoji.files.Quarantine
import shiroikuma.shashinsoji.sk.SkBackup
import shiroikuma.shashinsoji.sk.SkDialog
import shiroikuma.shashinsoji.sk.SkDivider
import shiroikuma.shashinsoji.sk.SkPill
import shiroikuma.shashinsoji.sk.SkRole
import shiroikuma.shashinsoji.sk.SkSize
import shiroikuma.shashinsoji.sk.SkToast
import shiroikuma.shashinsoji.sk.SkUi

/**
 * What was cleaned away and is not yet gone: every cleaning as one batch, with where its photos
 * lay. A batch, or everything, is brought back or purged; only purging removes a photo for good.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuarantineScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext
    val scope = rememberCoroutineScope()
    var held by remember { mutableStateOf<List<Held>?>(null) }
    var purging by remember { mutableStateOf<List<Held>?>(null) }
    var working by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { held = withContext(Dispatchers.IO) { Store.of(app).held() } }
    val all = held.orEmpty()
    val note = SkUi.size(SkSize.NOTE_SIZE).sp
    val label = SkUi.size(SkSize.LABEL_SIZE).sp

    /**
     * Brings [which] back or purges it. It leaves the list at once, before the files are touched;
     * what the store holds when the work is done is what the list shows then, so that a photo
     * that could not be moved or removed is in it again.
     */
    fun act(which: List<Held>, toast: Int, work: (List<Held>) -> Int) {
        if (working) return
        working = true
        val going = which.mapTo(HashSet()) { it.id }
        held = held?.filter { it.id !in going }
        scope.launch {
            val (done, left) = withContext(Dispatchers.IO) {
                val done = runCatching { work(which) }.getOrDefault(0)
                done to Store.of(app).held()
            }
            held = left
            working = false
            SkToast.show(context.resources.getQuantityString(toast, done, done))
        }
    }
    fun restore(which: List<Held>) = act(which, R.plurals.toast_restored) { Quarantine.restore(app, it) }

    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.quarantine_title), if (held == null) "…" else pluralStringResource(R.plurals.quarantine_summary, all.size, all.size, SkBackup.humanSize(all.sumOf { it.bytes })), onBack = onBack)
        SkDivider()
        Text(stringResource(R.string.quarantine_intro), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = note, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
        if (held != null && all.isEmpty()) {
            Text(stringResource(R.string.quarantine_empty), color = SkUi.color(SkRole.TEXT_BODY), fontSize = label, modifier = Modifier.padding(14.dp))
            return@Column
        }
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SkPill(stringResource(R.string.quarantine_restore_all), main = true, icon = Icons.Rounded.SettingsBackupRestore, iconTint = SkUi.color(SkRole.ICON_CALL), enabled = !working && all.isNotEmpty(), onLongClick = hint(stringResource(R.string.quarantine_restore_all), stringResource(R.string.help_restore_all))) { restore(all) }
            SkPill(stringResource(R.string.quarantine_purge_all), destructive = true, icon = Icons.Rounded.DeleteForever, enabled = !working && all.isNotEmpty(), onLongClick = hint(stringResource(R.string.quarantine_purge_all), stringResource(R.string.help_purge_all))) { purging = all }
        }
        val batches = all.groupBy { it.batch }.toList()
        val thumb = with(LocalDensity.current) { 64.dp.roundToPx() }
        LazyColumn(Modifier.fillMaxSize()) {
            items(batches, key = { it.first }) { (batch, photos) ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                    SkDivider(Modifier.padding(bottom = 6.dp))
                    Text(Words.stamp(batch) + "  ·  " + pluralStringResource(R.plurals.quarantine_summary, photos.size, photos.size, SkBackup.humanSize(photos.sumOf { it.bytes })), color = SkUi.color(SkRole.LIST_PRIMARY), fontSize = label, fontWeight = FontWeight.Bold)
                    photos.mapNotNull { File(it.original).parent }.distinct().forEach { Text(stringResource(R.string.quarantine_from, it), color = SkUi.color(SkRole.PATH_TEXT), fontSize = note) }
                    Row(Modifier.padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        photos.take(5).forEach { PhotoImage(it.stored, thumb, Modifier.size(64.dp).clip(RoundedCornerShape(6.dp))) }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SkPill(stringResource(R.string.quarantine_restore), icon = Icons.Rounded.SettingsBackupRestore, iconTint = SkUi.color(SkRole.ICON_CALL), enabled = !working, onLongClick = hint(stringResource(R.string.quarantine_restore), stringResource(R.string.help_restore))) { restore(photos) }
                        SkPill(stringResource(R.string.quarantine_purge), destructive = true, icon = Icons.Rounded.DeleteForever, enabled = !working, onLongClick = hint(stringResource(R.string.quarantine_purge), stringResource(R.string.help_purge))) { purging = photos }
                    }
                }
            }
        }
    }

    purging?.let { doomed ->
        SkDialog(
            onDismiss = { purging = null },
            title = pluralStringResource(R.plurals.dialog_purge_title, doomed.size, doomed.size),
            icon = Icons.Rounded.DeleteForever, iconTint = SkUi.color(SkRole.PILL_DESTRUCTIVE), warns = true,
            buttons = {
                SkPill(stringResource(R.string.sk_cancel)) { purging = null }
                SkPill(stringResource(R.string.quarantine_purge), main = true, destructive = true) {
                    purging = null
                    act(doomed, R.plurals.toast_purged) { Quarantine.purge(app, it) }
                }
            },
        ) { Text(pluralStringResource(R.plurals.dialog_purge_text, doomed.size, doomed.size, SkBackup.humanSize(doomed.sumOf { it.bytes }))) }
    }
}
