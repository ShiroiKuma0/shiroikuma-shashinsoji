package shiroikuma.shashinsoji.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.BurstMode
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Exposure
import androidx.compose.material.icons.rounded.FilterCenterFocus
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import shiroikuma.shashinsoji.R
import shiroikuma.shashinsoji.data.AppState
import kotlinx.coroutines.launch
import shiroikuma.shashinsoji.sk.ActionRow
import shiroikuma.shashinsoji.sk.NumberRow
import shiroikuma.shashinsoji.sk.RowNote
import shiroikuma.shashinsoji.sk.SkRole
import shiroikuma.shashinsoji.sk.SubHeader
import shiroikuma.shashinsoji.sk.ToggleRow
import shiroikuma.shashinsoji.sk.skRow

/** What the UI page's search finds in "Cleaning": every row of [CleaningSettings], with its description. */
internal val cleaningRows = listOf(
    skRow(R.string.set_keep, R.string.set_keep_note),
    skRow(R.string.set_strictness, R.string.set_strictness_note),
    skRow(R.string.set_wide, R.string.set_wide_note),
    skRow(R.string.set_session, R.string.set_session_note),
    skRow(R.string.set_burst, R.string.set_burst_note),
    skRow(R.string.set_below, R.string.set_below_note),
    skRow(R.string.set_w_sharpness, R.string.set_judging_note),
    skRow(R.string.set_w_exposure),
    skRow(R.string.set_w_noise),
    skRow(R.string.set_w_size),
    skRow(R.string.set_learn, R.string.set_learn_note),
    skRow(R.string.set_learn_forget, R.string.set_learn_forget_note),
)

/** The app's own settings, as a section of the UI page: how photos are bundled, and what counts when they are compared. */
@Composable
fun CleaningSettings() {
    @Composable
    fun number(key: String, title: Int, min: Int, max: Int, step: Int, icon: ImageVector, description: Int? = null, text: (Int) -> String = { it.toString() }) {
        NumberRow(stringResource(title), AppState.int(key), AppState.defaults.getValue(key), min, max, step, text, level = 2, icon = icon, tint = SkRole.ICON_VIEW,
            description = description?.let { stringResource(it) }, onReset = { AppState.set(key, AppState.defaults.getValue(key)) }) { AppState.set(key, it) }
    }
    val minutes = stringResource(R.string.set_minutes)
    val seconds = stringResource(R.string.set_seconds)
    SubHeader(stringResource(R.string.set_sub_bundling))
    number(AppState.KEEP, R.string.set_keep, 1, 5, 1, Icons.Rounded.Verified, R.string.set_keep_note)
    number(AppState.STRICTNESS, R.string.set_strictness, 0, 100, 5, Icons.Rounded.Collections, R.string.set_strictness_note)
    ToggleRow(stringResource(R.string.set_wide), AppState.bool(AppState.WIDE, false), description = stringResource(R.string.set_wide_note), level = 2, icon = Icons.Rounded.Collections) { AppState.set(AppState.WIDE, it) }
    number(AppState.SESSION_MINUTES, R.string.set_session, 1, 30, 1, Icons.Rounded.Timer, R.string.set_session_note) { String.format(minutes, it) }
    number(AppState.BURST_SECONDS, R.string.set_burst, 1, 15, 1, Icons.Rounded.BurstMode, R.string.set_burst_note) { String.format(seconds, it) }
    ToggleRow(stringResource(R.string.set_below), AppState.bool(AppState.SUBDIRECTORIES, false), description = stringResource(R.string.set_below_note), level = 2, icon = Icons.Rounded.AccountTree) { AppState.set(AppState.SUBDIRECTORIES, it) }
    SubHeader(stringResource(R.string.set_sub_judging))
    RowNote(stringResource(R.string.set_judging_note), level = 2)
    number(AppState.WEIGHT_SHARPNESS, R.string.set_w_sharpness, 0, 100, 5, Icons.Rounded.FilterCenterFocus)
    number(AppState.WEIGHT_EXPOSURE, R.string.set_w_exposure, 0, 100, 5, Icons.Rounded.Exposure)
    number(AppState.WEIGHT_NOISE, R.string.set_w_noise, 0, 100, 5, Icons.Rounded.Grain)
    number(AppState.WEIGHT_SIZE, R.string.set_w_size, 0, 100, 5, Icons.Rounded.PhotoSizeSelectLarge)
    SubHeader(stringResource(R.string.set_sub_learning))
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val set = AppState.setWeights
    // Counted anew when the page opens, and learned anew when the weights it starts from change.
    androidx.compose.runtime.LaunchedEffect(set.sharpness, set.exposure, set.noise, set.size, AppState.string(AppState.LEARN_SINCE)) { Desk.learn(context) }
    ToggleRow(stringResource(R.string.set_learn), AppState.bool(AppState.LEARN, true), description = stringResource(R.string.set_learn_note), level = 2, icon = Icons.Rounded.School, tint = SkRole.ICON_CALL) { AppState.set(AppState.LEARN, it) }
    val learned = AppState.learnedWeights
    RowNote(
        if (learned == null) stringResource(R.string.set_learn_seen, AppState.learnedFrom, shiroikuma.shashinsoji.core.Learning.NEEDED)
        else stringResource(R.string.set_learn_active, AppState.learnedFrom, learned.sharpness, learned.exposure, learned.noise, learned.size),
        level = 2,
    )
    ActionRow(stringResource(R.string.set_learn_forget), Icons.Rounded.RestartAlt, SkRole.ICON_CALL, description = stringResource(R.string.set_learn_forget_note), level = 2) {
        AppState.set(AppState.LEARN_SINCE, System.currentTimeMillis().toString())
        scope.launch { Desk.learn(context) }
    }
}
