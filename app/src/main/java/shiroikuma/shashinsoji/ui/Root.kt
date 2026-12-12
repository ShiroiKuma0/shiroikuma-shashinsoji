package shiroikuma.shashinsoji.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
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
    val open = Desk.bundles.firstOrNull { it.key == Nav.bundle }
    val viewer = Nav.viewer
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
        open != null && viewer != null && Nav.compare != null -> {
            BackHandler { Nav.compare = null }
            CompareScreen(open, Nav.compare ?: 0, onBack = { Nav.compare = null })
        }
        open != null && viewer != null -> {
            BackHandler { Nav.viewer = null }
            ViewerScreen(open, viewer, onBack = { Nav.viewer = null }, onCompare = { Nav.compare = it })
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
            BackHandler { Desk.close(context) }
            BundlesScreen(onOpenUi = onOpenUi, onBack = { Desk.close(context) })
        }
    }
}
