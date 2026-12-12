package shiroikuma.shashinsoji.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Stop
import shiroikuma.shashinsoji.MainActivity
import shiroikuma.shashinsoji.R
import shiroikuma.shashinsoji.data.AppState
import shiroikuma.shashinsoji.data.Place
import shiroikuma.shashinsoji.data.Store
import shiroikuma.shashinsoji.files.Access
import shiroikuma.shashinsoji.scan.Scanner
import shiroikuma.shashinsoji.sk.SkDivider
import shiroikuma.shashinsoji.sk.SkMenu
import shiroikuma.shashinsoji.sk.SkMenuItem
import shiroikuma.shashinsoji.sk.SkPill
import shiroikuma.shashinsoji.sk.SkRole
import shiroikuma.shashinsoji.sk.SkSize
import shiroikuma.shashinsoji.sk.SkUi
import shiroikuma.shashinsoji.sk.ToggleRow
import shiroikuma.shashinsoji.sk.skCardFrame

/** The ⋮ of a screen: the quarantine and the UI page, and — where a directory is open — reading it again. */
@Composable
fun MoreMenu(onOpenUi: () -> Unit, onRescan: (() -> Unit)? = null) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconPill(Icons.Rounded.MoreVert, stringResource(R.string.menu_more), onLongClick = onOpenUi) { open = true }
        SkMenu(open, onDismiss = { open = false }) {
            if (onRescan != null) SkMenuItem(stringResource(R.string.menu_rescan), { open = false; onRescan() }, icon = Icons.Rounded.Refresh, tint = SkRole.ICON_CALL)
            SkMenuItem(stringResource(R.string.quarantine_title), { open = false; Nav.quarantine = true }, icon = Icons.Rounded.Inventory2, tint = SkRole.ICON_SHARE, opens = true)
            SkMenuItem(stringResource(R.string.sk_ui_title), { open = false; onOpenUi() }, icon = Icons.Rounded.Tune, tint = SkRole.ICON_VIEW, opens = true)
        }
    }
}

/** Where the app starts: the way to a directory, and the directories read before. */
@Composable
fun HomeScreen(onOpenUi: () -> Unit) {
    val context = LocalContext.current
    val granted = remember(MainActivity.resumes) { Access.granted() }
    val places by produceState(emptyList<Place>(), Desk.places) { value = withContext(Dispatchers.IO) { Store.of(context).places() } }
    val label = SkUi.size(SkSize.LABEL_SIZE).sp
    val note = SkUi.size(SkSize.NOTE_SIZE).sp
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.app_name)) { MoreMenu(onOpenUi) }
        SkDivider()
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text(stringResource(R.string.home_intro), color = SkUi.color(SkRole.TEXT_BODY), fontSize = label)
            Spacer(Modifier.height(14.dp))
            if (!granted) {
                Text(stringResource(R.string.home_access_note), color = SkUi.color(SkRole.TEXT_UNSET), fontSize = note)
                Spacer(Modifier.height(8.dp))
                SkPill(stringResource(R.string.home_access_grant), main = true, opens = true, icon = Icons.Rounded.Key, iconTint = SkUi.color(SkRole.ICON_BLOCK)) { Access.ask(context) }
            } else {
                SkPill(stringResource(R.string.home_choose), main = true, opens = true, icon = Icons.Rounded.FolderOpen, iconTint = SkUi.color(SkRole.ICON_VIEW)) { Nav.choosing = true }
                val run = Desk.run
                val readable = places.filter { File(it.path).isDirectory }.map { it.path }
                if (run != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.run_at, run.at, run.of, File(run.path).name), color = SkUi.color(SkRole.TEXT_BODY), fontSize = label)
                    val closer = Desk.looking
                    val progress = closer?.let { shiroikuma.shashinsoji.scan.Progress(run.path, it.first, it.second) } ?: Scanner.progress
                    Text(progress?.let { stringResource(if (closer != null && Desk.facing) R.string.scan_faces else if (closer != null) R.string.scan_closer else R.string.scan_progress, it.done, it.total) } ?: "…", color = SkUi.color(SkRole.TEXT_NOTE), fontSize = note)
                    Spacer(Modifier.height(6.dp))
                    SkPill(stringResource(R.string.scan_stop), icon = Icons.Rounded.Stop, iconTint = SkUi.color(SkRole.ICON_BLOCK)) { shiroikuma.shashinsoji.scan.ScanService.stop(context.applicationContext) }
                } else if (readable.size >= 2) {
                    Spacer(Modifier.height(8.dp))
                    SkPill(stringResource(R.string.run_all), icon = Icons.Rounded.Refresh, iconTint = SkUi.color(SkRole.ICON_CALL)) { shiroikuma.shashinsoji.scan.ScanService.startAll(context.applicationContext, readable) }
                    Text(stringResource(R.string.run_all_note), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = note, modifier = Modifier.padding(top = 2.dp))
                }
                if (places.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    SkPill(stringResource(R.string.report_title), opens = true, icon = Icons.Rounded.Assessment, iconTint = SkUi.color(SkRole.ICON_VIEW)) { Nav.report = true }
                }
            }
            Desk.trouble?.let {
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.scan_failed, it), color = SkUi.color(SkRole.TEXT_UNSET), fontSize = note)
            }
            if (places.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                Text(stringResource(R.string.home_recent), color = SkUi.color(SkRole.TEXT_HEADING), fontSize = label, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                places.forEach { place ->
                    val there = remember(place.path, MainActivity.resumes) { File(place.path).isDirectory }
                    val shape = RoundedCornerShape(SkUi.dp(SkSize.CARD_RADIUS))
                    Row(
                        Modifier.padding(vertical = 4.dp).fillMaxWidth().clip(shape).background(SkUi.color(SkRole.CARD_GROUND)).skCardFrame(shape)
                            .clickable(enabled = granted && there) { Desk.open(context, place.path) }.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Folder, null, tint = SkUi.color(SkRole.ICON_VIEW), modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(File(place.path).name, color = SkUi.color(SkRole.LIST_PRIMARY), fontSize = label, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(place.path, color = SkUi.color(SkRole.PATH_TEXT), fontSize = note, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (!there) stringResource(R.string.place_gone) else if (place.scanned == 0L) stringResource(R.string.place_unread) else stringResource(R.string.place_line, place.photos, place.bundles, Words.stamp(place.scanned)),
                                color = SkUi.color(if (there) SkRole.LIST_SECONDARY else SkRole.TEXT_UNSET), fontSize = note,
                            )
                        }
                        IconPill(Icons.Rounded.Close, stringResource(R.string.place_forget), tint = SkRole.ICON_BLOCK) {
                            Store.of(context).forgetPlace(place.path)
                            Desk.forgotten()
                        }
                    }
                }
            }
        }
    }
}

/**
 * The app's own directory chooser: it walks the storage as it lies, since the photos are read by
 * their paths. A tap enters a directory; the pill at the foot takes the one that is open.
 */
@Composable
fun DirectoryChooser(onCancel: () -> Unit, onPick: (String) -> Unit) {
    val context = LocalContext.current
    val volumes = remember { Access.volumes(context) }
    var current by remember {
        val last = File(AppState.string(AppState.LAST_PLACE))
        val camera = File(volumes.first(), "DCIM")
        mutableStateOf(if (last.path.isNotEmpty() && last.isDirectory) last else if (camera.isDirectory) camera else volumes.first())
    }
    val atTop = volumes.any { it.path == current.path }
    BackHandler(!atTop) { current.parentFile?.let { current = it } }
    val children by produceState<List<File>?>(null, current.path) {
        value = null
        value = withContext(Dispatchers.IO) { current.listFiles().orEmpty().filter { it.isDirectory && !it.name.startsWith(".") }.sortedBy { it.name.lowercase() } }
    }
    val here by produceState(-1, current.path) {
        value = -1
        value = withContext(Dispatchers.IO) { current.listFiles().orEmpty().count { it.isFile && Scanner.isPhoto(it) } }
    }
    val label = SkUi.size(SkSize.LABEL_SIZE).sp
    val note = SkUi.size(SkSize.NOTE_SIZE).sp
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.home_choose), current.path, onBack = onCancel)
        SkDivider()
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            if (!atTop) item(key = "..") {
                ChooserRow(Icons.Rounded.ArrowUpward, SkRole.ICON_CALL, stringResource(R.string.chooser_up), null) { current.parentFile?.let { current = it } }
            } else if (volumes.size > 1) items(volumes.filter { it.path != current.path }, key = { "volume:" + it.path }) { volume ->
                ChooserRow(Icons.Rounded.SdStorage, SkRole.ICON_SHARE, stringResource(R.string.chooser_volume, volume.name), null) { current = volume }
            }
            val list = children
            if (list != null && list.isEmpty()) item(key = "empty") {
                Text(stringResource(R.string.chooser_empty), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = note, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
            }
            items(list.orEmpty(), key = { it.path }) { dir ->
                val count by produceState(-1, dir.path) { value = withContext(Dispatchers.IO) { dir.listFiles().orEmpty().count { it.isFile && Scanner.isPhoto(it) } } }
                ChooserRow(Icons.Rounded.Folder, SkRole.ICON_VIEW, dir.name, if (count > 0) pluralStringResource(R.plurals.chooser_photos, count, count) else null) { current = dir }
            }
        }
        SkDivider()
        ToggleRow(stringResource(R.string.set_below), AppState.bool(AppState.SUBDIRECTORIES, false), level = 0, icon = Icons.Rounded.AccountTree, tint = SkRole.ICON_VIEW) { AppState.set(AppState.SUBDIRECTORIES, it) }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (here >= 0) pluralStringResource(R.plurals.chooser_photos, here, here) else "…", color = SkUi.color(SkRole.TEXT_NOTE), fontSize = label, modifier = Modifier.weight(1f))
            SkPill(stringResource(R.string.chooser_use), main = true, icon = Icons.Rounded.FolderOpen) {
                AppState.set(AppState.LAST_PLACE, current.path)
                onPick(current.path)
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End) {
            val added = stringResource(R.string.chooser_added)
            SkPill(stringResource(R.string.chooser_add), icon = Icons.AutoMirrored.Rounded.PlaylistAdd, iconTint = SkUi.color(SkRole.ICON_CALL)) {
                AppState.set(AppState.LAST_PLACE, current.path)
                Store.of(context).addPlace(current.path)
                Desk.forgotten()
                shiroikuma.shashinsoji.sk.SkToast.show(added)
            }
        }
    }
}

@Composable
private fun ChooserRow(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: SkRole, name: String, note: String?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = SkUi.color(tint), modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(name, color = SkUi.color(SkRole.LIST_PRIMARY), fontSize = SkUi.size(SkSize.LABEL_SIZE).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (note != null) Text(note, color = SkUi.color(SkRole.LIST_SECONDARY), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp)
        }
        Text("›", color = SkUi.color(SkRole.LIST_PRIMARY), fontSize = SkUi.size(SkSize.LABEL_SIZE).sp)
    }
}
