package shiroikuma.shashinsoji.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import kotlin.math.max
import shiroikuma.shashinsoji.R
import shiroikuma.shashinsoji.core.Rated
import shiroikuma.shashinsoji.sk.SkDivider
import shiroikuma.shashinsoji.sk.SkRole
import shiroikuma.shashinsoji.sk.SkSize
import shiroikuma.shashinsoji.sk.SkUi

/**
 * Two photos of a bundle at once — side by side on a wide screen, one over the other on a tall
 * one. Enlarging and moving one moves the other with it, so that the same spot of both is seen.
 * The arrows of a half change its photo; its mark changes what happens to the photo.
 */
@Composable
fun CompareScreen(bundle: Bundle, start: Int, onBack: () -> Unit) {
    val order = remember(bundle, bundle.verdict) { bundle.order }
    if (order.size < 2) { onBack(); return }
    var first by remember { mutableIntStateOf(start.coerceIn(0, order.lastIndex)) }
    var second by remember { mutableIntStateOf(if (start.coerceIn(0, order.lastIndex) == 0) 1 else 0) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    /** The next photo for one half from [from], [by] steps on, passing over the photo the other half shows. */
    fun step(from: Int, other: Int, by: Int): Int {
        var next = from
        do { next = (next + by + order.size) % order.size } while (next == other && order.size > 2)
        return if (next == other) from else next
    }

    Column(Modifier.fillMaxSize().background(SkUi.color(SkRole.VIEWER_GROUND))) {
        TopBar(stringResource(R.string.compare_title), Words.span(bundle.from, bundle.to), onBack = onBack)
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val wide = constraints.maxWidth > constraints.maxHeight
            // The room one photo has, about: what the enlargement is held within.
            val w = constraints.maxWidth.toFloat() / if (wide) 2 else 1
            val h = constraints.maxHeight.toFloat() / if (wide) 1 else 2
            fun held(o: Offset, s: Float) = Offset(o.x.coerceIn(-w * (s - 1) / 2, w * (s - 1) / 2), o.y.coerceIn(-h * (s - 1) / 2, h * (s - 1) / 2))
            val gestures = Modifier
                .pointerInput(Unit) { detectTapGestures(onDoubleTap = { if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 3f }) }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            if (event.changes.count { it.pressed } > 1 || scale > 1f) {
                                scale = (scale * event.calculateZoom()).coerceIn(1f, 8f)
                                offset = if (scale > 1f) held(offset + event.calculatePan(), scale) else Offset.Zero
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
            val one: @Composable (Modifier) -> Unit = { m -> Half(bundle, order[first], order.size, m, scale, offset, onStep = { first = step(first, second, it) }) }
            val two: @Composable (Modifier) -> Unit = { m -> Half(bundle, order[second], order.size, m, scale, offset, onStep = { second = step(second, first, it) }) }
            if (wide) Row(Modifier.fillMaxSize().then(gestures)) { one(Modifier.weight(1f)); two(Modifier.weight(1f)) }
            else Column(Modifier.fillMaxSize().then(gestures)) { one(Modifier.weight(1f)); SkDivider(); two(Modifier.weight(1f)) }
        }
    }
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun Half(bundle: Bundle, rated: Rated, total: Int, modifier: Modifier, scale: Float, offset: Offset, onStep: (Int) -> Unit) {
    val keep = bundle.keeps(rated)
    val note = SkUi.size(SkSize.NOTE_SIZE).sp
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (total > 2) IconPill(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.viewer_previous), help = stringResource(R.string.help_compare_step)) { onStep(-1) }
            Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                Text(File(rated.shot.path).name, color = SkUi.color(SkRole.VIEWER_COUNT), fontSize = note, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    stringResource(R.string.viewer_measures, Words.percent(rated.sharpness), Words.percent(rated.exposure), Words.percent(rated.noise)) +
                        if (rated.defects.isEmpty()) "" else "  ·  " + rated.defects.map { stringResource(Words.tag(it)) }.joinToString(" · "),
                    color = SkUi.color(SkRole.VIEWER_NOTE), fontSize = note, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            val mark = SkUi.color(if (keep) SkRole.KEEP_MARK else SkRole.REJECT_MARK)
            Box(Modifier.padding(3.dp).size(40.dp).clip(CircleShape).border(1.25.dp, mark, CircleShape).combinedClickable(onLongClick = hint(stringResource(if (keep) R.string.bundle_mark_keep else R.string.bundle_mark_clean), stringResource(R.string.help_mark))) { bundle.toggle(rated) }, contentAlignment = Alignment.Center) {
                Icon(if (keep) Icons.Rounded.Check else Icons.Rounded.Close, stringResource(if (keep) R.string.bundle_mark_keep else R.string.bundle_mark_clean), tint = mark, modifier = Modifier.size(24.dp))
            }
            if (total > 2) IconPill(Icons.AutoMirrored.Rounded.ArrowForward, stringResource(R.string.viewer_next), help = stringResource(R.string.help_compare_step)) { onStep(1) }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
            // Enlarged, the photo is read again finer.
            PhotoImage(rated.shot.path, (max(constraints.maxWidth, constraints.maxHeight) * if (scale > 1.5f) 2.5f else 1f).toInt(),
                Modifier.fillMaxSize().graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y }, crop = false)
        }
    }
}
