package shiroikuma.shashinsoji.ui

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import shiroikuma.shashinsoji.R
import shiroikuma.shashinsoji.core.Defect
import shiroikuma.shashinsoji.core.Rated

/** What the app says about its choice. Only what was measured is ever said. */
object Words {
    fun tag(defect: Defect): Int = when (defect) {
        Defect.EMPTY -> R.string.tag_empty
        Defect.BLURRED -> R.string.tag_blurred
        Defect.EYES -> R.string.tag_eyes
        Defect.SOFT -> R.string.tag_soft
        Defect.BLOWN -> R.string.tag_blown
        Defect.DARK -> R.string.tag_dark
        Defect.NOISY -> R.string.tag_noisy
        Defect.SMALL -> R.string.tag_small
    }

    private fun count(defect: Defect): Int = when (defect) {
        Defect.EMPTY -> R.plurals.explain_empty
        Defect.BLURRED -> R.plurals.explain_blurred
        Defect.EYES -> R.plurals.explain_eyes
        Defect.SOFT -> R.plurals.explain_soft
        Defect.BLOWN -> R.plurals.explain_blown
        Defect.DARK -> R.plurals.explain_dark
        Defect.NOISY -> R.plurals.explain_noisy
        Defect.SMALL -> R.plurals.explain_small
    }

    /** Why a photo is proposed to be kept: its place by sharpness, and what else speaks for it. */
    fun keeper(context: Context, rated: Rated, total: Int): String {
        val name = File(rated.shot.path).name
        var line = if (rated.sharpRank == 1) context.getString(R.string.explain_keep_sharpest, name, total) else context.getString(R.string.explain_keep_rank, name, rated.sharpRank, total)
        if (rated.bestExposed) line += context.getString(R.string.explain_also_exposed)
        if (rated.smiling) line += context.getString(R.string.explain_also_smile)
        if (rated.different) line += context.getString(R.string.explain_also_different)
        return line
    }

    /** What is wrong with those not proposed, counted by fault; a photo with several faults counts under its gravest. */
    fun others(context: Context, rejects: List<Rated>): List<String> {
        val res = context.resources
        val gravest = rejects.groupingBy { r -> Defect.entries.firstOrNull { it in r.defects } }.eachCount()
        val lines = Defect.entries.mapNotNull { d -> gravest[d]?.let { n -> res.getQuantityString(count(d), n, n) } }
        val sound = gravest[null]
        return if (sound == null) lines else lines + res.getQuantityString(R.plurals.explain_sound, sound, sound)
    }

    fun percent(share: Float): Int = Math.round(share * 100f).coerceIn(0, 100)

    /** A moment a photo was taken at; kept as if its wall clock showed UTC, and read back the same way. */
    fun moment(millis: Long, pattern: String = "yyyy-MM-dd HH:mm:ss"): String =
        SimpleDateFormat(pattern, Locale.ROOT).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(millis))

    /** A moment of the phone's own clock. */
    fun stamp(millis: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(Date(millis))

    /** From when to when a bundle was taken: one moment, a span within a day, or two days. */
    fun span(from: Long, to: Long): String = when {
        to - from < 1000 -> moment(from)
        moment(from, "yyyy-MM-dd") == moment(to, "yyyy-MM-dd") -> moment(from) + "–" + moment(to, "HH:mm:ss")
        else -> moment(from, "yyyy-MM-dd HH:mm") + " – " + moment(to, "yyyy-MM-dd HH:mm")
    }

    /** What sharpness was judged on, as a line under the explanation. */
    fun basis(subject: shiroikuma.shashinsoji.core.Kind?, salient: Boolean = false): Int = if (subject == null && salient) R.string.explain_basis_salient else when (subject) {
        shiroikuma.shashinsoji.core.Kind.ANIMAL -> R.string.explain_basis_animal
        shiroikuma.shashinsoji.core.Kind.PERSON -> R.string.explain_basis_person
        null -> R.string.explain_basis
    }

    /** The tag of a photo in which the bundle's subject was not found. */
    fun unfound(subject: shiroikuma.shashinsoji.core.Kind?): Int = if (subject == shiroikuma.shashinsoji.core.Kind.PERSON) R.string.tag_no_person else R.string.tag_no_animal
}
