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

/** A round outlined button that is an icon alone. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IconPill(icon: ImageVector, description: String, modifier: Modifier = Modifier, tint: SkRole = SkRole.ICON_BUTTON, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    Icon(icon, description, tint = SkUi.color(tint), modifier = modifier.skIconFrame().clip(CircleShape).combinedClickable(onLongClick = onLongClick, onClick = onClick).padding(10.dp).size(24.dp))
}

/** The bar a screen opens with: the way back where there is one, a title, a line under it, and the screen's own buttons. */
@Composable
fun TopBar(title: String, note: String? = null, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().background(SkUi.color(SkRole.BAR_TOP_GROUND)).padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) IconPill(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.sk_back), onClick = onBack)
        Column(Modifier.weight(1f).padding(start = if (onBack != null) 6.dp else 12.dp, top = 6.dp, bottom = 6.dp)) {
            Text(title, color = SkUi.color(SkRole.BAR_TOP_TITLE), fontSize = SkUi.size(SkSize.HEADING_SIZE).sp, fontWeight = FontWeight(SkUi.size(SkSize.HEADING_WEIGHT)), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (note != null) Text(note, color = SkUi.color(SkRole.TEXT_NOTE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        actions()
    }
}
