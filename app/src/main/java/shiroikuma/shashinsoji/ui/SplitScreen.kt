package shiroikuma.shashinsoji.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import shiroikuma.shashinsoji.R
import shiroikuma.shashinsoji.core.Parts
import shiroikuma.shashinsoji.core.Shot
import shiroikuma.shashinsoji.data.AppState
import shiroikuma.shashinsoji.sk.SkDialog
import shiroikuma.shashinsoji.sk.SkDivider
import shiroikuma.shashinsoji.sk.SkPill
import shiroikuma.shashinsoji.sk.SkRole
import shiroikuma.shashinsoji.sk.SkSize
import shiroikuma.shashinsoji.sk.SkToast
import shiroikuma.shashinsoji.sk.SkUi

/**
 * A bundle that is being split: into how many parts, and which photos were moved by hand. It is
 * kept while a photo is looked at, and dropped when the bundle is left.
 */
class SplitPlan(val bundle: Bundle, private val finer: Parts) {
    /** Into how many parts the finer look cuts the bundle; what was moved by hand comes on top of it. */
    var count by mutableIntStateOf(finer.proposed.coerceIn(1, maxOf(finer.shots.size, 1)))
        private set

    val most: Int = finer.shots.size

    /** Where a photo was moved by hand: the number of a part of the cut, or a higher one for a part of its own. */
    private val moved = mutableStateMapOf<String, Int>()

    /** The parts as they stand, each in the order its photos were taken. */
    val parts: List<List<Shot>> by derivedStateOf {
        val cut = finer.cut(count)
        val out = sortedMapOf<Int, MutableList<Shot>>()
        cut.forEachIndexed { at, part -> part.forEach { shot -> out.getOrPut(moved[shot.path] ?: at) { ArrayList() } += shot } }
        out.values.map { part -> part.sortedBy { it.taken } }
    }

    /** More or fewer parts: the cut is made anew, and what was moved by hand is dropped with the old one. */
    fun cut(into: Int) {
        val next = into.coerceIn(1, maxOf(most, 1))
        if (next == count) return
        moved.clear()
        count = next
    }

    /** Moves the photo at [path] into the part that is shown as number [to] (from 0), or into a part of its own where [to] is null. */
    fun move(path: String, to: Int?) {
        val cut = finer.cut(count)
        // The parts that are shown are the occupied ones of the cut and of what was added, in their order.
        val keys = sortedSetOf<Int>().also { keys -> cut.forEachIndexed { at, part -> part.forEach { keys += moved[it.path] ?: at } } }.toList()
        moved[path] = if (to == null) maxOf(count, (keys.lastOrNull() ?: 0) + 1) else keys[to]
    }
}

/**
 * The split of a bundle as it is proposed: its parts one under the other, each with all of its
 * photos. A tap opens a photo, the mark in its corner moves it to another part, and the buttons
 * below cut the bundle into fewer or more parts. Nothing happens to a photo here; the parts become
 * bundles of their own.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun SplitScreen(plan: SplitPlan, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bundle = plan.bundle
    val parts = plan.parts
    var working by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf<String?>(null) }
    val columns = AppState.int(AppState.COLUMNS).coerceIn(1, 8)
    val note = SkUi.size(SkSize.NOTE_SIZE).sp
    val label = SkUi.size(SkSize.LABEL_SIZE).sp
    val gap = SkUi.dp(SkSize.THUMB_GAP)
    val pick = SkUi.color(SkRole.PICK_MARK)
    val places = remember(bundle, bundle.verdict) { bundle.order.withIndex().associate { (at, rated) -> rated.shot.path to at } }

    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.bundle_split), pluralStringResource(R.plurals.chooser_photos, bundle.shots.size, bundle.shots.size) + "  ·  " + Words.span(bundle.from, bundle.to), onBack = onBack)
        SkDivider()
        LazyVerticalGrid(GridCells.Fixed(columns), Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap)) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "note") {
                Text(stringResource(R.string.split_note), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = note, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
            }
            parts.forEachIndexed { at, part ->
                item(span = { GridItemSpan(maxLineSpan) }, key = "part $at") {
                    Text(
                        stringResource(R.string.split_part, at + 1) + "  ·  " + pluralStringResource(R.plurals.chooser_photos, part.size, part.size) + "  ·  " +
                            if (part.size == 1) stringResource(R.string.split_alone) else Words.span(part.first().taken, part.last().taken),
                        color = SkUi.color(SkRole.TEXT_HEADING), fontSize = label, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp).padding(top = 10.dp, bottom = 4.dp),
                    )
                }
                items(part, key = { it.path }) { shot ->
                    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f).clickable { places[shot.path]?.let { Nav.viewer = it } }) {
                        PhotoImage(shot.path, constraints.maxWidth, Modifier.fillMaxSize())
                        Box(
                            Modifier.align(Alignment.TopEnd).padding(3.dp).size(34.dp).clip(CircleShape).background(SkUi.color(SkRole.TAG_GROUND)).border(1.25.dp, pick, CircleShape)
                                .combinedClickable(onLongClick = hint(stringResource(R.string.split_move), stringResource(R.string.help_split_move))) { moving = shot.path },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, stringResource(R.string.split_move), tint = pick, modifier = Modifier.size(22.dp)) }
                    }
                }
            }
        }
        SkDivider()
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconPill(Icons.Rounded.Remove, stringResource(R.string.split_fewer), help = stringResource(R.string.help_split_fewer)) { plan.cut(plan.count - 1) }
                Text(pluralStringResource(R.plurals.split_parts, parts.size, parts.size), color = SkUi.color(SkRole.TEXT_BODY), fontSize = label, modifier = Modifier.padding(horizontal = 6.dp))
                IconPill(Icons.Rounded.Add, stringResource(R.string.split_more), help = stringResource(R.string.help_split_more)) { plan.cut(plan.count + 1) }
            }
            Box(Modifier.align(Alignment.CenterVertically)) {
                SkPill(
                    stringResource(R.string.split_do, parts.size), main = true, icon = Icons.AutoMirrored.Rounded.CallSplit, iconTint = SkUi.color(SkRole.ICON_SHARE), enabled = !working && parts.size >= 2,
                    onLongClick = hint(stringResource(R.string.bundle_split), stringResource(R.string.help_split_do)),
                ) {
                    working = true
                    scope.launch {
                        val made = Desk.split(context.applicationContext, bundle, parts.map { part -> part.map { it.path } })
                        working = false
                        SkToast.show(context.getString(R.string.toast_split))
                        Nav.viewer = null
                        Nav.split = null
                        Nav.bundle = made?.key
                    }
                }
            }
        }
    }

    moving?.let { path ->
        val from = parts.indexOfFirst { part -> part.any { it.path == path } }
        SkDialog(
            onDismiss = { moving = null }, title = stringResource(R.string.split_move_title), icon = Icons.AutoMirrored.Rounded.DriveFileMove, iconTint = pick,
            buttons = { SkPill(stringResource(R.string.sk_cancel)) { moving = null } },
        ) {
            parts.forEachIndexed { at, part ->
                if (at == from) return@forEachIndexed
                Row(Modifier.fillMaxWidth().clickable { plan.move(path, at); moving = null }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    PhotoImage(part.first().path, 160, Modifier.size(56.dp).clip(RoundedCornerShape(6.dp)))
                    Column(Modifier.padding(start = 10.dp).weight(1f)) {
                        Text(stringResource(R.string.split_part, at + 1), color = SkUi.color(SkRole.LIST_PRIMARY), fontSize = label)
                        Text(pluralStringResource(R.plurals.chooser_photos, part.size, part.size), color = SkUi.color(SkRole.LIST_SECONDARY), fontSize = note)
                    }
                    Text("›", color = SkUi.color(SkRole.LIST_PRIMARY), fontSize = label, fontWeight = FontWeight.Bold)
                }
            }
            // A photo that is alone in its part already has a part of its own.
            if (from >= 0 && parts[from].size > 1) SkPill(stringResource(R.string.split_own), icon = Icons.AutoMirrored.Rounded.CallSplit, iconTint = pick, modifier = Modifier.padding(top = 6.dp)) { plan.move(path, null); moving = null }
        }
    }
}
