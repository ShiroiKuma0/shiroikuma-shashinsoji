package shiroikuma.shashinsoji.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMerge
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import shiroikuma.shashinsoji.R
import shiroikuma.shashinsoji.core.Sort
import shiroikuma.shashinsoji.sk.SkDivider
import shiroikuma.shashinsoji.sk.SkPill
import shiroikuma.shashinsoji.sk.SkRole
import shiroikuma.shashinsoji.sk.SkSize
import shiroikuma.shashinsoji.sk.SkToast
import shiroikuma.shashinsoji.sk.SkUi

/** A bundle that is being merged with others: which of them are marked, by their keys. Kept while a photo is looked at. */
class MergePlan(val bundle: Bundle) {
    val picked = mutableStateListOf<String>()
}

/**
 * The bundles nearest in time to the open one, each with all of its photos in a row. A tap opens
 * a photo; the mark beside a bundle picks it, and the button below merges what is picked into the
 * open bundle.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun MergeScreen(plan: MergePlan, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bundle = plan.bundle
    var working by remember { mutableStateOf(false) }
    val others = Desk.bundles.filter { it !== bundle && it.sort == Sort.SCENE }.sortedBy { kotlin.math.abs(it.from - bundle.from) }.take(NEAREST)
    val picked = others.filter { it.key in plan.picked }
    val note = SkUi.size(SkSize.NOTE_SIZE).sp
    val label = SkUi.size(SkSize.LABEL_SIZE).sp
    val side = SkUi.dp(SkSize.COVER_WIDTH) * 0.8f
    val px = with(LocalDensity.current) { side.roundToPx() }
    val gap = SkUi.dp(SkSize.THUMB_GAP)
    val pick = SkUi.color(SkRole.PICK_MARK)

    @Composable
    fun Strip(of: Bundle, onOpen: (Int) -> Unit) {
        LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            itemsIndexed(of.order, key = { _, rated -> rated.shot.path }) { at, rated -> PhotoImage(rated.shot.path, px, Modifier.size(side).clickable { onOpen(at) }) }
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.bundle_merge), Words.span(bundle.from, bundle.to), onBack = onBack)
        SkDivider()
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            item(key = "note") { Text(stringResource(if (others.isEmpty()) R.string.merge_none else R.string.merge_note), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = note, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) }
            item(key = "this") {
                Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    Text(stringResource(R.string.merge_this) + "  ·  " + pluralStringResource(R.plurals.chooser_photos, bundle.shots.size, bundle.shots.size), color = SkUi.color(SkRole.TEXT_HEADING), fontSize = label, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
                    Strip(bundle) { Nav.viewer = it }
                }
            }
            items(others, key = { it.key }) { other ->
                val on = other.key in plan.picked
                Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    SkDivider()
                    Row(Modifier.fillMaxWidth().clickable { if (on) plan.picked.remove(other.key) else plan.picked.add(other.key) }.padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(pluralStringResource(R.plurals.chooser_photos, other.shots.size, other.shots.size), color = SkUi.color(SkRole.LIST_PRIMARY), fontSize = label, fontWeight = if (on) FontWeight.Bold else null)
                            Text(Words.span(other.from, other.to), color = SkUi.color(SkRole.LIST_SECONDARY), fontSize = note)
                        }
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(SkUi.color(SkRole.TAG_GROUND)).border(if (on) 3.dp else 1.25.dp, pick, CircleShape)
                                .combinedClickable(onLongClick = hint(stringResource(R.string.merge_pick), stringResource(R.string.help_merge_pick))) { if (on) plan.picked.remove(other.key) else plan.picked.add(other.key) },
                            contentAlignment = Alignment.Center,
                        ) { if (on) Icon(Icons.Rounded.Check, stringResource(R.string.merge_pick), tint = pick, modifier = Modifier.size(24.dp)) }
                    }
                    Strip(other) { Nav.peek = other.key to it }
                }
            }
            item(key = "foot") { Spacer(Modifier.height(24.dp)) }
        }
        SkDivider()
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SkPill(
                pluralStringResource(R.plurals.merge_do, picked.size, picked.size), main = true, icon = Icons.AutoMirrored.Rounded.CallMerge, iconTint = SkUi.color(SkRole.ICON_SHARE), enabled = !working && picked.isNotEmpty(),
                onLongClick = hint(stringResource(R.string.bundle_merge), stringResource(R.string.help_merge_do)),
            ) {
                working = true
                scope.launch {
                    val made = Desk.merge(context.applicationContext, bundle, picked)
                    working = false
                    SkToast.show(context.getString(R.string.toast_merged))
                    Nav.viewer = null
                    Nav.peek = null
                    Nav.merge = null
                    Nav.bundle = made?.key
                }
            }
        }
    }
}

/** How many of the bundles nearest in time are offered. */
private const val NEAREST = 12
