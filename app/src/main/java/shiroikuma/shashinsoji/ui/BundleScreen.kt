package shiroikuma.shashinsoji.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.CallMerge
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import shiroikuma.shashinsoji.core.Grouping
import shiroikuma.shashinsoji.R
import shiroikuma.shashinsoji.core.Rated
import shiroikuma.shashinsoji.data.AppState
import shiroikuma.shashinsoji.sk.SkBackup
import shiroikuma.shashinsoji.sk.SkDialog
import shiroikuma.shashinsoji.sk.SkDivider
import shiroikuma.shashinsoji.sk.SkPill
import shiroikuma.shashinsoji.sk.SkRole
import shiroikuma.shashinsoji.sk.SkSize
import shiroikuma.shashinsoji.sk.SkToast
import shiroikuma.shashinsoji.sk.SkUi

/**
 * One bundle: why its keepers were chosen, then all of its photos — those to be kept framed, the
 * others veiled, each with what is wrong with it. A tap opens a photo, the mark in its corner
 * changes what happens to it, and two fingers change how many stand side by side.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BundleScreen(bundle: Bundle, onBack: () -> Unit, onOpenPhoto: (Int) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var asking by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var why by rememberSaveable { mutableStateOf(true) }
    // The bundles follow one another as the overview shows them.
    val waiting = arranged(Desk.bundles.filter { it.doomed.isNotEmpty() || it === bundle }).flatMap { it.bundles }
    val place = waiting.indexOf(bundle)
    val next = waiting.getOrNull(place + 1) ?: waiting.getOrNull(place - 1)
    val order = bundle.order
    val doomed = bundle.doomed
    val scene = bundle.sort == shiroikuma.shashinsoji.core.Sort.SCENE
    val parts = remember(bundle, bundle.verdict) { if (scene) shiroikuma.shashinsoji.core.Ranking.parts(bundle.shots) else emptyMap() }
    val columns = AppState.int(AppState.COLUMNS).coerceIn(1, 8)
    val note = SkUi.size(SkSize.NOTE_SIZE).sp
    val label = SkUi.size(SkSize.LABEL_SIZE).sp

    fun finish() {
        if (working) return
        working = true
        // Not the screen's own scope: the screen goes away with the bundle, and the cleaning must not go with it.
        Desk.work.launch {
            val moved = Desk.clean(context, bundle) { Nav.viewer = null; Nav.bundle = next?.key }
            working = false
            if (moved.count > 0) SkToast.show(context.resources.getQuantityString(R.plurals.toast_cleaned, moved.count, moved.count, SkBackup.humanSize(moved.bytes)))
            if (moved.failed > 0) SkToast.show(context.resources.getQuantityString(R.plurals.toast_clean_failed, moved.failed, moved.failed), long = true)
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.bundle_title, place + 1, waiting.size), Words.span(bundle.from, bundle.to), onBack = onBack) {
            if (scene) IconPill(Icons.AutoMirrored.Rounded.CallSplit, stringResource(R.string.bundle_split), help = stringResource(R.string.help_split)) {
                // The finer look at the bundle is taken off the main thread; the screen opens with what it proposes.
                if (!working) { working = true; scope.launch { Nav.split = SplitPlan(bundle, withContext(Dispatchers.Default) { Grouping.finer(bundle.shots) }); working = false } }
            }
            if (scene) IconPill(Icons.AutoMirrored.Rounded.CallMerge, stringResource(R.string.bundle_merge), help = stringResource(R.string.help_merge)) { Nav.merge = MergePlan(bundle) }
            if (next != null) IconPill(Icons.AutoMirrored.Rounded.ArrowForward, stringResource(R.string.bundle_next), help = stringResource(R.string.help_next_bundle)) { Nav.viewer = null; Nav.bundle = next.key }
        }
        SkDivider()
        val gap = SkUi.dp(SkSize.THUMB_GAP)
        LazyVerticalGrid(
            GridCells.Fixed(columns),
            Modifier.fillMaxWidth().weight(1f).pointerInput(Unit) {
                // Two fingers apart: fewer, larger photos; together: more, smaller ones.
                awaitEachGesture {
                    var zoom = 1f
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.count { it.pressed } > 1) {
                            zoom *= event.calculateZoom()
                            event.changes.forEach { it.consume() }
                            val now = AppState.int(AppState.COLUMNS)
                            if (zoom > 1.3f) { AppState.set(AppState.COLUMNS, (now - 1).coerceAtLeast(1)); zoom = 1f }
                            else if (zoom < 0.77f) { AppState.set(AppState.COLUMNS, (now + 1).coerceAtMost(8)); zoom = 1f }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
            horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "why") {
                Column(Modifier.fillMaxWidth().clickable { why = !why }.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.explain_title), color = SkUi.color(SkRole.TEXT_HEADING), fontSize = label, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(if (why) "⌄" else "›", color = SkUi.color(SkRole.TEXT_HEADING), fontSize = label, fontWeight = FontWeight.Bold)
                    }
                    if (why && bundle.sort == shiroikuma.shashinsoji.core.Sort.COPIES) {
                        Text(stringResource(R.string.explain_copies), color = SkUi.color(SkRole.EXPLAIN_TEXT), fontSize = note)
                        if (bundle.verdict.nearTie) Text(stringResource(R.string.explain_copies_apart), color = SkUi.color(SkRole.MARK_TIE), fontSize = note, fontWeight = FontWeight.Bold)
                        order.forEach { Text((if (bundle.keeps(it)) "● " else "○ ") + it.shot.path, color = SkUi.color(SkRole.PATH_TEXT), fontSize = note) }
                    } else if (why && bundle.sort == shiroikuma.shashinsoji.core.Sort.JUNK) {
                        Text(stringResource(R.string.explain_junk), color = SkUi.color(SkRole.EXPLAIN_TEXT), fontSize = note)
                    } else if (why) {
                        val total = bundle.shots.size
                        bundle.verdict.keepers.forEach { Text("● " + Words.keeper(context, it, total), color = SkUi.color(SkRole.EXPLAIN_TEXT), fontSize = note) }
                        Words.others(context, bundle.verdict.rejects).forEach { Text("○ $it", color = SkUi.color(SkRole.EXPLAIN_NOTE), fontSize = note) }
                        if (bundle.verdict.nearTie) Text(stringResource(R.string.explain_tie), color = SkUi.color(SkRole.MARK_TIE), fontSize = note, fontWeight = FontWeight.Bold)
                        if (bundle.chosen.isNotEmpty()) Text(pluralStringResource(R.plurals.explain_by_hand, bundle.chosen.size, bundle.chosen.size), color = SkUi.color(SkRole.EXPLAIN_NOTE), fontSize = note)
                        if (bundle.verdict.faces) Text(stringResource(R.string.explain_faces), color = SkUi.color(SkRole.EXPLAIN_NOTE), fontSize = note, modifier = Modifier.padding(top = 3.dp))
                        if (bundle.verdict.closer) Text(stringResource(R.string.explain_closer), color = SkUi.color(SkRole.EXPLAIN_NOTE), fontSize = note, modifier = Modifier.padding(top = 3.dp))
                        Text(stringResource(Words.basis(bundle.verdict.subject, bundle.verdict.salient)), color = SkUi.color(SkRole.EXPLAIN_NOTE), fontSize = note, modifier = Modifier.padding(top = 3.dp))
                    }
                }
            }
            if (parts.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }, key = "strip") {
                Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                    Text(stringResource(when (bundle.verdict.subject) { shiroikuma.shashinsoji.core.Kind.ANIMAL -> R.string.strip_animal; shiroikuma.shashinsoji.core.Kind.PERSON -> R.string.strip_person; null -> R.string.strip_part }), color = SkUi.color(SkRole.TEXT_HEADING), fontSize = label, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
                    androidx.compose.foundation.lazy.LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        order.forEachIndexed { index, rated ->
                            val part = parts[rated.shot.path] ?: return@forEachIndexed
                            item(key = rated.shot.path) { PartCell(bundle, rated, part) { onOpenPhoto(index) } }
                        }
                    }
                }
            }
            itemsIndexed(order, key = { _, r -> r.shot.path }) { index, rated ->
                Cell(bundle, rated, onOpen = { onOpenPhoto(index) })
            }
        }
        SkDivider()
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (bundle.sort != shiroikuma.shashinsoji.core.Sort.JUNK) Row(verticalAlignment = Alignment.CenterVertically) {
                IconPill(Icons.Rounded.Remove, stringResource(R.string.bundle_keep_fewer), help = stringResource(R.string.help_keep_fewer)) { bundle.keep(bundle.keepCount - 1) }
                Text(stringResource(R.string.bundle_keep, bundle.keepCount), color = SkUi.color(SkRole.TEXT_BODY), fontSize = label, modifier = Modifier.padding(horizontal = 6.dp))
                IconPill(Icons.Rounded.Add, stringResource(R.string.bundle_keep_more), help = stringResource(R.string.help_keep_more)) { bundle.keep(bundle.keepCount + 1) }
            }
            Box(Modifier.align(Alignment.CenterVertically)) {
                SkPill(stringResource(R.string.bundle_keep_all), icon = Icons.Rounded.DoneAll, iconTint = SkUi.color(SkRole.ICON_CALL), enabled = !working, onLongClick = hint(stringResource(R.string.bundle_keep_all), stringResource(R.string.help_keep_all))) {
                    order.forEach { if (!bundle.keeps(it)) bundle.toggle(it) }
                    finish()
                }
            }
            Box(Modifier.align(Alignment.CenterVertically)) {
                SkPill(
                    if (doomed.isEmpty()) stringResource(R.string.bundle_nothing) else stringResource(R.string.bundle_clean, doomed.size, SkBackup.humanSize(bundle.gain)),
                    main = true, destructive = doomed.isNotEmpty(), icon = Icons.Rounded.CleaningServices, enabled = doomed.isNotEmpty() && !working,
                    onLongClick = hint(stringResource(R.string.dialog_clean_confirm), stringResource(R.string.help_clean)),
                ) { asking = true }
            }
        }
    }

    if (asking) {
        SkDialog(
            onDismiss = { asking = false },
            title = pluralStringResource(R.plurals.dialog_clean_title, doomed.size, doomed.size),
            icon = Icons.Rounded.CleaningServices, iconTint = SkUi.color(SkRole.PILL_DESTRUCTIVE), warns = true,
            buttons = {
                SkPill(stringResource(R.string.sk_cancel)) { asking = false }
                SkPill(stringResource(R.string.dialog_clean_confirm), main = true, destructive = true) { asking = false; finish() }
            },
        ) { Text(pluralStringResource(R.plurals.dialog_clean_text, doomed.size, doomed.size, SkBackup.humanSize(bundle.gain))) }
    }
}

/** The part of a photo that sharpness is judged on, cut out: framed where the photo is kept, with its share of the sharpest. */
@Composable
private fun PartCell(bundle: Bundle, rated: Rated, part: FloatArray, onOpen: () -> Unit) {
    val keep = bundle.keeps(rated)
    val side = SkUi.dp(SkSize.COVER_WIDTH)
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { side.roundToPx() }
    val picture by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, rated.shot.path, px) { value = Thumbs.part(rated.shot.path, part, rated.shot.rotation, px) }
    Box(Modifier.size(side).background(SkUi.color(SkRole.THUMB_PLACEHOLDER)).clickable(onClick = onOpen)) {
        picture?.let { androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit) }
        val frame = SkUi.dp(SkSize.KEEP_FRAME)
        if (keep && frame.value > 0f) Box(Modifier.fillMaxSize().border(frame, SkUi.color(SkRole.KEEP_FRAME)))
        Text(
            "${Words.percent(rated.sharpness)} %", color = SkUi.color(if (keep) SkRole.TAG_TEXT else SkRole.REJECT_MARK), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, fontWeight = FontWeight.Bold, maxLines = 1,
            modifier = Modifier.align(Alignment.BottomStart).padding(frame + 2.dp).clip(RoundedCornerShape(6.dp)).background(SkUi.color(SkRole.TAG_GROUND)).padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
internal fun Cell(bundle: Bundle, rated: Rated, onOpen: () -> Unit) {
    val keep = bundle.keeps(rated)
    val frame = SkUi.dp(SkSize.KEEP_FRAME)
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f).clickable(onClick = onOpen)) {
        PhotoImage(rated.shot.path, constraints.maxWidth, Modifier.fillMaxSize())
        if (!keep) Box(Modifier.fillMaxSize().background(SkUi.color(SkRole.REJECT_VEIL).copy(alpha = SkUi.size(SkSize.REJECT_VEIL) / 100f)))
        else if (frame.value > 0f) Box(Modifier.fillMaxSize().border(frame, SkUi.color(SkRole.KEEP_FRAME)))
        if (rated.defects.isNotEmpty() || rated.unfound) {
            Text(
                (rated.defects.map { stringResource(Words.tag(it)) } + if (rated.unfound) listOf(stringResource(Words.unfound(bundle.verdict.subject))) else emptyList()).joinToString(" · "), color = SkUi.color(SkRole.TAG_TEXT), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, maxLines = 2,
                modifier = Modifier.align(Alignment.BottomStart).padding(frame + 2.dp).clip(RoundedCornerShape(6.dp)).background(SkUi.color(SkRole.TAG_GROUND)).padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
        val mark = SkUi.color(if (keep) SkRole.KEEP_MARK else SkRole.REJECT_MARK)
        Box(
            Modifier.align(Alignment.TopEnd).padding(frame + 3.dp).size(34.dp).clip(CircleShape).background(SkUi.color(SkRole.TAG_GROUND)).border(1.25.dp, mark, CircleShape)
                .combinedClickable(onLongClick = hint(stringResource(if (keep) R.string.bundle_mark_keep else R.string.bundle_mark_clean), stringResource(R.string.help_mark))) { bundle.toggle(rated) },
            contentAlignment = Alignment.Center,
        ) { Icon(if (keep) Icons.Rounded.Check else Icons.Rounded.Close, stringResource(if (keep) R.string.bundle_mark_keep else R.string.bundle_mark_clean), tint = mark, modifier = Modifier.size(22.dp)) }
    }
}
