package shiroikuma.shashinsoji.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Info
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import shiroikuma.shashinsoji.sk.SkDialog
import shiroikuma.shashinsoji.sk.SkPill
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shiroikuma.shashinsoji.R
import shiroikuma.shashinsoji.sk.SkRole
import shiroikuma.shashinsoji.sk.SkSize
import shiroikuma.shashinsoji.sk.SkUi
import shiroikuma.shashinsoji.sk.skIconFrame

/**
 * What a control is for, said in a dialog when it is pressed long. One dialog for the whole app,
 * drawn by [HintHost].
 */
object Hint {
    class Shown(val title: String, val text: String, val onOpenUi: (() -> Unit)?)

    var shown by mutableStateOf<Shown?>(null)
        private set

    fun show(title: String, text: String, onOpenUi: (() -> Unit)? = null) { shown = Shown(title, text, onOpenUi) }

    fun close() { shown = null }
}

/** What a long press on a control does: it says what the control named [title] is for. */
fun hint(title: String, text: String): () -> Unit = { Hint.show(title, text) }

/** The dialog of [Hint], where one is asked for. */
@Composable
fun HintHost() {
    val shown = Hint.shown ?: return
    SkDialog(
        onDismiss = { Hint.close() }, title = shown.title, icon = Icons.Rounded.Info, iconTint = SkUi.color(SkRole.ICON_VIEW),
        buttons = {
            shown.onOpenUi?.let { open -> SkPill(stringResource(R.string.sk_ui_title), opens = true) { Hint.close(); open() } }
            SkPill(stringResource(R.string.sk_close), main = true) { Hint.close() }
        },
    ) { Text(shown.text) }
}

/**
 * A round outlined button that is an icon alone. A long press says what it does — [help], under
 * its name [description] — and, where [onOpenUi] is given, offers the way to the UI page.
 * Where [onLongClick] is given, a long press does that instead.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IconPill(icon: ImageVector, description: String, modifier: Modifier = Modifier, tint: SkRole = SkRole.ICON_BUTTON, help: String? = null, onOpenUi: (() -> Unit)? = null, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    Icon(
        icon, description, tint = SkUi.color(tint),
        modifier = modifier.skIconFrame().clip(CircleShape).combinedClickable(onLongClick = onLongClick ?: if (help == null) null else ({ Hint.show(description, help, onOpenUi) }), onClick = onClick).padding(10.dp).size(24.dp),
    )
}

/** The bar a screen opens with: the way back where there is one, a title, a line under it, and the screen's own buttons. */
@Composable
fun TopBar(title: String, note: String? = null, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().background(SkUi.color(SkRole.BAR_TOP_GROUND)).padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) IconPill(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.sk_back), help = stringResource(R.string.help_back), onClick = onBack)
        Column(Modifier.weight(1f).padding(start = if (onBack != null) 6.dp else 12.dp, top = 6.dp, bottom = 6.dp)) {
            Text(title, color = SkUi.color(SkRole.BAR_TOP_TITLE), fontSize = SkUi.size(SkSize.HEADING_SIZE).sp, fontWeight = FontWeight(SkUi.size(SkSize.HEADING_WEIGHT)), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (note != null) Text(note, color = SkUi.color(SkRole.TEXT_NOTE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        actions()
    }
}
