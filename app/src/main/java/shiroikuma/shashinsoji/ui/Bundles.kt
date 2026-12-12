package shiroikuma.shashinsoji.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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

/** The bundles of the open directory: one cover each, the one with most to gain first. */
@Composable
fun BundlesScreen(onOpenUi: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val directory = Desk.directory ?: return
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var tuning by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // A bundle with nothing proposed to be cleaned away is not work to be done.
    val open = Desk.bundles.filter { it.doomed.isNotEmpty() }
    val shown = when (filter) { 1 -> open.filter { it.verdict.nearTie }; 2 -> open.filter { !it.verdict.nearTie }; else -> open }
    val note = SkUi.size(SkSize.NOTE_SIZE).sp
    val label = SkUi.size(SkSize.LABEL_SIZE).sp
    Column(Modifier.fillMaxSize()) {
        TopBar(
            File(directory).name,
            if (Desk.scanning) directory else stringResource(R.string.bundles_summary, open.size, open.sumOf { it.doomed.size }, SkBackup.humanSize(open.sumOf { it.gain })),
            onBack = onBack,
        ) {
            if (!Desk.scanning && open.isNotEmpty()) IconPill(androidx.compose.material.icons.Icons.Rounded.Checklist, stringResource(R.string.review_open), onLongClick = onOpenUi) { Nav.review = true }
            if (!Desk.scanning) IconPill(Icons.Rounded.Tune, stringResource(R.string.set_strictness), onLongClick = onOpenUi) { tuning = true }
            MoreMenu(onOpenUi, onRescan = if (Desk.scanning) null else ({ Desk.open(context, directory) }))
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
                Text(progress?.let { stringResource(if (closer != null && Desk.facing) R.string.scan_faces else if (closer != null) R.string.scan_closer else R.string.scan_progress, it.done, it.total) } ?: "…", color = SkUi.color(SkRole.TEXT_NOTE), fontSize = note)
                Spacer(Modifier.height(18.dp))
                SkPill(stringResource(R.string.scan_stop), icon = Icons.Rounded.Stop, iconTint = SkUi.color(SkRole.ICON_BLOCK)) { ScanService.stop(context.applicationContext) }
            }
            return@Column
        }
        val found = Desk.found
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(stringResource(R.string.filter_all), filter == 0) { filter = 0 }
            FilterChip(stringResource(R.string.filter_ties), filter == 1, SkRole.MARK_TIE) { filter = 1 }
            FilterChip(stringResource(R.string.filter_sure), filter == 2, SkRole.MARK_SURE) { filter = 2 }
        }
        if (found != null) {
            Text(stringResource(R.string.bundles_facts, found.shots.size, found.moving, found.videos, found.unreadable), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = note, modifier = Modifier.padding(horizontal = 14.dp).padding(bottom = 6.dp))
        }
        if (shiroikuma.shashinsoji.scan.Looker.failed) {
            Text(stringResource(R.string.bundles_no_model), color = SkUi.color(SkRole.MARK_TIE), fontSize = note, modifier = Modifier.padding(horizontal = 14.dp).padding(bottom = 6.dp))
        }
        if (shown.isEmpty()) {
            Text(stringResource(if (open.isEmpty()) R.string.bundles_none else R.string.bundles_none_filtered), color = SkUi.color(SkRole.TEXT_BODY), fontSize = label, modifier = Modifier.padding(16.dp))
            return@Column
        }
        val gap = SkUi.dp(SkSize.THUMB_GAP) + 6.dp
        LazyVerticalGrid(
            GridCells.Adaptive(SkUi.dp(SkSize.COVER_WIDTH)), Modifier.fillMaxSize().padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            items(shown, key = { it.key }) { bundle -> Cover(bundle) { Nav.viewer = null; Nav.bundle = bundle.key } }
            item { Spacer(Modifier.height(24.dp)) }
        }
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

/** A choice among a few, of which one is on: outlined, the one that is on heavier. */
@Composable
private fun FilterChip(text: String, on: Boolean, dot: SkRole? = null, onClick: () -> Unit) {
    val shape = skPillShape()
    val color = SkUi.color(if (on) SkRole.CHIP_ON else SkRole.CHIP_OFF)
    Row(
        Modifier.clip(shape).background(SkUi.color(SkRole.CHIP_GROUND)).skPillFrame(on, color, shape).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) { Box(Modifier.size(10.dp).clip(CircleShape).background(SkUi.color(dot))); Spacer(Modifier.size(6.dp)) }
        Text(text, color = SkUi.color(SkRole.CHIP_TEXT), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, fontWeight = if (on) FontWeight.Bold else null, maxLines = 1)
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
            Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(SkUi.color(SkRole.COVER_LABEL_GROUND)).padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${bundle.shots.size} → ${bundle.shots.size - bundle.doomed.size}", color = SkUi.color(SkRole.COVER_COUNT), fontSize = SkUi.size(SkSize.LABEL_SIZE).sp, fontWeight = FontWeight.Bold, maxLines = 1)
                // As much room as is left, and smaller letters where that is not enough: never cut off.
                Text("−" + SkBackup.humanSize(bundle.gain), color = SkUi.color(SkRole.COVER_GAIN), maxLines = 1, softWrap = false, textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = SkUi.size(SkSize.NOTE_SIZE).sp, stepSize = 1.sp), modifier = Modifier.weight(1f).padding(start = 4.dp))
            }
            Box(Modifier.fillMaxSize().framed())
        }
    }
}
