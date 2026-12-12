package shiroikuma.shashinsoji.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import shiroikuma.shashinsoji.R
import shiroikuma.shashinsoji.data.Held
import shiroikuma.shashinsoji.data.Place
import shiroikuma.shashinsoji.data.Store
import shiroikuma.shashinsoji.sk.SkBackup
import shiroikuma.shashinsoji.sk.SkDivider
import shiroikuma.shashinsoji.sk.SkRole
import shiroikuma.shashinsoji.sk.SkSize
import shiroikuma.shashinsoji.sk.SkUi
import shiroikuma.shashinsoji.sk.skCardFrame

private class Report(val places: List<Place>, val tallies: Map<String, Store.Tally>, val held: List<Held>)

/** What was cleaned away so far, in all and directory by directory, and how many bundles are left in each. */
@Composable
fun ReportScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val report by produceState<Report?>(null, Desk.places) {
        value = withContext(Dispatchers.IO) { Store.of(context).let { Report(it.places(), it.tallies(), it.held()) } }
    }
    val label = SkUi.size(SkSize.LABEL_SIZE).sp
    val note = SkUi.size(SkSize.NOTE_SIZE).sp
    val shape = RoundedCornerShape(SkUi.dp(SkSize.CARD_RADIUS))
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.report_title), onBack = onBack)
        SkDivider()
        val r = report ?: return@Column
        val purged = r.tallies[Store.PURGED]
        val cleaned = r.tallies.filterKeys { it != Store.PURGED }
        // A directory that was cleaned in and then taken off the list is still part of the report.
        val rows = (r.places.map { it.path } + cleaned.keys).distinct().sortedWith(compareByDescending<String> { path -> r.places.firstOrNull { it.path == path }?.bundles ?: 0 }.thenBy { it })
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            item(key = "all") {
                Column(Modifier.padding(vertical = 12.dp)) {
                    Text(stringResource(R.string.report_all), color = SkUi.color(SkRole.TEXT_HEADING), fontSize = label, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.report_cleaned, cleaned.values.sumOf { it.photos }, SkBackup.humanSize(cleaned.values.sumOf { it.bytes })), color = SkUi.color(SkRole.TEXT_BODY), fontSize = label)
                    Text(stringResource(R.string.report_bundles, cleaned.values.sumOf { it.bundles }, r.places.sumOf { it.bundles }), color = SkUi.color(SkRole.TEXT_BODY), fontSize = label)
                    Text(stringResource(R.string.report_held, r.held.size, SkBackup.humanSize(r.held.sumOf { it.bytes })), color = SkUi.color(SkRole.TEXT_BODY), fontSize = label)
                    Text(stringResource(R.string.report_purged, purged?.photos ?: 0, SkBackup.humanSize(purged?.bytes ?: 0L)), color = SkUi.color(SkRole.TEXT_BODY), fontSize = label)
                    Text(stringResource(R.string.report_note), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = note, modifier = Modifier.padding(top = 4.dp))
                }
            }
            items(rows, key = { it }) { path ->
                val place = r.places.firstOrNull { it.path == path }
                val tally = cleaned[path]
                Column(Modifier.padding(vertical = 4.dp).fillMaxWidth().clip(shape).background(SkUi.color(SkRole.CARD_GROUND)).skCardFrame(shape).padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(File(path).name, color = SkUi.color(SkRole.LIST_PRIMARY), fontSize = label, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(path, color = SkUi.color(SkRole.PATH_TEXT), fontSize = note, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (place == null) stringResource(R.string.report_off_list) else if (place.scanned == 0L) stringResource(R.string.place_unread)
                        else stringResource(R.string.place_line, place.photos, place.bundles, Words.stamp(place.scanned)),
                        color = SkUi.color(SkRole.LIST_SECONDARY), fontSize = note,
                    )
                    Text(stringResource(R.string.report_cleaned, tally?.photos ?: 0, SkBackup.humanSize(tally?.bytes ?: 0L)), color = SkUi.color(SkRole.LIST_SECONDARY), fontSize = note)
                    Text(stringResource(R.string.report_bundles, tally?.bundles ?: 0, place?.bundles ?: 0), color = SkUi.color(SkRole.LIST_SECONDARY), fontSize = note)
                }
            }
        }
    }
}
