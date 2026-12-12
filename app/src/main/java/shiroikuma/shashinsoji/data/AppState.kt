package shiroikuma.shashinsoji.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import shiroikuma.shashinsoji.core.GroupRule
import shiroikuma.shashinsoji.core.Weights
import shiroikuma.shashinsoji.sk.SkUi

/**
 * What the app remembers across closing, apart from what it measured: how photos are put together
 * and judged. One preferences file ("shiroikuma_shashinsoji"), mirrored into Compose state; it
 * travels in Export / Import as a whole.
 */
object AppState {
    /** How many photos of a bundle are proposed to be kept. */
    const val KEEP = "keep"

    /** 0 puts much together, 100 only what is nearly the same. */
    const val STRICTNESS = "strictness"

    /** The pause, in minutes, after which photos are no longer compared. */
    const val SESSION_MINUTES = "session_minutes"

    /** Photos taken within this many seconds need to look less alike to be put together. */
    const val BURST_SECONDS = "burst_seconds"

    /** The directories below the chosen one are read too. */
    const val SUBDIRECTORIES = "subdirectories"

    /** Whole events are put together, where the default is shots of the same pose only. */
    const val WIDE = "wide"
    const val WEIGHT_SHARPNESS = "weight_sharpness"
    const val WEIGHT_EXPOSURE = "weight_exposure"
    const val WEIGHT_NOISE = "weight_noise"
    const val WEIGHT_SIZE = "weight_size"

    /** The app learns from corrections; on unless switched off. */
    const val LEARN = "learn"

    /** Corrections made before this moment are not learned from: set by "Forget what was learned". */
    const val LEARN_SINCE = "learn_since"
    private const val LEARNED = "learned_"

    /** How many corrected bundles were found the last time the app learned. */
    const val LEARNED_FROM = "learned_from"

    /** How many photos stand side by side in a bundle. */
    const val COLUMNS = "columns"

    /** How the bundles of the overview are ordered: 0 the one with most to gain first, 1 the oldest first, 2 the newest first. */
    const val ORDER = "order"

    /** What the bundles of the overview are grouped by: 0 nothing, 1 the year, 2 the month, 3 the day. */
    const val GROUPS = "groups"

    /** The directory the chooser was left in. */
    const val LAST_PLACE = "last_place"

    val defaults = mapOf(KEEP to 2, STRICTNESS to 50, SESSION_MINUTES to 5, BURST_SECONDS to 4, WEIGHT_SHARPNESS to 60, WEIGHT_EXPOSURE to 20, WEIGHT_NOISE to 10, WEIGHT_SIZE to 10, COLUMNS to 3, ORDER to 0, GROUPS to 0)

    private var prefs: SharedPreferences? = null
    private val values = mutableStateMapOf<String, Any>()

    /** Raised by every change of what the bundles are made and judged by. */
    var ruleRevision by mutableIntStateOf(0)
        private set

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(SkUi.APP_PREFS, Context.MODE_PRIVATE)
        prefs = p
        p.all.forEach { (k, v) -> if (v != null) values[k] = v }
    }

    fun bool(key: String, default: Boolean): Boolean = values[key] as? Boolean ?: default
    fun int(key: String): Int = values[key] as? Int ?: defaults.getValue(key)
    fun string(key: String, default: String = ""): String = values[key] as? String ?: default

    fun set(key: String, value: Boolean) { values[key] = value; prefs?.edit()?.putBoolean(key, value)?.apply(); if (key != SUBDIRECTORIES) ruleRevision++ }
    fun set(key: String, value: Int) { values[key] = value; prefs?.edit()?.putInt(key, value)?.apply(); if (key != COLUMNS && key != ORDER && key != GROUPS) ruleRevision++ }
    fun set(key: String, value: String) { values[key] = value; prefs?.edit()?.putString(key, value)?.apply() }

    val keep: Int get() = int(KEEP).coerceIn(1, 9)
    val rule: GroupRule get() = GroupRule(int(STRICTNESS), int(SESSION_MINUTES) * 60_000L, int(BURST_SECONDS) * 1_000L, bool(WIDE, false))
    /** The weights as they are set by hand: where learning starts. */
    val setWeights: Weights get() = Weights(int(WEIGHT_SHARPNESS), int(WEIGHT_EXPOSURE), int(WEIGHT_NOISE), int(WEIGHT_SIZE))

    /** The weights that were learned from corrections; null where nothing was learned yet. */
    val learnedWeights: Weights? get() {
        val s = values[LEARNED + "sharpness"] as? Int ?: return null
        return Weights(s, values[LEARNED + "exposure"] as? Int ?: return null, values[LEARNED + "noise"] as? Int ?: return null, values[LEARNED + "size"] as? Int ?: return null)
    }

    val learnedFrom: Int get() = values[LEARNED_FROM] as? Int ?: 0

    /** The weights the bundles are judged by: the learned ones where there are any and learning is on. */
    val weights: Weights get() = (if (bool(LEARN, true)) learnedWeights else null) ?: setWeights

    /** Writes down what was learned from [from] corrected bundles — [weights], or nothing yet. Open bundles keep their proposals; the next ones are judged by it. */
    fun learned(weights: Weights?, from: Int) {
        val edit = prefs?.edit()
        val parts = listOf("sharpness" to weights?.sharpness, "exposure" to weights?.exposure, "noise" to weights?.noise, "size" to weights?.size)
        parts.forEach { (name, value) -> if (value == null) { values.remove(LEARNED + name); edit?.remove(LEARNED + name) } else { values[LEARNED + name] = value; edit?.putInt(LEARNED + name, value) } }
        values[LEARNED_FROM] = from
        edit?.putInt(LEARNED_FROM, from)?.apply()
    }
}
