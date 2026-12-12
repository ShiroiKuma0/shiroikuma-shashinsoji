package shiroikuma.shashinsoji.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import kotlin.math.max
import kotlinx.coroutines.launch
import shiroikuma.shashinsoji.R
import shiroikuma.shashinsoji.sk.SkBackup
import shiroikuma.shashinsoji.sk.SkDivider
import shiroikuma.shashinsoji.sk.SkRole
import shiroikuma.shashinsoji.sk.SkSize
import shiroikuma.shashinsoji.sk.SkSwitch
import shiroikuma.shashinsoji.sk.SkUi

/**
 * The photos of a bundle one at a time and whole. A swipe goes to the next one; two fingers or a
 * double tap enlarge. While a photo is enlarged the arrows at the foot change the photo and the
 * enlargement stays where it is, so that the same spot of two photos is compared.
 */
@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun ViewerScreen(bundle: Bundle, start: Int, onBack: () -> Unit, onCompare: ((Int) -> Unit)? = null) {
    val order = remember(bundle, bundle.verdict) { bundle.order }
    if (order.isEmpty()) { onBack(); return }
    val state = rememberPagerState(initialPage = start.coerceIn(0, order.lastIndex)) { order.size }
    val scope = rememberCoroutineScope()
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val rated = order[state.currentPage.coerceIn(0, order.lastIndex)]
    val keep = bundle.keeps(rated)
    val note = SkUi.size(SkSize.NOTE_SIZE).sp
    Column(Modifier.fillMaxSize().background(SkUi.color(SkRole.VIEWER_GROUND))) {
        TopBar("${state.currentPage + 1} / ${order.size}  ·  " + File(rated.shot.path).name, Words.moment(rated.shot.taken) + "  ·  ${rated.shot.width} × ${rated.shot.height}  ·  " + SkBackup.humanSize(rated.shot.bytes), onBack = onBack) {
            if (order.size > 1 && onCompare != null) IconPill(androidx.compose.material.icons.Icons.Rounded.Compare, stringResource(R.string.compare_open), help = stringResource(R.string.help_compare)) { onCompare(state.currentPage) }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 3.dp)) {
            Text(stringResource(R.string.viewer_measures, Words.percent(rated.sharpness), Words.percent(rated.exposure), Words.percent(rated.noise)), color = SkUi.color(SkRole.VIEWER_NOTE), fontSize = note)
            if (rated.defects.isNotEmpty()) Text(rated.defects.map { stringResource(Words.tag(it)) }.joinToString(" · "), color = SkUi.color(SkRole.REJECT_MARK), fontSize = note, fontWeight = FontWeight.Bold)
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
            val w = constraints.maxWidth.toFloat()
            val h = constraints.maxHeight.toFloat()
            fun held(o: Offset, s: Float) = Offset(o.x.coerceIn(-w * (s - 1) / 2, w * (s - 1) / 2), o.y.coerceIn(-h * (s - 1) / 2, h * (s - 1) / 2))
            HorizontalPager(
                state,
                Modifier.fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 3f })
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                // One finger on a whole photo belongs to the pager; everything else is ours.
                                if (event.changes.count { it.pressed } > 1 || scale > 1f) {
                                    scale = (scale * event.calculateZoom()).coerceIn(1f, 8f)
                                    offset = if (scale > 1f) held(offset + event.calculatePan(), scale) else Offset.Zero
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    },
                userScrollEnabled = scale == 1f, key = { order[it.coerceIn(0, order.lastIndex)].shot.path }, beyondViewportPageCount = 1,
            ) { index ->
                val photo = order.getOrNull(index) ?: return@HorizontalPager
                // Only the photo in view is enlarged, and each stays within its own page: the
                // neighbours are laid out beside it and would otherwise be drawn over it. The
                // arrows turn the page while enlarged, and the next photo takes the enlargement over.
                val shown = index == state.currentPage
                Box(Modifier.fillMaxSize().clipToBounds()) {
                    // Enlarged, the photo is read again finer.
                    PhotoImage(photo.shot.path, (max(w, h) * if (shown && scale > 1.5f) 2.5f else 1f).toInt(),
                        Modifier.fillMaxSize().graphicsLayer { if (shown) { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y } }, crop = false)
                }
            }
        }
        SkDivider()
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconPill(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.viewer_previous), help = stringResource(R.string.help_viewer_step)) { if (state.currentPage > 0) scope.launch { state.scrollToPage(state.currentPage - 1) } }
            Row(Modifier.weight(1f).padding(horizontal = 8.dp).combinedClickable(role = Role.Switch, onLongClick = hint(stringResource(R.string.viewer_keep), stringResource(R.string.help_mark))) { bundle.toggle(rated) }, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.viewer_keep), color = SkUi.color(SkRole.TEXT_BODY), fontSize = SkUi.size(SkSize.LABEL_SIZE).sp, modifier = Modifier.weight(1f).padding(end = 8.dp))
                SkSwitch(keep, null)
            }
            IconPill(Icons.AutoMirrored.Rounded.ArrowForward, stringResource(R.string.viewer_next), help = stringResource(R.string.help_viewer_step)) { if (state.currentPage < order.lastIndex) scope.launch { state.scrollToPage(state.currentPage + 1) } }
        }
    }
}
