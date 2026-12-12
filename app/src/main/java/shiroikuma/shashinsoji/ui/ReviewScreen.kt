package shiroikuma.shashinsoji.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import shiroikuma.shashinsoji.sk.SkBackup
import shiroikuma.shashinsoji.sk.SkDialog
import shiroikuma.shashinsoji.sk.SkDivider
import shiroikuma.shashinsoji.sk.SkPill
import shiroikuma.shashinsoji.sk.SkRole
import shiroikuma.shashinsoji.sk.SkSize
import shiroikuma.shashinsoji.sk.SkToast
import shiroikuma.shashinsoji.sk.SkUi

/**
 * Every proposal of the open directory in one list: a row of photos for each bundle, the clear
 * ones first and the close calls after them. The mark of a photo changes what happens to it, a
 * tap on a photo opens it, and one button cleans every clear bundle at once.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReviewScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // A bundle stays in the list while it is open, also when nothing of it is left to clean away.
    val listed = remember { Desk.bundles.filter { it.doomed.isNotEmpty() }.map { it.key }.toSet() }
    val rows = Desk.bundles.filter { it.key in listed }.sortedBy { it.verdict.nearTie }
    val open = rows.filter { it.doomed.isNotEmpty() }
    val sure = open.filter { !it.verdict.nearTie }
    var asking by remember { mutableStateOf<List<Bundle>?>(null) }
    var working by remember { mutableStateOf(false) }
    val note = SkUi.size(SkSize.NOTE_SIZE).sp
    val label = SkUi.size(SkSize.LABEL_SIZE).sp
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.review_title), stringResource(R.string.bundles_summary, open.size, open.sumOf { it.doomed.size }, SkBackup.humanSize(open.sumOf { it.gain })), onBack = onBack)
        SkDivider()
        if (rows.isEmpty()) {
            Text(stringResource(R.string.bundles_none), color = SkUi.color(SkRole.TEXT_BODY), fontSize = label, modifier = Modifier.padding(16.dp))
            return@Column
        }
        val gap = SkUi.dp(SkSize.THUMB_GAP)
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            item(key = "note") { Text(stringResource(R.string.review_note), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = note, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) }
            items(rows, key = { it.key }) { bundle ->
                Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    Row(Modifier.fillMaxWidth().clickable { Nav.viewer = null; Nav.bundle = bundle.key }.padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(12.dp).clip(CircleShape).background(SkUi.color(if (bundle.verdict.nearTie) SkRole.MARK_TIE else SkRole.MARK_SURE)).border(1.dp, SkUi.color(SkRole.COVER_LABEL_GROUND), CircleShape))
                        Text("${bundle.shots.size} → ${bundle.shots.size - bundle.doomed.size}", color = SkUi.color(SkRole.COVER_COUNT), fontSize = label, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
                        Text("−" + SkBackup.humanSize(bundle.gain) + "  ·  " + Words.span(bundle.from, bundle.to), color = SkUi.color(SkRole.COVER_GAIN), fontSize = note, maxLines = 1, modifier = Modifier.weight(1f).padding(start = 10.dp))
                        Text("›", color = SkUi.color(SkRole.COVER_COUNT), fontSize = label, fontWeight = FontWeight.Bold)
                    }
                    LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        itemsIndexed(bundle.order, key = { _, r -> r.shot.path }) { index, rated ->
                            Box(Modifier.size(SkUi.dp(SkSize.COVER_WIDTH) * 0.8f)) { Cell(bundle, rated, onOpen = { Nav.bundle = bundle.key; Nav.viewer = index }) }
                        }
                    }
                }
            }
            item(key = "foot") { Spacer(Modifier.size(24.dp)) }
        }
        SkDivider()
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SkPill(stringResource(R.string.review_clean_sure, sure.sumOf { it.doomed.size }, SkBackup.humanSize(sure.sumOf { it.gain })), main = true, destructive = sure.isNotEmpty(), icon = Icons.Rounded.CleaningServices, enabled = sure.isNotEmpty() && !working, onLongClick = hint(stringResource(R.string.filter_sure), stringResource(R.string.help_review_sure))) { asking = sure }
            SkPill(stringResource(R.string.review_clean_all, open.sumOf { it.doomed.size }, SkBackup.humanSize(open.sumOf { it.gain })), destructive = open.isNotEmpty(), icon = Icons.Rounded.CleaningServices, enabled = open.isNotEmpty() && !working, onLongClick = hint(stringResource(R.string.filter_all), stringResource(R.string.help_review_all))) { asking = open }
        }
    }

    asking?.let { which ->
        val count = which.sumOf { it.doomed.size }
        SkDialog(
            onDismiss = { asking = null },
            title = pluralStringResource(R.plurals.dialog_clean_title, count, count),
            icon = Icons.Rounded.CleaningServices, iconTint = SkUi.color(SkRole.PILL_DESTRUCTIVE), warns = true,
            buttons = {
                SkPill(stringResource(R.string.sk_cancel)) { asking = null }
                SkPill(stringResource(R.string.dialog_clean_confirm), main = true, destructive = true) {
                    asking = null
                    working = true
                    scope.launch {
                        val moved = Desk.cleanAll(context, which)
                        working = false
                        if (moved.count > 0) SkToast.show(context.resources.getQuantityString(R.plurals.toast_cleaned, moved.count, moved.count, SkBackup.humanSize(moved.bytes)))
                        if (moved.failed > 0) SkToast.show(context.resources.getQuantityString(R.plurals.toast_clean_failed, moved.failed, moved.failed), long = true)
                    }
                }
            },
        ) { Text(pluralStringResource(R.plurals.dialog_clean_text, count, count, SkBackup.humanSize(which.sumOf { it.gain }))) }
    }
}
