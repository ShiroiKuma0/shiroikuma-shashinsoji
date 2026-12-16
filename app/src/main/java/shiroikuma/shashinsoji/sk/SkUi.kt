package shiroikuma.shashinsoji.sk

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import shiroikuma.shashinsoji.R

/** The sections of the UI page a role, a measure or a font is set in. */
enum class SkGroup { FOUNDATION, TEXT, BUTTONS, SWITCHES, DIALOGS, MENUS, LISTS, BARS, TOASTS, FILTERS, BUNDLES, VIEWER, SECTION_ICONS }

/**
 * The role table. The two primaries and the colours that carry a meaning are written in [Sk], once,
 * and nowhere else in the app: everything the app draws reads a role.
 */
enum class SkRole(val key: String, val group: SkGroup, val default: Int, @StringRes val label: Int) {
    // Foundation
    ACCENT("accent", SkGroup.FOUNDATION, Sk.YELLOW, R.string.sk_role_accent),
    GROUND("ground", SkGroup.FOUNDATION, Sk.BLACK, R.string.sk_role_ground),
    SELECTED_GROUND("selected_ground", SkGroup.FOUNDATION, Sk.SELECTED, R.string.sk_role_selected_ground),
    SELECTED_TEXT("selected_text", SkGroup.FOUNDATION, Sk.YELLOW, R.string.sk_role_selected_text),
    WARNING("warning", SkGroup.FOUNDATION, Sk.RED, R.string.sk_role_warning),
    PROGRESS("progress", SkGroup.FOUNDATION, Sk.YELLOW, R.string.sk_role_progress),

    // Text
    TEXT_HEADING("text_heading", SkGroup.TEXT, Sk.YELLOW, R.string.sk_role_text_heading),
    TEXT_BODY("text_body", SkGroup.TEXT, Sk.YELLOW, R.string.sk_role_text_body),
    TEXT_NOTE("text_note", SkGroup.TEXT, Sk.DIM_GOLD, R.string.sk_role_text_note),
    TEXT_UNSET("text_unset", SkGroup.TEXT, Sk.RED, R.string.sk_role_text_unset),
    FIELD_FRAME("field_frame", SkGroup.TEXT, Sk.YELLOW, R.string.sk_role_field_frame),
    FIELD_TEXT("field_text", SkGroup.TEXT, Sk.YELLOW, R.string.sk_role_field_text),
    FIELD_CURSOR("field_cursor", SkGroup.TEXT, Sk.YELLOW, R.string.sk_role_field_cursor),
    SELECTION_HANDLE("selection_handle", SkGroup.TEXT, Sk.YELLOW, R.string.sk_role_selection_handle),

    // Buttons
    PILL_FRAME("pill_frame", SkGroup.BUTTONS, Sk.YELLOW, R.string.sk_role_pill_frame),
    PILL_TEXT("pill_text", SkGroup.BUTTONS, Sk.YELLOW, R.string.sk_role_pill_text),
    PILL_GROUND("pill_ground", SkGroup.BUTTONS, Sk.BLACK, R.string.sk_role_pill_ground),
    PILL_DESTRUCTIVE("pill_destructive", SkGroup.BUTTONS, Sk.RED, R.string.sk_role_pill_destructive),
    ICON_BUTTON("icon_button", SkGroup.BUTTONS, Sk.YELLOW, R.string.sk_role_icon_button),

    // Switches and selection marks
    SWITCH_ON("switch_on", SkGroup.SWITCHES, Sk.YELLOW, R.string.sk_role_switch_on),
    SWITCH_OFF("switch_off", SkGroup.SWITCHES, Sk.SWITCH_OFF, R.string.sk_role_switch_off),
    MARK_ON("mark_on", SkGroup.SWITCHES, Sk.YELLOW, R.string.sk_role_mark_on),
    MARK_OFF("mark_off", SkGroup.SWITCHES, Sk.SWITCH_OFF, R.string.sk_role_mark_off),
    CHIP_ON("chip_on", SkGroup.SWITCHES, Sk.YELLOW, R.string.sk_role_chip_on),
    CHIP_OFF("chip_off", SkGroup.SWITCHES, Sk.SWITCH_OFF, R.string.sk_role_chip_off),
    CHIP_GROUND("chip_ground", SkGroup.SWITCHES, Sk.BLACK, R.string.sk_role_chip_ground),
    SLIDER_ACTIVE("slider_active", SkGroup.SWITCHES, Sk.YELLOW, R.string.sk_role_slider_active),
    SLIDER_TRACK("slider_track", SkGroup.SWITCHES, Sk.SWITCH_OFF, R.string.sk_role_slider_track),

    // Dialogs
    DIALOG_GROUND("dialog_ground", SkGroup.DIALOGS, Sk.BLACK, R.string.sk_role_dialog_ground),
    DIALOG_FRAME("dialog_frame", SkGroup.DIALOGS, Sk.YELLOW, R.string.sk_role_dialog_frame),
    DIALOG_TITLE("dialog_title", SkGroup.DIALOGS, Sk.YELLOW, R.string.sk_role_dialog_title),
    DIALOG_TEXT("dialog_text", SkGroup.DIALOGS, Sk.YELLOW, R.string.sk_role_dialog_text),

    // Menus
    MENU_GROUND("menu_ground", SkGroup.MENUS, Sk.BLACK, R.string.sk_role_menu_ground),
    MENU_FRAME("menu_frame", SkGroup.MENUS, Sk.YELLOW, R.string.sk_role_menu_frame),
    MENU_LABEL("menu_label", SkGroup.MENUS, Sk.YELLOW, R.string.sk_role_menu_label),
    MENU_DIVIDER("menu_divider", SkGroup.MENUS, Sk.DARK_ACCENT, R.string.sk_role_menu_divider),
    ICON_VIEW("icon_view", SkGroup.MENUS, Sk.YELLOW, R.string.sk_role_icon_view),
    ICON_CALL("icon_call", SkGroup.MENUS, Sk.GREEN, R.string.sk_role_icon_call),
    ICON_MESSAGE("icon_message", SkGroup.MENUS, Sk.HEAVY_BLUE, R.string.sk_role_icon_message),
    ICON_CONTACT("icon_contact", SkGroup.MENUS, Sk.LIGHT_BLUE, R.string.sk_role_icon_contact),
    ICON_SHARE("icon_share", SkGroup.MENUS, Sk.ORANGE, R.string.sk_role_icon_share),
    ICON_BLOCK("icon_block", SkGroup.MENUS, Sk.ROSE, R.string.sk_role_icon_block),
    ICON_DELETE("icon_delete", SkGroup.MENUS, Sk.RED, R.string.sk_role_icon_delete),

    // Lists, cards and the page's own lines
    CARD_GROUND("card_ground", SkGroup.LISTS, Sk.BLACK, R.string.sk_role_card_ground),
    CARD_FRAME("card_frame", SkGroup.LISTS, Sk.YELLOW, R.string.sk_role_card_frame),
    LIST_PRIMARY("list_primary", SkGroup.LISTS, Sk.YELLOW, R.string.sk_role_list_primary),
    LIST_SECONDARY("list_secondary", SkGroup.LISTS, Sk.DIM_GOLD, R.string.sk_role_list_secondary),
    LIST_DIVIDER("list_divider", SkGroup.LISTS, Sk.DARK_ACCENT, R.string.sk_role_list_divider),
    ROW_RULE("row_rule", SkGroup.LISTS, Sk.DIM_GOLD, R.string.sk_role_row_rule),
    CHIP_FRAME("chip_frame", SkGroup.LISTS, Sk.YELLOW, R.string.sk_role_chip_frame),
    CHIP_TEXT("chip_text", SkGroup.LISTS, Sk.YELLOW, R.string.sk_role_chip_text),

    // Bars: the system's two, and the title bar of a page
    BAR_STATUS("bar_status", SkGroup.BARS, Sk.BLACK, R.string.sk_role_bar_status),
    BAR_NAVIGATION("bar_navigation", SkGroup.BARS, Sk.BLACK, R.string.sk_role_bar_navigation),
    BAR_TOP_GROUND("bar_top_ground", SkGroup.BARS, Sk.BLACK, R.string.sk_role_bar_top_ground),
    BAR_TOP_TITLE("bar_top_title", SkGroup.BARS, Sk.YELLOW, R.string.sk_role_bar_top_title),

    // Toasts
    TOAST_GROUND("toast_ground", SkGroup.TOASTS, Sk.BLACK, R.string.sk_role_toast_ground),
    TOAST_FRAME("toast_frame", SkGroup.TOASTS, Sk.YELLOW, R.string.sk_role_toast_frame),
    TOAST_TEXT("toast_text", SkGroup.TOASTS, Sk.YELLOW, R.string.sk_role_toast_text),

    // Filters: the search field's count, the share bar, the filter row and what unfolds under it
    FILTER_GROUND("filter_ground", SkGroup.FILTERS, Sk.BLACK, R.string.sk_role_filter_ground),
    FILTER_BASE("filter_base", SkGroup.FILTERS, Sk.YELLOW, R.string.sk_role_filter_base),
    FILTER_GROUPS("filter_groups", SkGroup.FILTERS, Sk.LIGHT_BLUE, R.string.sk_role_filter_groups),
    FILTER_TEXT("filter_text", SkGroup.FILTERS, Sk.YELLOW, R.string.sk_role_filter_text),
    FILTER_TEXT_OFF("filter_text_off", SkGroup.FILTERS, Sk.DIM_GOLD, R.string.sk_role_filter_text_off),
    FILTER_COUNT("filter_count", SkGroup.FILTERS, Sk.YELLOW, R.string.sk_role_filter_count),
    FILTER_TOTAL("filter_total", SkGroup.FILTERS, Sk.DIM_GOLD, R.string.sk_role_filter_total),
    FILTER_PANEL("filter_panel", SkGroup.FILTERS, Sk.YELLOW, R.string.sk_role_filter_panel),
    FILTER_HELP("filter_help", SkGroup.FILTERS, Sk.DIM_GOLD, R.string.sk_role_filter_help),
    FILTER_BADGE_GROUND("filter_badge_ground", SkGroup.FILTERS, Sk.YELLOW, R.string.sk_role_filter_badge_ground),
    FILTER_BADGE_TEXT("filter_badge_text", SkGroup.FILTERS, Sk.BLACK, R.string.sk_role_filter_badge_text),

    // ---- The app's own surfaces. A new surface gets its group in SkGroup, its roles here and its
    // ---- section on the UI page in the same change.

    // The bundles: their covers on the overview, and the photos of one bundle
    THUMB_PLACEHOLDER("thumb_placeholder", SkGroup.BUNDLES, Sk.FAINT, R.string.sk_role_thumb_placeholder),
    COVER_FRAME("cover_frame", SkGroup.BUNDLES, Sk.YELLOW, R.string.sk_role_cover_frame),
    COVER_COUNT("cover_count", SkGroup.BUNDLES, Sk.YELLOW, R.string.sk_role_cover_count),
    COVER_GAIN("cover_gain", SkGroup.BUNDLES, Sk.DIM_GOLD, R.string.sk_role_cover_gain),
    COVER_LABEL_GROUND("cover_label_ground", SkGroup.BUNDLES, Sk.BLACK, R.string.sk_role_cover_label_ground),
    MARK_TIE("mark_tie", SkGroup.BUNDLES, Sk.ORANGE, R.string.sk_role_mark_tie),
    MARK_SURE("mark_sure", SkGroup.BUNDLES, Sk.GREEN, R.string.sk_role_mark_sure),
    KEEP_FRAME("keep_frame", SkGroup.BUNDLES, Sk.YELLOW, R.string.sk_role_keep_frame),
    KEEP_MARK("keep_mark", SkGroup.BUNDLES, Sk.YELLOW, R.string.sk_role_keep_mark),
    REJECT_VEIL("reject_veil", SkGroup.BUNDLES, Sk.BLACK, R.string.sk_role_reject_veil),
    REJECT_MARK("reject_mark", SkGroup.BUNDLES, Sk.RED, R.string.sk_role_reject_mark),
    PICK_MARK("pick_mark", SkGroup.BUNDLES, Sk.ORANGE, R.string.sk_role_pick_mark),
    TAG_GROUND("tag_ground", SkGroup.BUNDLES, Sk.BLACK, R.string.sk_role_tag_ground),
    TAG_TEXT("tag_text", SkGroup.BUNDLES, Sk.YELLOW, R.string.sk_role_tag_text),
    EXPLAIN_TEXT("explain_text", SkGroup.BUNDLES, Sk.YELLOW, R.string.sk_role_explain_text),
    EXPLAIN_NOTE("explain_note", SkGroup.BUNDLES, Sk.DIM_GOLD, R.string.sk_role_explain_note),
    PATH_TEXT("path_text", SkGroup.BUNDLES, Sk.DIM_GOLD, R.string.sk_role_path_text),

    // The viewer of single photos
    VIEWER_GROUND("viewer_ground", SkGroup.VIEWER, Sk.BLACK, R.string.sk_role_viewer_ground),
    VIEWER_COUNT("viewer_count", SkGroup.VIEWER, Sk.YELLOW, R.string.sk_role_viewer_count),
    VIEWER_NOTE("viewer_note", SkGroup.VIEWER, Sk.DIM_GOLD, R.string.sk_role_viewer_note),

    // Section icons: what kind of thing a section of the page is
    SEC_BASE("sec_base", SkGroup.SECTION_ICONS, Sk.YELLOW, R.string.sk_role_sec_base),
    SEC_CONTROLS("sec_controls", SkGroup.SECTION_ICONS, Sk.GREEN, R.string.sk_role_sec_controls),
    SEC_WORDS("sec_words", SkGroup.SECTION_ICONS, Sk.LIGHT_BLUE, R.string.sk_role_sec_words),
    SEC_FRAME("sec_frame", SkGroup.SECTION_ICONS, Sk.HEAVY_BLUE, R.string.sk_role_sec_frame),
    SEC_REACH("sec_reach", SkGroup.SECTION_ICONS, Sk.ORANGE, R.string.sk_role_sec_reach),
    SEC_WARN("sec_warn", SkGroup.SECTION_ICONS, Sk.RED, R.string.sk_role_sec_warn),
    SEC_FLASH("sec_flash", SkGroup.SECTION_ICONS, Sk.ROSE, R.string.sk_role_sec_flash),
}

/** How a measure is counted and shown. */
enum class SkUnit { DP_HUNDREDTHS, DP, SP, PERCENT, WEIGHT }

/** Every measure the page sets with a slider. Frame widths go down to 0. */
enum class SkSize(val key: String, val group: SkGroup, val default: Int, val min: Int, val max: Int, val step: Int, val unit: SkUnit, @StringRes val label: Int) {
    TEXT_SCALE("text_scale", SkGroup.TEXT, 100, 70, 160, 5, SkUnit.PERCENT, R.string.sk_size_text_scale),
    TEXT_WEIGHT("text_weight", SkGroup.TEXT, 400, 100, 900, 100, SkUnit.WEIGHT, R.string.sk_size_text_weight),
    HEADING_SIZE("heading_size", SkGroup.TEXT, 20, 12, 36, 1, SkUnit.SP, R.string.sk_size_heading_size),
    HEADING_WEIGHT("heading_weight", SkGroup.TEXT, 700, 100, 900, 100, SkUnit.WEIGHT, R.string.sk_size_heading_weight),
    LABEL_SIZE("label_size", SkGroup.TEXT, 16, 10, 28, 1, SkUnit.SP, R.string.sk_size_label_size),
    NOTE_SIZE("note_size", SkGroup.TEXT, 13, 8, 24, 1, SkUnit.SP, R.string.sk_size_note_size),

    PILL_MAIN("pill_main", SkGroup.BUTTONS, 300, 0, 800, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_pill_main),
    PILL_REGULAR("pill_regular", SkGroup.BUTTONS, 125, 0, 800, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_pill_regular),
    PILL_ROUNDNESS("pill_roundness", SkGroup.BUTTONS, 100, 0, 100, 5, SkUnit.PERCENT, R.string.sk_size_pill_roundness),

    SWITCH_OUTLINE("switch_outline", SkGroup.SWITCHES, 200, 0, 600, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_switch_outline),

    DIALOG_FRAME("dialog_frame_width", SkGroup.DIALOGS, 125, 0, 800, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_dialog_frame),
    DIALOG_RADIUS("dialog_radius", SkGroup.DIALOGS, 20, 0, 40, 1, SkUnit.DP, R.string.sk_size_dialog_radius),

    MENU_FRAME("menu_frame_width", SkGroup.MENUS, 125, 0, 800, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_menu_frame),

    CARD_FRAME("card_frame_width", SkGroup.LISTS, 125, 0, 800, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_card_frame),
    CARD_RADIUS("card_radius", SkGroup.LISTS, 20, 0, 40, 1, SkUnit.DP, R.string.sk_size_card_radius),
    DIVIDER("divider_width", SkGroup.LISTS, 100, 0, 400, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_divider),
    INDENT("indent", SkGroup.LISTS, 28, 8, 56, 2, SkUnit.DP, R.string.sk_size_indent),
    ROW_PADDING("row_padding", SkGroup.LISTS, 2, 0, 16, 1, SkUnit.DP, R.string.sk_size_row_padding),
    GROUP_SPACING("group_spacing", SkGroup.LISTS, 14, 0, 40, 1, SkUnit.DP, R.string.sk_size_group_spacing),

    TOAST_FRAME("toast_frame_width", SkGroup.TOASTS, 125, 0, 800, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_toast_frame),

    FILTER_ON("filter_on_width", SkGroup.FILTERS, 300, 0, 800, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_filter_on),
    FILTER_OFF("filter_off_width", SkGroup.FILTERS, 125, 0, 800, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_filter_off),
    FILTER_GLOW("filter_glow", SkGroup.FILTERS, 6, 0, 16, 1, SkUnit.DP, R.string.sk_size_filter_glow),
    FILTER_BAR("filter_bar", SkGroup.FILTERS, 5, 2, 16, 1, SkUnit.DP, R.string.sk_size_filter_bar),
    FILTER_BAR_CHOSEN("filter_bar_chosen", SkGroup.FILTERS, 9, 2, 20, 1, SkUnit.DP, R.string.sk_size_filter_bar_chosen),
    FILTER_BAR_DIM("filter_bar_dim", SkGroup.FILTERS, 38, 0, 100, 2, SkUnit.PERCENT, R.string.sk_size_filter_bar_dim),
    FILTER_SEGMENT_MIN("filter_segment_min", SkGroup.FILTERS, 14, 4, 40, 1, SkUnit.DP, R.string.sk_size_filter_segment_min),
    FILTER_PANEL("filter_panel_width", SkGroup.FILTERS, 125, 0, 800, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_filter_panel),
    FILTER_PANEL_RADIUS("filter_panel_radius", SkGroup.FILTERS, 14, 0, 30, 1, SkUnit.DP, R.string.sk_size_filter_panel_radius),

    COVER_WIDTH("cover_width", SkGroup.BUNDLES, 150, 90, 320, 10, SkUnit.DP, R.string.sk_size_cover_width),
    COVER_FRAME("cover_frame_width", SkGroup.BUNDLES, 125, 0, 800, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_cover_frame),
    KEEP_FRAME("keep_frame_width", SkGroup.BUNDLES, 400, 0, 800, 25, SkUnit.DP_HUNDREDTHS, R.string.sk_size_keep_frame),
    REJECT_VEIL("reject_veil_strength", SkGroup.BUNDLES, 55, 0, 90, 5, SkUnit.PERCENT, R.string.sk_size_reject_veil),
    THUMB_GAP("thumb_gap", SkGroup.BUNDLES, 3, 0, 16, 1, SkUnit.DP, R.string.sk_size_thumb_gap),
}

/** The settable fonts. A value is an id of [SkFonts]. */
enum class SkFont(val key: String, @StringRes val label: Int, val default: String = SkFonts.SYSTEM) {
    TEXT("text", R.string.sk_font_text),
    HEADING("heading", R.string.sk_font_heading),
}

/** The values written once: the two primaries, and the colours that carry a meaning. */
object Sk {
    const val YELLOW = 0xFFFFFF00.toInt()
    const val BLACK = 0xFF000000.toInt()
    const val DIM_GOLD = 0xFFC8C800.toInt()
    const val DARK_ACCENT = 0xFFB3B300.toInt()
    const val SWITCH_OFF = 0xFF8C8C00.toInt()
    const val SELECTED = 0xFF333300.toInt()
    const val RED = 0xFFFF0000.toInt()
    const val GREEN = 0xFF00A550.toInt()
    const val LIGHT_BLUE = 0xFF00B0FF.toInt()
    const val HEAVY_BLUE = 0xFF0066FF.toInt()
    const val ORANGE = 0xFFFF8000.toInt()
    const val ROSE = 0xFFFF3D7F.toInt()
    const val FAINT = 0xFF1C1C00.toInt()
    const val OLIVE = 0xFF5C5C00.toInt()
}

/**
 * The store behind the UI page: every role, measure and font, the page's own arrangement and the
 * app's language, in one preferences file ("shiroikuma_ui"), mirrored into Compose state so that
 * a change is drawn at once.
 */
object SkUi {
    const val PREFS = "shiroikuma_ui"

    /** The app's own state — the open tab, each tab's view, clocks — lives in a file of its own. */
    const val APP_PREFS = "shiroikuma_shashinsoji"

    private const val RECENT = "recent_colors"
    private const val ORDER = "section_order"
    private const val OPEN = "sections_open"
    const val LANGUAGE = "app_language"
    private const val EXPORT_DIR = "export_dir"
    private const val DIAG_KEEP_DAYS = "diag_keep_days"
    private const val RECENT_MAX = 12

    /** The longest the diagnostics are kept for when a limit is set; 0 keeps everything. */
    const val DIAG_KEEP_MAX = 90

    private var prefs: SharedPreferences? = null
    private val colors = mutableStateMapOf<SkRole, Int>()
    private val sizes = mutableStateMapOf<SkSize, Int>()
    private val fonts = mutableStateMapOf<SkFont, String>()

    /** The filters of every screen: what is open, the order of chips and groups, what is pinned ([FILTER] keys). */
    private val filters = mutableStateMapOf<String, String>()
    private const val FILTER = "flt_"

    /** Bumped by every change: what a theme built from the roles is remembered against. */
    var revision by mutableIntStateOf(0)
        private set

    /** Bumped when a font file is imported or removed. */
    var fontRevision by mutableIntStateOf(0)
        private set

    var recentColors by mutableStateOf<List<Int>>(emptyList())
        private set
    var sectionOrder by mutableStateOf<List<String>>(emptyList())
        private set
    var openSections by mutableStateOf<Set<String>>(emptySet())
        private set

    /** The backup directory, as the tree address the system's directory picker gave; empty while none is set. */
    var exportDir by mutableStateOf("")
        private set

    /** For how many days recorded diagnostics are kept; 0 keeps everything. */
    var diagKeepDays by mutableIntStateOf(0)
        private set

    fun storeExportDir(tree: String) {
        exportDir = tree
        prefs?.edit()?.putString(EXPORT_DIR, tree)?.apply()
    }

    fun storeDiagKeepDays(days: Int) {
        val v = days.coerceIn(0, DIAG_KEEP_MAX)
        diagKeepDays = v
        prefs?.edit()?.putInt(DIAG_KEEP_DAYS, v)?.apply()
    }

    /** Safe to call from anywhere, any number of times; the roles answer with their defaults before it. */
    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        load()
    }

    private fun load() {
        val p = prefs ?: return
        colors.clear(); sizes.clear(); fonts.clear()
        SkRole.entries.forEach { r -> if (p.contains("c_${r.key}")) colors[r] = p.getInt("c_${r.key}", r.default) }
        SkSize.entries.forEach { s -> if (p.contains("s_${s.key}")) sizes[s] = p.getInt("s_${s.key}", s.default).coerceIn(s.min, s.max) }
        SkFont.entries.forEach { f -> p.getString("f_${f.key}", null)?.let { fonts[f] = it } }
        recentColors = csv(p.getString(RECENT, "")).mapNotNull { it.toLongOrNull(16)?.toInt() }
        sectionOrder = csv(p.getString(ORDER, ""))
        openSections = csv(p.getString(OPEN, "")).toSet()
        filters.clear()
        p.all.forEach { (k, v) -> if (k.startsWith(FILTER) && v is String) filters[k] = v }
        exportDir = p.getString(EXPORT_DIR, "").orEmpty()
        diagKeepDays = p.getInt(DIAG_KEEP_DAYS, 0).coerceIn(0, DIAG_KEEP_MAX)
        revision++
    }

    private fun csv(s: String?): List<String> = s.orEmpty().split(',').filter { it.isNotBlank() }

    fun argb(role: SkRole): Int = colors[role] ?: role.default
    fun color(role: SkRole): Color = Color(argb(role))
    fun isSet(role: SkRole): Boolean = role in colors

    fun setColor(role: SkRole, argb: Int) {
        colors[role] = argb
        prefs?.edit()?.putInt("c_${role.key}", argb)?.apply()
        revision++
    }

    fun resetColor(role: SkRole) {
        colors.remove(role)
        prefs?.edit()?.remove("c_${role.key}")?.apply()
        revision++
    }

    fun resetAllColors() {
        val e = prefs?.edit()
        SkRole.entries.forEach { e?.remove("c_${it.key}") }
        e?.apply()
        colors.clear()
        revision++
    }

    fun size(size: SkSize): Int = sizes[size] ?: size.default

    /** [size] in dp, for the measures counted in dp or hundredths of one. */
    fun dp(size: SkSize): Dp = if (size.unit == SkUnit.DP_HUNDREDTHS) (size(size) / 100f).dp else size(size).dp

    fun setSize(size: SkSize, value: Int) {
        val v = value.coerceIn(size.min, size.max)
        sizes[size] = v
        prefs?.edit()?.putInt("s_${size.key}", v)?.apply()
        revision++
    }

    fun resetSize(size: SkSize) {
        sizes.remove(size)
        prefs?.edit()?.remove("s_${size.key}")?.apply()
        revision++
    }

    fun font(font: SkFont): String = fonts[font] ?: font.default

    fun setFont(font: SkFont, id: String) {
        fonts[font] = id
        prefs?.edit()?.putString("f_${font.key}", id)?.apply()
        revision++
    }

    fun fontsChanged() { fontRevision++; revision++ }

    /** Remembers [argb] as the colour chosen last: the one-tap boxes above the sliders. */
    fun rememberColor(argb: Int) {
        val next = (listOf(argb) + recentColors.filter { it != argb }).take(RECENT_MAX)
        recentColors = next
        prefs?.edit()?.putString(RECENT, next.joinToString(",") { Integer.toHexString(it) })?.apply()
    }

    fun storeSectionOrder(order: List<String>) {
        sectionOrder = order
        prefs?.edit()?.putString(ORDER, order.joinToString(","))?.apply()
    }

    fun resetSectionOrder() {
        sectionOrder = emptyList()
        prefs?.edit()?.remove(ORDER)?.apply()
    }

    fun setSectionOpen(key: String, open: Boolean) {
        val next = if (open) openSections + key else openSections - key
        openSections = next
        prefs?.edit()?.putString(OPEN, next.joinToString(","))?.apply()
    }

    /** A setting of a screen's filters, by its name without [FILTER]; null where none is kept. */
    fun filter(name: String): String? = filters[FILTER + name]

    fun setFilter(name: String, value: String?) {
        val k = FILTER + name
        if (value == null) filters.remove(k) else filters[k] = value
        prefs?.edit()?.apply { if (value == null) remove(k) else putString(k, value) }?.apply()
    }

    /** The filter chips and groups of every screen back in the order they came in, none pinned; what is open stays. */
    fun resetFilterOrder() {
        val gone = filters.keys.filter { it.contains("_order") || it.endsWith("_pins") || it.endsWith("_groups") }
        val e = prefs?.edit()
        gone.forEach { filters.remove(it); e?.remove(it) }
        e?.apply()
    }

    var language: String
        get() = prefs?.getString(LANGUAGE, "").orEmpty()
        set(v) { prefs?.edit()?.putString(LANGUAGE, v)?.commit() }

    /** Everything back to what a new install shows; the app's language stays. */
    fun resetEverything() {
        val p = prefs ?: return
        val language = language
        // The backup directory stays too: it is a grant of this install, not a look.
        p.edit().clear().putString(LANGUAGE, language).putString(EXPORT_DIR, exportDir).commit()
        load()
    }

    /** The whole page as JSON, for the export. */
    fun toJson(): JSONObject = JSONObject().apply {
        val p = prefs ?: return@apply
        // The backup directory is a grant of this install and means nothing on another.
        p.all.forEach { (k, v) -> if (k != EXPORT_DIR && (v is Int || v is String)) put(k, v) }
    }

    /**
     * Takes a page exported by [toJson]. A file is not trusted: only the keys this build knows are
     * read, each with the type it is stored with.
     */
    fun fromJson(json: JSONObject) {
        val p = prefs ?: return
        val e = p.edit()
        SkRole.entries.forEach { r -> "c_${r.key}".let { k -> if (json.has(k)) (json.opt(k) as? Number)?.let { e.putInt(k, it.toInt()) } else e.remove(k) } }
        SkSize.entries.forEach { s -> "s_${s.key}".let { k -> if (json.has(k)) (json.opt(k) as? Number)?.let { e.putInt(k, it.toInt().coerceIn(s.min, s.max)) } else e.remove(k) } }
        SkFont.entries.forEach { f -> "f_${f.key}".let { k -> (json.opt(k) as? String)?.let { e.putString(k, it) } ?: e.remove(k) } }
        DIAG_KEEP_DAYS.let { k -> (json.opt(k) as? Number)?.let { e.putInt(k, it.toInt().coerceIn(0, DIAG_KEEP_MAX)) } ?: e.remove(k) }
        listOf(RECENT, ORDER, OPEN, LANGUAGE).forEach { k -> (json.opt(k) as? String)?.let { e.putString(k, it) } }
        // The filters: those of the file replace those kept here.
        p.all.keys.filter { it.startsWith(FILTER) }.forEach { e.remove(it) }
        json.keys().forEach { k -> if (k.startsWith(FILTER) && k.length < 80) (json.opt(k) as? String)?.let { e.putString(k, it.take(2000)) } }
        e.commit()
        load()
    }
}
