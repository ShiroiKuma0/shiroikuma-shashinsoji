package shiroikuma.shashinsoji.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.pluralStringResource
import kotlinx.coroutines.launch
import shiroikuma.shashinsoji.data.AppState
import shiroikuma.shashinsoji.sk.SkDialog
import shiroikuma.shashinsoji.sk.m3.Slider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import shiroikuma.shashinsoji.R
import shiroikuma.shashinsoji.scan.ScanService
import shiroikuma.shashinsoji.scan.Scanner
import shiroikuma.shashinsoji.sk.SkBackup
import shiroikuma.shashinsoji.sk.SkDivider
import shiroikuma.shashinsoji.sk.SkPill
import shiroikuma.shashinsoji.sk.SkRole
import shiroikuma.shashinsoji.sk.SkSize
import shiroikuma.shashinsoji.sk.SkUi
import shiroikuma.shashinsoji.sk.skPillFrame
import shiroikuma.shashinsoji.sk.skPillShape

/** The name the bundles screen keeps its filters under. */
private const val SCREEN = "bundles"

/** The bundles of the open directory: one cover each, the one with most to gain first. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun BundlesScreen(onOpenUi: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val directory = Desk.directory ?: return
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var rowBottom by remember { mutableFloatStateOf(0f) }
    var tuning by remember { mutableStateOf(false) }
    var forgetting by remember { mutableStateOf(false) }
    // The groups that are folded, by their names.
    val folded = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }
    val scope = rememberCoroutineScope()
    // A bundle with nothing proposed to be cleaned away is not work to be done.
    val open = Desk.bundles.filter { it.doomed.isNotEmpty() }
    // The search runs off the main thread, a moment after the last letter typed.
    val hits by androidx.compose.runtime.produceState<Set<String>?>(null, query, Desk.bundles, Desk.tagRound) {
        if (query.isBlank()) { value = null; return@produceState }
        kotlinx.coroutines.delay(200)
        value = Finding.find(context, directory, Desk.bundles, query)
    }
    val searched = hits?.let { h -> open.filter { it.key in h } } ?: open
    val shown = when (filter) { 1 -> searched.filter { it.verdict.nearTie }; 2 -> searched.filter { !it.verdict.nearTie }; else -> searched }
    val note = SkUi.size(SkSize.NOTE_SIZE).sp
    val label = SkUi.size(SkSize.LABEL_SIZE).sp
    Column(Modifier.fillMaxSize()) {
        TopBar(
            File(directory).name,
            if (Desk.scanning) directory else stringResource(R.string.bundles_summary, open.size, open.sumOf { it.doomed.size }, SkBackup.humanSize(open.sumOf { it.gain })),
            onBack = onBack,
        ) {
            if (!Desk.scanning) IconPill(Icons.Rounded.Tune, stringResource(R.string.set_strictness), help = stringResource(R.string.help_strictness), onOpenUi = onOpenUi) { tuning = true }
            MoreMenu(onOpenUi) { close ->
                // What was gone through: proposed again while this directory is open, or forgotten for good.
                if (!Desk.scanning && (Desk.goneThrough > 0 || Desk.again)) {
                    shiroikuma.shashinsoji.sk.SkMenuToggle(stringResource(R.string.again_show), Desk.again, { on -> close(); scope.launch { Desk.showAgain(context.applicationContext, on) } }, icon = Icons.Rounded.History, tint = SkRole.ICON_CALL)
                    if (Desk.goneThrough > 0) shiroikuma.shashinsoji.sk.SkMenuItem(stringResource(R.string.unsettle), { close(); forgetting = true }, icon = Icons.Rounded.RestartAlt, tint = SkRole.ICON_BLOCK)
                }
            }
        }
        SkDivider()
        if (Desk.scanning) {
            val closer = Desk.looking
            val progress = closer?.let { shiroikuma.shashinsoji.scan.Progress(directory, it.first, it.second) } ?: Scanner.progress
            Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.scan_working), color = SkUi.color(SkRole.TEXT_BODY), fontSize = label)
                Spacer(Modifier.height(12.dp))
                val shape = RoundedCornerShape(50)
                Box(Modifier.fillMaxWidth().height(14.dp).clip(shape).skPillFrame(false, SkUi.color(SkRole.PROGRESS), shape)) {
                    val share = if (progress == null || progress.total == 0) 0f else progress.done.toFloat() / progress.total
                    Box(Modifier.fillMaxWidth(share).height(14.dp).background(SkUi.color(SkRole.PROGRESS)))
                }
                Spacer(Modifier.height(8.dp))
                Text(progress?.let { stringResource(if (closer != null && Desk.facing) R.string.scan_faces else if (closer != null) R.string.scan_closer else if (it.tagging) R.string.scan_tags else R.string.scan_progress, it.done, it.total) } ?: "…", color = SkUi.color(SkRole.TEXT_NOTE), fontSize = note)
                Spacer(Modifier.height(18.dp))
                SkPill(stringResource(R.string.scan_stop), icon = Icons.Rounded.Stop, iconTint = SkUi.color(SkRole.ICON_BLOCK), onLongClick = hint(stringResource(R.string.scan_stop), stringResource(R.string.help_stop))) { ScanService.stop(context.applicationContext) }
            }
            return@Column
        }
        val found = Desk.found
        val order = AppState.int(AppState.ORDER)
        val groups = AppState.int(AppState.GROUPS)
        // The filters, in the one look of the theme: states, groups, order.
        val base = SkUi.color(SkRole.FILTER_BASE)
        val blue = SkUi.color(SkRole.FILTER_GROUPS)
        val ties = searched.count { it.verdict.nearTie }
        val stateChips = listOf(
            FChip("state:all", stringResource(R.string.filter_all), Icons.Rounded.Apps, base, filter == 0, searched.size, stringResource(R.string.help_filter_all), tap = { filter = 0 }),
            FChip("state:ties", stringResource(R.string.filter_ties), Icons.Rounded.Circle, SkUi.color(SkRole.MARK_TIE), filter == 1, ties, stringResource(R.string.help_filter_ties), tap = { filter = if (filter == 1) 0 else 1 }, off = { filter = 0 }),
            FChip("state:sure", stringResource(R.string.filter_sure), Icons.Rounded.Circle, SkUi.color(SkRole.MARK_SURE), filter == 2, searched.size - ties, stringResource(R.string.help_filter_sure), tap = { filter = if (filter == 2) 0 else 2 }, off = { filter = 0 }),
        )
        val groupNames = listOf(R.string.groups_none, R.string.groups_year, R.string.groups_month, R.string.groups_day)
        val groupHelps = listOf(R.string.help_groups_none, R.string.help_groups_year, R.string.help_groups_month, R.string.help_groups_day)
        val groupChips = groupNames.indices.map { at ->
            FChip("groups:$at", stringResource(groupNames[at]), Icons.Rounded.CalendarMonth, blue, groups == at, help = stringResource(groupHelps[at]),
                tap = { folded.clear(); AppState.set(AppState.GROUPS, at) }, off = { folded.clear(); AppState.set(AppState.GROUPS, 0) })
        }
        val orderNames = listOf(R.string.order_gain, R.string.order_oldest, R.string.order_newest)
        val orderHelps = listOf(R.string.help_order_gain, R.string.help_order_oldest, R.string.help_order_newest)
        val orderChips = orderNames.indices.map { at ->
            FChip("order:$at", stringResource(orderNames[at]), Icons.AutoMirrored.Rounded.Sort, base, order == at, help = stringResource(orderHelps[at]),
                tap = { AppState.set(AppState.ORDER, at) }, off = { AppState.set(AppState.ORDER, 0) })
        }
        val tokens = listOfNotNull(stateChips.drop(1).firstOrNull { it.on }, groupChips.drop(1).firstOrNull { it.on }, orderChips.drop(1).firstOrNull { it.on })
        val clearFilters = { filter = 0; folded.clear(); AppState.set(AppState.GROUPS, 0); AppState.set(AppState.ORDER, 0) }
        FilterTop(
            SCREEN, query, { query = it }, stringResource(R.string.filter_search_hint), stringResource(R.string.help_filter_search),
            found = shown.size, total = open.size, onClearAll = { query = ""; clearFilters() },
            states = stateChips.drop(1), onState = { k -> filter = when (k) { "state:ties" -> 1; "state:sure" -> 2; else -> 0 } },
            tokens = tokens, chips = stateChips + groupChips + orderChips, onOpenUi = onOpenUi, rowBottom = { rowBottom = it },
        )
        // The photos measured before the search existed are read for it while the bundles are worked on.
        Desk.searchReading?.let { (done, total) ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.search_reading, done, total), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = note, modifier = Modifier.weight(1f))
                SkPill(stringResource(R.string.scan_stop), icon = Icons.Rounded.Stop, iconTint = SkUi.color(SkRole.ICON_BLOCK), onLongClick = hint(stringResource(R.string.scan_stop), stringResource(R.string.help_stop_search))) { ScanService.stop(context.applicationContext) }
            }
        }
        val gap = SkUi.dp(SkSize.THUMB_GAP) + 6.dp
        val full: (androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope) -> androidx.compose.foundation.lazy.grid.GridItemSpan = { androidx.compose.foundation.lazy.grid.GridItemSpan(it.maxLineSpan) }
        LazyVerticalGrid(
            GridCells.Adaptive(SkUi.dp(SkSize.COVER_WIDTH)), Modifier.fillMaxSize().padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            // The fold-under scrolls away with the list; the search and the row stay.
            if (filtersOpen(SCREEN)) item(span = full, key = "filters") {
                FoldUnder(SCREEN, listOf(
                    FGroup("state", stringResource(R.string.filter_state), Icons.Rounded.Apps, base, stateChips, stringResource(R.string.help_filter_group_state), firstFixed = true),
                    FGroup("groups", stringResource(R.string.groups_label), Icons.Rounded.CalendarMonth, blue, groupChips, stringResource(R.string.help_filter_group_groups)),
                    FGroup("order", stringResource(R.string.filter_sort), Icons.AutoMirrored.Rounded.Sort, base, orderChips, stringResource(R.string.help_filter_group_order), lastFixed = true),
                ), rowBottom, clearFilters, onOpenUi)
            }
            // The two ways on keep a line of their own: through all proposals, and into the quarantine.
            item(span = full, key = "ways") {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                    val review = stringResource(R.string.review_open)
                    val reviewHelp = stringResource(R.string.help_review)
                    SkPill(stringResource(R.string.review_go), main = true, icon = Icons.Rounded.Checklist, enabled = open.isNotEmpty(), onLongClick = { Hint.show(review, reviewHelp, onOpenUi) }) { Nav.review = true }
                    val quarantine = stringResource(R.string.quarantine_title)
                    val quarantineHelp = stringResource(R.string.help_quarantine)
                    SkPill(quarantine, destructive = true, icon = Icons.Rounded.Inventory2, onLongClick = { Hint.show(quarantine, quarantineHelp, onOpenUi) }) { Nav.quarantine = true }
                }
            }
            if (found != null) item(span = full, key = "facts") {
                Text(stringResource(R.string.bundles_facts, found.shots.size, found.moving, found.videos, found.unreadable), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = note, modifier = Modifier.padding(horizontal = 4.dp).padding(bottom = 6.dp))
            }
            if (Desk.again) item(span = full, key = "again") {
                Text(stringResource(R.string.again_note), color = SkUi.color(SkRole.MARK_TIE), fontSize = note, modifier = Modifier.padding(horizontal = 4.dp).padding(bottom = 6.dp))
            }
            if (shiroikuma.shashinsoji.scan.Looker.failed) item(span = full, key = "nomodel") {
                Text(stringResource(R.string.bundles_no_model), color = SkUi.color(SkRole.MARK_TIE), fontSize = note, modifier = Modifier.padding(horizontal = 4.dp).padding(bottom = 6.dp))
            }
            if (shown.isEmpty()) item(span = full, key = "none") {
                Text(stringResource(if (open.isEmpty()) R.string.bundles_none else R.string.bundles_none_filtered), color = SkUi.color(SkRole.TEXT_BODY), fontSize = label, modifier = Modifier.padding(16.dp))
            }
            arranged(shown).forEach { period ->
                val name = period.name
                val shut = name != null && folded[name] == true
                if (name != null) item(span = full, key = "period $name") {
                    Row(Modifier.fillMaxWidth().clickable { if (shut) folded.remove(name) else folded[name] = true }.padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, color = SkUi.color(SkRole.TEXT_HEADING), fontSize = label, fontWeight = FontWeight.Bold)
                        Text(
                            "  ·  " + pluralStringResource(R.plurals.bundles_count, period.bundles.size, period.bundles.size) + "  ·  −" + SkBackup.humanSize(period.bundles.sumOf { it.gain }),
                            color = SkUi.color(SkRole.TEXT_NOTE), fontSize = note, maxLines = 1, modifier = Modifier.weight(1f),
                        )
                        Text(if (shut) "›" else "⌄", color = SkUi.color(SkRole.TEXT_HEADING), fontSize = label, fontWeight = FontWeight.Bold)
                    }
                }
                if (!shut) items(period.bundles, key = { it.key }) { bundle -> Cover(bundle) { Nav.viewer = null; Nav.bundle = bundle.key } }
            }
            item(span = full) { Spacer(Modifier.height(24.dp)) }
        }
    }
    if (forgetting) {
        SkDialog(
            onDismiss = { forgetting = false }, title = stringResource(R.string.unsettle_title), icon = Icons.Rounded.RestartAlt, iconTint = SkUi.color(SkRole.ICON_BLOCK), warns = true,
            buttons = {
                SkPill(stringResource(R.string.sk_cancel)) { forgetting = false }
                SkPill(stringResource(R.string.unsettle_confirm), main = true) { forgetting = false; scope.launch { Desk.unsettle(context.applicationContext) } }
            },
        ) { Text(pluralStringResource(R.plurals.unsettle_text, Desk.goneThrough, Desk.goneThrough)) }
    }
    if (tuning) {
        var strictness by remember { mutableFloatStateOf(AppState.int(AppState.STRICTNESS).toFloat()) }
        val tied = Desk.tiedByHand
        SkDialog(
            onDismiss = { tuning = false }, title = stringResource(R.string.set_strictness), icon = Icons.Rounded.Collections,
            buttons = { SkPill(stringResource(R.string.sk_close), main = true) { tuning = false } },
        ) {
            Text(stringResource(R.string.set_strictness_note), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = note)
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The bundles are made anew when the finger lets go.
                Slider(strictness, { strictness = it }, Modifier.weight(1f), valueRange = 0f..100f, steps = 19, onValueChangeFinished = { AppState.set(AppState.STRICTNESS, Math.round(strictness / 5f) * 5) })
                Text(Math.round(strictness / 5f).times(5).toString(), color = SkUi.color(SkRole.TEXT_BODY), fontSize = label, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp))
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.set_wide), color = SkUi.color(SkRole.TEXT_BODY), fontSize = label, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(end = 8.dp))
                shiroikuma.shashinsoji.sk.SkSwitch(AppState.bool(AppState.WIDE, false), { AppState.set(AppState.WIDE, it) })
            }
            Text(stringResource(R.string.set_wide_note), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = note)
            Spacer(Modifier.height(6.dp))
            Text(pluralStringResource(R.plurals.bundles_count, Desk.bundles.size, Desk.bundles.size), color = SkUi.color(SkRole.TEXT_BODY), fontSize = label)
            if (tied > 0) {
                Spacer(Modifier.height(10.dp))
                SkPill(stringResource(R.string.byhand_undo, tied), icon = Icons.AutoMirrored.Rounded.Undo, iconTint = SkUi.color(SkRole.ICON_CALL)) { scope.launch { Desk.untie(context.applicationContext) } }
                Text(stringResource(R.string.byhand_note), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = note)
            }
        }
    }
}

/** A bundle on the overview: its best photo, with two frames behind it as a stack, how many photos become how many, and what that frees. */
@Composable
private fun Cover(bundle: Bundle, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    val frame = SkUi.dp(SkSize.COVER_FRAME)
    val edge = SkUi.color(SkRole.COVER_FRAME)
    val framed: Modifier.() -> Modifier = { if (frame.value > 0f) border(frame, edge, shape) else this }
    val best = bundle.verdict.rated.firstOrNull { bundle.keeps(it) } ?: bundle.verdict.rated.first()
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f).clickable(onClick = onClick)) {
        val px = constraints.maxWidth
        Box(Modifier.fillMaxSize().padding(start = 10.dp, bottom = 10.dp).framed())
        Box(Modifier.fillMaxSize().padding(start = 5.dp, top = 5.dp, end = 5.dp, bottom = 5.dp).clip(shape).background(SkUi.color(SkRole.GROUND)).framed())
        Box(Modifier.fillMaxSize().padding(top = 10.dp, end = 10.dp).clip(shape).background(SkUi.color(SkRole.GROUND))) {
            PhotoImage(best.shot.path, px, Modifier.fillMaxSize())
            if (bundle.sort != shiroikuma.shashinsoji.core.Sort.SCENE) Text(
                stringResource(if (bundle.sort == shiroikuma.shashinsoji.core.Sort.COPIES) R.string.sort_copies else R.string.tag_empty), color = SkUi.color(SkRole.TAG_TEXT), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, maxLines = 1,
                modifier = Modifier.align(Alignment.TopStart).padding(5.dp).clip(RoundedCornerShape(6.dp)).background(SkUi.color(SkRole.TAG_GROUND)).padding(horizontal = 5.dp, vertical = 1.dp),
            )
            Box(Modifier.align(Alignment.TopEnd).padding(7.dp).size(14.dp).clip(CircleShape).background(SkUi.color(if (bundle.verdict.nearTie) SkRole.MARK_TIE else SkRole.MARK_SURE)).border(1.dp, SkUi.color(SkRole.COVER_LABEL_GROUND), CircleShape))
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(SkUi.color(SkRole.COVER_LABEL_GROUND)).padding(horizontal = 8.dp, vertical = 3.dp)) {
            // When the bundle's first photo was taken: never cut off, smaller letters where the cover is narrow.
            Text(Words.moment(bundle.from, "yyyy-MM-dd HH:mm"), color = SkUi.color(SkRole.COVER_GAIN), maxLines = 1, softWrap = false,
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = SkUi.size(SkSize.NOTE_SIZE).sp, stepSize = 1.sp), modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${bundle.shots.size} → ${bundle.shots.size - bundle.doomed.size}", color = SkUi.color(SkRole.COVER_COUNT), fontSize = SkUi.size(SkSize.LABEL_SIZE).sp, fontWeight = FontWeight.Bold, maxLines = 1)
                // As much room as is left, and smaller letters where that is not enough: never cut off.
                Text("−" + SkBackup.humanSize(bundle.gain), color = SkUi.color(SkRole.COVER_GAIN), maxLines = 1, softWrap = false, textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = SkUi.size(SkSize.NOTE_SIZE).sp, stepSize = 1.sp), modifier = Modifier.weight(1f).padding(start = 4.dp))
            }
            }
            Box(Modifier.fillMaxSize().framed())
        }
    }
}
