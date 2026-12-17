package shiroikuma.shashinsoji.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.zIndex
import shiroikuma.shashinsoji.R
import shiroikuma.shashinsoji.sk.SkRole
import shiroikuma.shashinsoji.sk.SkSize
import shiroikuma.shashinsoji.sk.SkUi

/*
 * The one look of every list that is narrowed (the black-yellow theme, “Filters”), without a
 * search: the share bar of the states, the filter row — what is on as tokens, or the pinned
 * filters, the ✕ that clears every filter, the count and the fold button with its number —,
 * and the fold-under with one line per group, in two sizes. Chips are carried to
 * reorder them within their group, up into the row to pin them, and back down to unpin them.
 */

/** One filter: a chip in its group, a token in the row while it is on, a pinned chip there while nothing is. */
class FChip(
    /** Unique on its screen, also across groups: “state:ties”, “order:newest”. */
    val key: String,
    val label: String,
    val icon: ImageVector?,
    val color: Color,
    val on: Boolean,
    val count: Int? = null,
    val help: String,
    /** A tap on the chip. */
    val tap: () -> Unit,
    /** The ✕ of its token; null for a token that always stands in the row (the order chosen), has no ✕ and is no filter. */
    val off: (() -> Unit)? = tap,
    /** A tap on its token in the row; null where a tap there does nothing. The sorting goes on to the next order. */
    val turn: (() -> Unit)? = null,
)

/** A token in the filter row: tapped it turns where it can (the order), held it says what it does. */
@Composable
private fun Token(t: FChip, onOpenUi: () -> Unit) {
    val now by rememberUpdatedState(t)
    ChipFace(t, token = true, modifier = Modifier.pointerInput(t.key) {
        detectTapGestures(onTap = { now.turn?.invoke() }, onLongPress = { Hint.show(now.label, now.help, onOpenUi) })
    })
}

/** A line of the fold-under: the group's icon and name in its colour, then its chips. */
class FGroup(
    val key: String, val name: String, val icon: ImageVector, val color: Color, val chips: List<FChip>, val help: String,
    /** Whether the first chip (“All”) stays first. */
    val firstFixed: Boolean = false,
    /** Whether the group stays last (“Sort by”). */
    val lastFixed: Boolean = false,
)

/** The order [keys] are kept in under the filter setting [name]: the kept order, then what is new, [fixed] first. */
private fun ordered(name: String, keys: List<String>, fixed: String? = null): List<String> {
    val kept = SkUi.filter(name)?.split(',').orEmpty().filter { it in keys }
    val rest = keys.filter { it !in kept }
    val all = kept + rest
    return if (fixed != null && fixed in all) listOf(fixed) + all.filter { it != fixed } else all
}

/** The pinned filters of [screen], in their order. */
fun pinned(screen: String): List<String> = SkUi.filter("${screen}_pins")?.split(',').orEmpty().filter { it.isNotEmpty() }

private fun pin(screen: String, key: String) { val p = pinned(screen); if (key !in p) SkUi.setFilter("${screen}_pins", (p + key).joinToString(",")) }
private fun unpin(screen: String, key: String) { SkUi.setFilter("${screen}_pins", pinned(screen).filter { it != key }.joinToString(",").ifEmpty { null }) }

fun filtersOpen(screen: String): Boolean = SkUi.filter("${screen}_open") == "1"
private fun filtersWide(screen: String): Boolean = SkUi.filter("${screen}_wide") == "1"

/** The soft glow around a filter that is on: rings of its colour, fading outwards. */
fun Modifier.filterGlow(on: Boolean, color: Color): Modifier = if (!on) this else drawBehind {
    val g = SkUi.size(SkSize.FILTER_GLOW).dp.toPx()
    if (g <= 0f) return@drawBehind
    for (i in 1..4) {
        val e = g * i / 4f
        drawRoundRect(
            color.copy(alpha = 0.30f * (1f - (i - 1) / 4f)), topLeft = Offset(-e, -e), size = Size(size.width + 2 * e, size.height + 2 * e),
            cornerRadius = CornerRadius(size.height / 2 + e), style = Stroke(width = g / 3f),
        )
    }
}

/** A chip, a token or a pinned chip: icon, label, the count, and the ✕ of a token. */
@Composable
private fun ChipFace(chip: FChip, lifted: Boolean = false, token: Boolean = false, modifier: Modifier = Modifier) {
    val on = chip.on || lifted
    val note = SkUi.size(SkSize.NOTE_SIZE)
    val icon = with(LocalDensity.current) { (note * 1.2f).sp.toDp() }
    Row(
        modifier.graphicsLayer { if (lifted) { scaleX = 1.1f; scaleY = 1.1f } }.filterGlow(on, chip.color).clip(CircleShape).background(SkUi.color(SkRole.FILTER_GROUND))
            .border(SkUi.dp(if (on) SkSize.FILTER_ON else SkSize.FILTER_OFF), chip.color, CircleShape).padding(start = 9.dp, end = if (token && chip.off != null) 5.dp else 11.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        chip.icon?.let { Icon(it, null, tint = chip.color, modifier = Modifier.size(icon)); Spacer(Modifier.width(5.dp)) }
        Text(chip.label, color = SkUi.color(if (on) SkRole.FILTER_TEXT else SkRole.FILTER_TEXT_OFF), fontSize = note.sp, fontWeight = if (on) FontWeight.Bold else null, maxLines = 1)
        chip.count?.let { n ->
            Box(Modifier.padding(horizontal = 7.dp).width(1.dp).height(icon).background(chip.color))
            Text("$n", color = SkUi.color(if (on) SkRole.FILTER_TEXT else SkRole.FILTER_TEXT_OFF), fontSize = (note - 1).sp, fontWeight = if (on) FontWeight.Bold else null, maxLines = 1)
        }
        val off = chip.off
        if (token && off != null) Icon(Icons.Rounded.Close, stringResource(R.string.filter_token_off), tint = SkUi.color(SkRole.FILTER_TEXT), modifier = Modifier.padding(start = 4.dp).clip(CircleShape).clickable { off() }.padding(3.dp).size(icon))
    }
}

/**
 * A chip in its place, or — while it is carried — an empty place and the chip floating under the
 * finger, above everything, so that no scrolling line cuts it off on its way up into the row.
 */
@Composable
private fun Floating(chip: FChip, carry: Carry?) {
    if (carry == null) { ChipFace(chip); return }
    Box {
        ChipFace(chip, modifier = Modifier.graphicsLayer { alpha = 0f })
        Popup(offset = IntOffset((carry.pointer.x - carry.grab.x - carry.slot.x).toInt(), (carry.pointer.y - carry.grab.y - carry.slot.y).toInt())) {
            ChipFace(chip, lifted = true)
        }
    }
}

/** Where a carried chip belongs once the finger is at [at]: it takes the place of the chip under the finger once past its middle (as on the UI page). */
private fun reordered(order: List<String>, key: String, at: Offset, bounds: Map<String, Rect>): List<String> {
    val own = bounds[key] ?: return order
    val target = order.firstOrNull { it != key && bounds[it]?.let { r -> at.x in r.left..r.right && at.y in (r.top - 6f)..(r.bottom + 6f) } == true } ?: return order
    val from = order.indexOf(key)
    val to = order.indexOf(target)
    val there = bounds.getValue(target)
    val passed = if (to > from) at.y > own.bottom || at.x >= there.center.x else at.y < own.top || at.x <= there.center.x
    if (!passed) return order
    return order.toMutableList().apply { removeAt(from); add(to, key) }
}

/** What is being carried: the finger, where it took hold of the chip, and the chip's own place, all in root coordinates. */
private class Carry(val key: String, val grab: Offset, var pointer: Offset, var slot: Offset, val start: Offset)

/**
 * A chip that is tapped, held for what it does, or carried: [onMove] hears the finger while it
 * is carried, [onDrop] where it was let go. A chip in [fixed] is not carried.
 */
private fun Modifier.carried(
    key: String, bounds: HashMap<String, Rect>, carry: () -> Carry?, setCarry: (Carry?) -> Unit, fixed: Boolean, haptic: HapticFeedback,
    onTap: () -> Unit, onHold: () -> Unit, onMove: (Offset) -> Unit, onDrop: (Offset) -> Unit,
): Modifier = this
    .onGloballyPositioned { val r = it.boundsInRoot(); bounds[key] = r; carry()?.let { c -> if (c.key == key) c.slot = r.topLeft } }
    .pointerInput(key, fixed) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val held = awaitLongPressOrCancellation(down.id)
            if (held == null) {
                val up = currentEvent.changes.firstOrNull { it.id == down.id }
                if (up != null && !up.pressed && (up.position - down.position).getDistance() < viewConfiguration.touchSlop) onTap()
                return@awaitEachGesture
            }
            if (fixed) {
                // Held and not carried: it says what it does once let go.
                drag(held.id) { it.consume() }
                onHold()
                return@awaitEachGesture
            }
            val place = bounds[key]?.topLeft ?: Offset.Zero
            val c = Carry(key, held.position, place + held.position, place, place + held.position)
            setCarry(c)
            // One short buzz: the chip is ready to move. None on a tap, none on the explanation.
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            var moved = 0f
            drag(held.id) { change ->
                val d = change.positionChange()
                moved += d.getDistance()
                c.pointer += d
                change.consume()
                // The chip's place moves as the others make room: keep the one its layout last reported.
                val now = carry() ?: c
                setCarry(Carry(c.key, c.grab, c.pointer, now.slot, c.start))
                onMove(c.pointer)
            }
            setCarry(null)
            if (moved < viewConfiguration.touchSlop) onHold() else onDrop(c.pointer)
        }
    }

/**
 * The head of a narrowed list: the share bar where the items fall into [states], and the filter
 * row with the count “found / total”. [rowBottom] hears where the row ends on the screen, so
 * that a chip carried up from the fold-under can be pinned there.
 */
@Composable
fun FilterTop(
    screen: String, found: Int, total: Int, onClearAll: () -> Unit, states: List<FChip>, onState: (String?) -> Unit,
    tokens: List<FChip>, chips: List<FChip>, onOpenUi: () -> Unit, rowBottom: (Float) -> Unit,
) {
    val note = SkUi.size(SkSize.NOTE_SIZE)
    val label = SkUi.size(SkSize.LABEL_SIZE)
    // What is on and can be switched off, and what always stands in the row (the order chosen).
    val real = tokens.filter { it.off != null }
    val standing = tokens.filter { it.off == null }
    val anyOn = real.isNotEmpty()
    val clearAll = stringResource(R.string.filter_clear_all)
    val clearAllHelp = stringResource(R.string.help_filter_clear_all)
    // The gestures below are started once: they read what is current through these.
    val clearNow by rememberUpdatedState(onClearAll)
    // 1. The share bar.
    if (states.isNotEmpty()) ShareBar(states, onState, onOpenUi)
    // 2. The filter row: what is on, or what is pinned; the clear-all ✕, the count and the fold button at the right.
    val open = filtersOpen(screen)
    Row(
        Modifier.fillMaxWidth().padding(start = 6.dp, end = 10.dp).onGloballyPositioned { rowBottom(it.boundsInRoot().bottom) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (real.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    tokens.forEach { t -> key(t.key) { Token(t, onOpenUi) } }
                }
            } else if (standing.isNotEmpty()) {
                // The order chosen stands first, the pinned filters follow it.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.padding(start = 6.dp, top = 9.dp, bottom = 9.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        standing.forEach { t -> key(t.key) { Token(t, onOpenUi) } }
                    }
                    PinnedRow(screen, chips.filter { c -> standing.none { it.key == c.key } }, onOpenUi, quiet = true)
                }
            } else {
                PinnedRow(screen, chips, onOpenUi)
            }
        }
        if (anyOn) Icon(Icons.Rounded.Close, clearAll, tint = SkUi.color(SkRole.FILTER_TEXT),
            modifier = Modifier.padding(start = 4.dp).clip(CircleShape).border(1.dp, SkUi.color(SkRole.FILTER_PANEL), CircleShape)
                .pointerInput(Unit) { detectTapGestures(onTap = { clearNow() }, onLongPress = { Hint.show(clearAll, clearAllHelp, onOpenUi) }) }.padding(3.dp).size(14.dp))
        Text("$found", color = SkUi.color(SkRole.FILTER_COUNT), fontSize = label.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp))
        Text(" / $total", color = SkUi.color(SkRole.FILTER_TOTAL), fontSize = note.sp, modifier = Modifier.padding(end = 8.dp))
        // Whether it is open is read when tapped, never kept from when the button was first drawn.
        FoldButton(open, real.size, onOpenUi) { SkUi.setFilter("${screen}_open", if (filtersOpen(screen)) null else "1") }
    }
}

/** The pinned filters, shown in the row while nothing is on: a tap switches one on; carried, they reorder, and carried down they are unpinned. */
@Composable
private fun PinnedRow(screen: String, chips: List<FChip>, onOpenUi: () -> Unit, quiet: Boolean = false) {
    val haptic = LocalHapticFeedback.current
    val byKey = chips.associateBy { it.key }
    val keys = pinned(screen).filter { it in byKey }
    var order by remember(screen) { mutableStateOf(keys) }
    var carry by remember { mutableStateOf<Carry?>(null) }
    val bounds = remember { HashMap<String, Rect>() }
    LaunchedEffect(keys) { if (carry == null) order = keys }
    val note = SkUi.size(SkSize.NOTE_SIZE)
    val away = with(LocalDensity.current) { 40.dp.toPx() }
    if (order.isEmpty()) {
        // Where a token stands before it, the row says nothing more.
        if (!quiet) Text(stringResource(R.string.filter_none_on), color = SkUi.color(SkRole.FILTER_HELP), fontSize = note.sp, maxLines = 1, modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp))
        return
    }
    Row(Modifier.horizontalScroll(rememberScrollState(), enabled = carry == null).padding(horizontal = 6.dp, vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        order.forEach { k ->
            val chip = byKey[k] ?: return@forEach
            key(k) {
                val lifted = carry?.key == k
                val now by rememberUpdatedState(chip)
                Box(
                    Modifier.zIndex(if (lifted) 1f else 0f).carried(k, bounds, { carry }, { carry = it }, fixed = false, haptic = haptic,
                        onTap = { now.tap() }, onHold = { Hint.show(now.label, now.help, onOpenUi) },
                        onMove = { at -> order = reordered(order, k, at, bounds) },
                        onDrop = { at ->
                            val start = bounds[k]
                            if (start != null && at.y > start.bottom + away) unpin(screen, k)
                            else SkUi.setFilter("${screen}_pins", order.joinToString(","))
                        }),
                ) {
                    Floating(chip, carry?.takeIf { lifted })
                }
            }
        }
    }
}

/** The fold button: a chevron, a thicker frame while unfolded, and a small badge with the number of what is on. */
@Composable
private fun FoldButton(open: Boolean, on: Int, onOpenUi: () -> Unit, onClick: () -> Unit) {
    val name = stringResource(R.string.filter_fold)
    val help = stringResource(R.string.help_filter_fold)
    Box {
        Icon(
            if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, name, tint = SkUi.color(SkRole.FILTER_BASE),
            modifier = Modifier.padding(4.dp).clip(CircleShape).border(SkUi.dp(if (open) SkSize.FILTER_ON else SkSize.FILTER_OFF), SkUi.color(SkRole.FILTER_BASE), CircleShape)
                .pointerInput(Unit) { detectTapGestures(onTap = { onClick() }, onLongPress = { Hint.show(name, help, onOpenUi) }) }.padding(7.dp).size(22.dp),
        )
        if (on > 0) Box(Modifier.align(Alignment.TopEnd).size(17.dp).clip(CircleShape).background(SkUi.color(SkRole.FILTER_BADGE_GROUND)), contentAlignment = Alignment.Center) {
            Text("$on", color = SkUi.color(SkRole.FILTER_BADGE_TEXT), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * The share bar: one segment per state, as wide as its share and never narrower than can be hit.
 * A tap chooses the state, a tap on the chosen one goes back to all; held, it shows its name and count.
 */
@Composable
private fun ShareBar(states: List<FChip>, onState: (String?) -> Unit, onOpenUi: () -> Unit) {
    val total = states.sumOf { it.count ?: 0 }.coerceAtLeast(1)
    val chosen = states.firstOrNull { it.on }
    val thin = SkUi.dp(SkSize.FILTER_BAR)
    val thick = SkUi.dp(SkSize.FILTER_BAR_CHOSEN)
    val dim = SkUi.size(SkSize.FILTER_BAR_DIM) / 100f
    val least = SkUi.dp(SkSize.FILTER_SEGMENT_MIN)
    var held by remember { mutableStateOf<FChip?>(null) }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        val gap = 6.dp
        val room = maxWidth - gap * (states.size - 1)
        // As wide as the share, the small ones lifted to the least width and the rest shrunk to make room.
        val raw = states.map { room * ((it.count ?: 0).toFloat() / total) }
        val small = raw.count { it < least }
        val big = raw.filter { it >= least }.fold(0.dp) { a, b -> a + b }
        val left = room - least * small
        val widths = raw.map { if (it < least) least else if (big > 0.dp) it * (left / big) else it }
        Row(Modifier.height(thick + 6.dp), horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
            states.forEachIndexed { i, s ->
                val isChosen = s === chosen
                val color = if (chosen == null || isChosen) s.color else s.color.copy(alpha = dim)
                Box(
                    Modifier.width(widths[i]).height(thick + 6.dp).pointerInput(s.key, isChosen) {
                        detectTapGestures(
                            onTap = { onState(if (isChosen) null else s.key) },
                            onPress = { tryAwaitRelease(); held = null },
                            onLongPress = { held = s },
                        )
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.fillMaxWidth().height(if (isChosen) thick else thin).filterGlow(isChosen, s.color).clip(CircleShape).background(color))
                    if (held === s) Popup(alignment = Alignment.BottomCenter, offset = IntOffset(0, with(LocalDensity.current) { -(thick + 10.dp).roundToPx() })) {
                        Row(Modifier.clip(CircleShape).background(SkUi.color(SkRole.FILTER_GROUND)).border(SkUi.dp(SkSize.FILTER_ON), s.color, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            s.icon?.let { Icon(it, null, tint = s.color, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)) }
                            Text("${s.label}  ${s.count ?: 0}", color = SkUi.color(SkRole.FILTER_TEXT), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/**
 * What the fold button opens, in place under the row: one line per group, in two sizes. [rowBottom]
 * is where the filter row ends on the screen: a chip carried above it is pinned there.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FoldUnder(screen: String, groups: List<FGroup>, rowBottom: Float, onClearFilters: () -> Unit, onOpenUi: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    var wide by remember(screen) { mutableStateOf(filtersWide(screen)) }
    val note = SkUi.size(SkSize.NOTE_SIZE)
    val byKey = groups.associateBy { it.key }
    val movable = groups.filter { !it.lastFixed }.map { it.key }
    var groupOrder by remember(screen) { mutableStateOf(ordered("${screen}_groups", movable)) }
    LaunchedEffect(movable) { groupOrder = ordered("${screen}_groups", movable) }
    var lines by remember { mutableStateOf<Carry?>(null) }
    val lineBounds = remember { HashMap<String, Rect>() }
    val shown = groupOrder + groups.filter { it.lastFixed }.map { it.key }
    val radius = SkUi.dp(SkSize.FILTER_PANEL_RADIUS)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp).clip(RoundedCornerShape(radius)).background(SkUi.color(SkRole.FILTER_GROUND))
            .border(SkUi.dp(SkSize.FILTER_PANEL), SkUi.color(SkRole.FILTER_PANEL), RoundedCornerShape(radius)).padding(vertical = 6.dp),
    ) {
        shown.forEach { gk ->
            val group = byKey[gk] ?: return@forEach
            key(gk) {
                val lifted = lines?.key == gk
                val c = lines
                Row(
                    Modifier.fillMaxWidth().zIndex(if (lifted) 1f else 0f).graphicsLayer { if (lifted && c != null) translationY = c.pointer.y - c.grab.y - c.slot.y },
                    verticalAlignment = if (wide) Alignment.Top else Alignment.CenterVertically,
                ) {
                    // The heading: carried up or down it moves the whole line; held it says what the group is.
                    Row(
                        Modifier.width(118.dp).padding(start = 10.dp, top = if (wide) 9.dp else 0.dp).carried(gk, lineBounds, { lines }, { lines = it }, fixed = group.lastFixed, haptic = haptic,
                            onTap = {}, onHold = { Hint.show(group.name, group.help, onOpenUi) },
                            onMove = { at -> groupOrder = reorderedLines(groupOrder, gk, at, lineBounds) },
                            onDrop = { SkUi.setFilter("${screen}_groups", groupOrder.joinToString(",")) }),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(group.icon, null, tint = group.color, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(group.name, color = group.color, fontSize = note.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                    }
                    GroupChips(screen, group, wide, rowBottom, onOpenUi, Modifier.weight(1f))
                }
            }
        }
        // The foot: the size, one dim line of help, and “Clear filters”.
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            val sizeName = stringResource(if (wide) R.string.filter_less else R.string.filter_wide)
            val sizeHelp = stringResource(if (wide) R.string.help_filter_less else R.string.help_filter_wide)
            ChipFace(
                FChip("size", sizeName, if (wide) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, SkUi.color(SkRole.FILTER_BASE), false, help = sizeHelp, tap = {}),
                modifier = Modifier.pointerInput(wide) { detectTapGestures(onTap = { wide = !wide; SkUi.setFilter("${screen}_wide", if (wide) "1" else null) }, onLongPress = { Hint.show(sizeName, sizeHelp, onOpenUi) }) },
            )
            Text(stringResource(R.string.filter_drag_help), color = SkUi.color(SkRole.FILTER_HELP), fontSize = (note - 2).sp, maxLines = 2, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
            val clear = stringResource(R.string.filter_clear)
            val clearHelp = stringResource(R.string.help_filter_clear)
            val clearNow by rememberUpdatedState(onClearFilters)
            ChipFace(
                FChip("clear", clear, Icons.Rounded.Close, SkUi.color(SkRole.FILTER_BASE), false, help = clearHelp, tap = {}),
                modifier = Modifier.pointerInput(Unit) { detectTapGestures(onTap = { clearNow() }, onLongPress = { Hint.show(clear, clearHelp, onOpenUi) }) },
            )
        }
    }
}

/** Where a carried group line belongs: it takes the place of the line it is over, among the movable ones. */
private fun reorderedLines(order: List<String>, key: String, at: Offset, bounds: Map<String, Rect>): List<String> {
    val target = order.firstOrNull { it != key && bounds[it]?.let { r -> at.y in r.top..r.bottom } == true } ?: return order
    val from = order.indexOf(key)
    val to = order.indexOf(target)
    val there = bounds.getValue(target)
    val passed = if (to > from) at.y >= there.center.y else at.y <= there.center.y
    if (!passed) return order
    return order.toMutableList().apply { removeAt(from); add(to, key) }
}

/** The chips of one group: on one line that scrolls sideways, or all of them wrapping; carried, they reorder within the group, and carried above the row they are pinned. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupChips(screen: String, group: FGroup, wide: Boolean, rowBottom: Float, onOpenUi: () -> Unit, modifier: Modifier) {
    val haptic = LocalHapticFeedback.current
    val keys = group.chips.map { it.key }
    val fixed = if (group.firstFixed) keys.firstOrNull() else null
    val name = "${screen}_order_${group.key}"
    var order by remember(name) { mutableStateOf(ordered(name, keys, fixed)) }
    LaunchedEffect(keys) { order = ordered(name, keys, fixed) }
    var carry by remember { mutableStateOf<Carry?>(null) }
    val bounds = remember { HashMap<String, Rect>() }
    val byKey = group.chips.associateBy { it.key }
    val bottom by rememberUpdatedState(rowBottom)
    val scroll = rememberScrollState()
    // On opening, the line shows its chosen chip.
    LaunchedEffect(wide) {
        if (!wide) {
            val chosen = order.firstOrNull { byKey[it]?.on == true } ?: return@LaunchedEffect
            val r = bounds[chosen] ?: return@LaunchedEffect
            val first = bounds[order.first()] ?: return@LaunchedEffect
            scroll.scrollTo((r.left - first.left - 40f).toInt().coerceAtLeast(0))
        }
    }
    val content: @Composable () -> Unit = {
        order.forEach { k ->
            val chip = byKey[k] ?: return@forEach
            key(k) {
                val lifted = carry?.key == k
                // The gesture is started once: it reads the chip and the row's end as they are now.
                val now by rememberUpdatedState(chip)
                Box(
                    Modifier.zIndex(if (lifted) 1f else 0f).carried(k, bounds, { carry }, { carry = it }, fixed = k == fixed, haptic = haptic,
                        onTap = { now.tap() }, onHold = { Hint.show(now.label, now.help, onOpenUi) },
                        onMove = { at -> if (at.y >= bottom) { val next = reordered(order, k, at, bounds); order = if (fixed != null) listOf(fixed) + next.filter { it != fixed } else next } },
                        onDrop = { at ->
                            if (at.y < bottom) pin(screen, k)
                            SkUi.setFilter(name, order.joinToString(","))
                        }),
                ) {
                    Floating(chip, carry?.takeIf { lifted })
                }
            }
        }
    }
    if (wide) FlowRow(modifier.padding(end = 8.dp, top = 6.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    else Row(modifier.horizontalScroll(scroll, enabled = carry == null).padding(end = 8.dp, top = 8.dp, bottom = 8.dp, start = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { content() }
}
