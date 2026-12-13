package shiroikuma.shashinsoji.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import shiroikuma.shashinsoji.R
import shiroikuma.shashinsoji.data.AppState

/** Which screen is open, and what it was opened with. It lives as long as the app's process. */
object Nav {
    /** The directory chooser is open. */
    var choosing by mutableStateOf(false)

    /** The bundle that is open, by its key; null while the overview shows. */
    var bundle by mutableStateOf<String?>(null)

    /** The photo the viewer is at, as its place in the open bundle; null while it is closed. */
    var viewer by mutableStateOf<Int?>(null)

    /** The photo the comparison was opened at, as its place in the open bundle; null while it is closed. */
    var compare by mutableStateOf<Int?>(null)

    /** The open bundle is being split: what is proposed, and what was changed in it. */
    var split by mutableStateOf<SplitPlan?>(null)

    /** The open bundle is being merged with others: which ones are marked. */
    var merge by mutableStateOf<MergePlan?>(null)

    /** A photo of another bundle that is being looked at before merging: that bundle's key, and the photo's place in it. */
    var peek by mutableStateOf<Pair<String, Int>?>(null)

    /** The list of all proposals is open. */
    var review by mutableStateOf(false)

    var quarantine by mutableStateOf(false)

    /** The report of what was cleaned away is open. */
    var report by mutableStateOf(false)
}

/** The app's screens, one over the other: the directories, the bundles of one, a bundle, a photo; the quarantine over all. */
@Composable
fun Root(onOpenUi: () -> Unit) {
    val context = LocalContext.current
    // Coming back from the settings, the bundles are made by the rule as it is set now.
    LaunchedEffect(AppState.ruleRevision) { Desk.regroup(context.applicationContext) }
    // Another directory starts at its bundles.
    LaunchedEffect(Desk.directory) { Nav.review = false; Nav.compare = null }
    val activity = context as? android.app.Activity
    // A photo that was handed over with its directory: its bundle opens once the directory is read.
    LaunchedEffect(Desk.scanning, Desk.found, Handover.photo) {
        val photo = Handover.photo ?: return@LaunchedEffect
        if (Desk.directory != Handover.directory) { Handover.photo = null; return@LaunchedEffect }
        if (Desk.scanning || Desk.found == null) return@LaunchedEffect
        Handover.photo = null
        val bundle = Desk.bundleOf(photo)
        if (bundle != null) Nav.bundle = bundle.key
        else shiroikuma.shashinsoji.sk.SkToast.show(context.getString(when {
            !Desk.read(photo) -> R.string.handover_photo_unread
            Desk.wentThrough(photo) -> R.string.handover_photo_settled
            else -> R.string.handover_photo_alone
        }), long = true)
    }
    val open = Desk.bundles.firstOrNull { it.key == Nav.bundle }
    val viewer = Nav.viewer
    // Splitting and merging belong to the bundle they were opened in.
    val split = Nav.split?.takeIf { it.bundle === open }
    val merge = Nav.merge?.takeIf { it.bundle === open }
    val peeked = if (merge == null) null else Nav.peek?.let { (key, at) -> Desk.bundles.firstOrNull { it.key == key }?.let { it to at } }
    LaunchedEffect(open) { if (Nav.split?.bundle !== open) Nav.split = null; if (Nav.merge?.bundle !== open) { Nav.merge = null; Nav.peek = null } }
    when {
        Nav.quarantine -> {
            BackHandler { Nav.quarantine = false }
            QuarantineScreen(onBack = { Nav.quarantine = false })
        }
        Nav.report && Desk.directory == null -> {
            BackHandler { Nav.report = false }
            ReportScreen(onBack = { Nav.report = false })
        }
        Nav.choosing -> {
            BackHandler { Nav.choosing = false }
            DirectoryChooser(onCancel = { Nav.choosing = false }) { Nav.choosing = false; Desk.open(context, it) }
        }
        Desk.directory == null -> HomeScreen(onOpenUi = onOpenUi)
        peeked != null -> {
            BackHandler { Nav.peek = null }
            ViewerScreen(peeked.first, peeked.second, onBack = { Nav.peek = null })
        }
        open != null && viewer != null && Nav.compare != null -> {
            BackHandler { Nav.compare = null }
            CompareScreen(open, Nav.compare ?: 0, onBack = { Nav.compare = null })
        }
        open != null && viewer != null -> {
            BackHandler { Nav.viewer = null }
            ViewerScreen(open, viewer, onBack = { Nav.viewer = null }, onCompare = { Nav.compare = it })
        }
        open != null && split != null -> {
            BackHandler { Nav.split = null }
            SplitScreen(split, onBack = { Nav.split = null })
        }
        open != null && merge != null -> {
            BackHandler { Nav.merge = null }
            MergeScreen(merge, onBack = { Nav.merge = null })
        }
        open != null -> {
            BackHandler { Nav.bundle = null }
            BundleScreen(open, onBack = { Nav.bundle = null }, onOpenPhoto = { Nav.viewer = it })
        }
        Nav.review && !Desk.scanning -> {
            BackHandler { Nav.review = false }
            ReviewScreen(onBack = { Nav.review = false })
        }
        else -> {
            // A directory handed over by another app: Back leads to where it came from.
            val leave = { if (Handover.guest(activity)) { Handover.left(); Desk.close(context); activity?.finish() } else Desk.close(context); Unit }
            BackHandler { leave() }
            BundlesScreen(onOpenUi = onOpenUi, onBack = leave)
        }
    }
    HintHost()
}
