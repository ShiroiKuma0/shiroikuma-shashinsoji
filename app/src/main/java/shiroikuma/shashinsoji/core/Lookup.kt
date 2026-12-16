package shiroikuma.shashinsoji.core

import java.text.DateFormatSymbols
import java.text.Normalizer
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** What is known of one photo that the search can find it by. */
class Facts(
    val path: String,
    /** When it was taken, the wall clock of where it was counted as UTC ([Shot.taken]). */
    val taken: Long,
    /** The classes of COCO the finder is sure of. */
    val things: IntArray,
    /** Where its animals and people are ([Subjects]). */
    val subjects: FloatArray,
    /** The colours of the scene ([Measure.signature]). */
    val signature: FloatArray,
    /** What its faces show, where they were read. */
    val faces: FaceRead?,
    /** Where it was taken, where the file says so. */
    val where: Where?,
)

/**
 * The search over the bundles: every photo becomes a set of words — what the finder saw, the
 * colours, the faces, the place, the date, the file name — in English, Japanese and Czech at
 * once, so that whatever language a word is typed in finds the same photos. A bundle is found
 * when every word of the query matches a word of one of its photos.
 */
object Lookup {
    /** Lower case, without diacritics, wide and half-width forms made one, and without what is no letter or digit ("Hawaiʻi" → "hawaii"). */
    fun fold(text: String): String {
        val n = Normalizer.normalize(text, Normalizer.Form.NFKD).lowercase(Locale.ROOT)
        val out = StringBuilder(n.length)
        for (ch in n) {
            val type = Character.getType(ch)
            if (type == Character.NON_SPACING_MARK.toInt() || type == Character.COMBINING_SPACING_MARK.toInt()) continue
            // The spacing modifier letters: the ʻokina of Hawaiʻi, ʼ, ˈ.
            if (ch in 'ʰ'..'˿') continue
            if (Character.isLetterOrDigit(ch) || ch == 'ー') out.append(ch)
        }
        return out.toString()
    }

    /** The words of [text], each folded; empty ones left out. */
    fun words(text: String): List<String> = text.split(Regex("[\\s\\p{Punct}、。・／]+")).map(::fold).filter { it.isNotEmpty() }

    /** The words of a query: split at spaces only, so that “2025-11” stays one word, “202511”. */
    fun query(text: String): List<String> = text.split(Regex("[\\s、　]+")).map(::fold).filter { it.isNotEmpty() }

    private fun cjk(word: String): Boolean = word.any { it.code >= 0x3000 }

    /** Whether the query word [q] matches the photo word [w]: the same, or its beginning (four letters or more), or inside it in Japanese. */
    fun hit(q: String, w: String): Boolean = w == q || (q.length >= 4 && w.startsWith(q)) || (cjk(q) && w.contains(q))

    /** Whether every word of [query] matches one of [words]. */
    fun matches(query: List<String>, words: Collection<String>): Boolean = query.all { q -> words.any { hit(q, it) } }

    // ---- The vocabulary: each thing with its words in English, Japanese and Czech.

    /** The 80 classes of COCO, in the finder's order. */
    val THINGS: List<List<String>> = listOf(
        "person people persons human man woman 人 人物 člověk lidé osoba osoby",
        "bicycle bicycles bike bikes 自転車 kolo kola jízdní",
        "car cars auto automobile 車 自動車 クルマ auto auta automobil",
        "motorcycle motorcycles motorbike バイク オートバイ motorka motorky motocykl",
        "airplane airplanes plane planes aeroplane aircraft 飛行機 letadlo letadla",
        "bus buses バス autobus autobusy",
        "train trains railway 電車 列車 汽車 vlak vlaky",
        "truck trucks lorry トラック nákladní kamion",
        "boat boats ship ships 船 ボート loď lodě člun",
        "traffic light lights 信号 信号機 semafor",
        "fire hydrant 消火栓 hydrant",
        "stop sign 一時停止 標識 stopka značka",
        "parking meter パーキングメーター parkovací automat",
        "bench benches ベンチ lavička lavice",
        "bird birds 鳥 とり 小鳥 pták ptáci ptáček",
        "cat cats kitten kitty 猫 ねこ ネコ 子猫 kočka kočky kočku kotě koťata",
        "dog dogs puppy puppies 犬 いぬ イヌ 子犬 わんこ pes psi psa pejsek štěně štěňata",
        "horse horses pony 馬 うま kůň koně koníček",
        "sheep lamb 羊 ひつじ ovce jehně beran",
        "cow cows cattle 牛 うし kráva krávy dobytek",
        "elephant elephants 象 ゾウ slon sloni",
        "bear bears 熊 クマ くま medvěd medvědi",
        "zebra zebras シマウマ zebra zebry",
        "giraffe giraffes キリン žirafa žirafy",
        "backpack backpacks rucksack リュック バックパック batoh",
        "umbrella umbrellas 傘 かさ deštník",
        "handbag handbags bag purse ハンドバッグ 鞄 かばん kabelka taška",
        "tie necktie ネクタイ kravata",
        "suitcase suitcases luggage スーツケース kufr zavazadlo",
        "frisbee フリスビー frisbee",
        "skis ski skiing スキー lyže lyžování",
        "snowboard スノーボード snowboard",
        "ball sports ボール míč balón",
        "kite kites 凧 たこ drak",
        "baseball bat バット pálka",
        "baseball glove グローブ rukavice",
        "skateboard スケートボード skateboard",
        "surfboard surfing サーフボード surf",
        "tennis racket ラケット raketa",
        "bottle bottles 瓶 ボトル ペットボトル láhev lahev flaška",
        "wine glass glasses ワイングラス グラス sklenice sklenička víno",
        "cup cups mug coffee tea カップ コップ 茶碗 hrnek šálek",
        "fork forks フォーク vidlička",
        "knife knives ナイフ 包丁 nůž",
        "spoon spoons スプーン lžíce lžička",
        "bowl bowls 鉢 ボウル お椀 miska mísa",
        "banana bananas バナナ banán",
        "apple apples りんご リンゴ 林檎 jablko jablka",
        "sandwich sandwiches サンドイッチ sendvič",
        "orange oranges オレンジ みかん pomeranč",
        "broccoli ブロッコリー brokolice",
        "carrot carrots 人参 にんじん ニンジン mrkev",
        "hot dog ホットドッグ párek",
        "pizza ピザ pizza",
        "donut doughnut donuts ドーナツ kobliha donut",
        "cake cakes ケーキ dort koláč",
        "chair chairs 椅子 いす イス židle křeslo",
        "couch sofa sofas ソファ ソファー gauč pohovka",
        "plant plants potted flower 植木 鉢植え 観葉植物 植物 rostlina květina",
        "bed beds ベッド 寝台 postel",
        "table tables dining テーブル 食卓 stůl",
        "toilet toilets トイレ 便器 záchod toaleta",
        "tv television テレビ televize",
        "laptop notebook computer ノートパソコン パソコン notebook počítač",
        "mouse マウス myš",
        "remote control リモコン ovladač",
        "keyboard キーボード klávesnice",
        "phone cellphone smartphone mobile 携帯 スマホ 電話 telefon mobil",
        "microwave 電子レンジ mikrovlnka",
        "oven オーブン trouba",
        "toaster トースター topinkovač",
        "sink 流し シンク dřez umyvadlo",
        "refrigerator fridge 冷蔵庫 lednice lednička",
        "book books 本 ほん 書籍 kniha knihy",
        "clock clocks 時計 hodiny",
        "vase vases 花瓶 váza",
        "scissors はさみ 鋏 nůžky",
        "teddy bear toy ぬいぐるみ テディベア plyšák medvídek hračka",
        "hair drier dryer ドライヤー fén",
        "toothbrush 歯ブラシ kartáček",
    ).map(::words)

    private val ANIMAL = words("animal animals pet pets 動物 どうぶつ ペット zvíře zvířata zvířátko mazlíček")
    private val PEOPLE = THINGS[0]
    private val FACE = words("face faces 顔 かお obličej tvář tváře")
    private val SMILE = words("smile smiles smiling laugh laughing happy 笑顔 えがお 笑い 笑う 微笑み úsměv usměvavý smích smějící")
    private val CLOSED = words("eyes closed blink blinking 目 閉じ 目を閉じ まばたき oči zavřené zavřenýma mrknutí")

    /** The colours, each with the bins of [Measure.signature]'s hues it covers. */
    private class Colour(val bins: IntArray, val names: List<String>)
    private val COLOURS = listOf(
        Colour(intArrayOf(11, 0), words("red 赤 赤い あか červená červený červené rudá")),
        Colour(intArrayOf(1), words("orange オレンジ 橙 だいだい oranžová oranžový")),
        Colour(intArrayOf(2), words("yellow 黄 黄色 きいろ žlutá žlutý")),
        Colour(intArrayOf(3, 4), words("green 緑 みどり グリーン zelená zelený")),
        Colour(intArrayOf(5, 6), words("turquoise cyan teal 水色 シアン ターコイズ tyrkysová azurová")),
        Colour(intArrayOf(7, 8), words("blue 青 青い あお ブルー modrá modrý")),
        Colour(intArrayOf(9), words("purple violet 紫 むらさき fialová fialový")),
        Colour(intArrayOf(10), words("pink magenta ピンク 桃色 růžová růžový")),
    )
    private val GREY = words("grey gray monochrome 灰色 グレー モノクロ šedá šedivá")
    private val DARK = words("dark night 暗い 夜 tmavá tmavý tma noc")
    private val BRIGHT = words("bright light 明るい světlá světlý jasná")

    private const val HUES_AT = 4 * 4 * 3
    private const val HUES = 12
    private const val LEVELS = 6

    private val LANGUAGES = listOf(Locale.ENGLISH, Locale.JAPANESE, Locale.forLanguageTag("cs"))
    private val MONTHS: List<List<String>> = (0 until 12).map { m ->
        LANGUAGES.flatMap { l ->
            val s = DateFormatSymbols.getInstance(l)
            listOf(s.months[m], s.shortMonths[m])
        } + listOf("${m + 1}月") + czechMonthsGenitive[m]
    }.map { it.flatMap(::words).distinct() }
    private val WEEKDAYS: List<List<String>> = (1..7).map { d ->
        LANGUAGES.flatMap { l -> DateFormatSymbols.getInstance(l).let { listOf(it.weekdays[d], it.shortWeekdays[d]) } }.flatMap(::words).distinct()
    }

    /** “10. listopadu”: the form a Czech date takes. */
    private val czechMonthsGenitive get() = listOf("ledna", "února", "března", "dubna", "května", "června", "července", "srpna", "září", "října", "listopadu", "prosince").map { listOf(it) }

    /** Every word [facts] can be found by; [countries] gives the names of a country by its code, in every language. */
    fun of(facts: Facts, countries: (String) -> List<String>): Set<String> {
        val out = HashSet<String>()
        // The file name, whole and in its parts.
        val name = facts.path.substringAfterLast('/').substringBeforeLast('.')
        out += fold(name); out += words(name)
        // When it was taken.
        val c = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = facts.taken }
        val y = c.get(Calendar.YEAR); val m = c.get(Calendar.MONTH); val d = c.get(Calendar.DAY_OF_MONTH)
        out += "$y"; out += "%04d%02d".format(y, m + 1); out += "%04d%02d%02d".format(y, m + 1, d)
        out += "${y}年"; out += "${m + 1}月"; out += "${d}日"
        out += MONTHS[m]; out += WEEKDAYS[c.get(Calendar.DAY_OF_WEEK) - 1]
        // What the finder saw, and what the judging found of animals and people.
        facts.things.forEach { if (it in THINGS.indices) out += THINGS[it] }
        if (facts.things.any { it in 14..23 } || Subjects.has(facts.subjects, Kind.ANIMAL)) out += ANIMAL
        if (Subjects.has(facts.subjects, Kind.PERSON)) out += PEOPLE
        // The faces.
        facts.faces?.let { f ->
            if (f.seen > 0) out += FACE
            if (f.seen > 0 && f.smile >= 0.5f) out += SMILE
            if (f.closed > 0) out += CLOSED
        }
        // The colours.
        val s = facts.signature
        if (s.size >= HUES_AT + HUES + LEVELS) {
            val sum = (0 until HUES).sumOf { s[HUES_AT + it].toDouble() }
            if (sum < 0.5) out += GREY
            else COLOURS.forEach { col -> if (col.bins.sumOf { s[HUES_AT + it].toDouble() } / sum >= 0.25) out += col.names }
            val levels = HUES_AT + HUES
            if (s[levels] + s[levels + 1] >= 0.6f) out += DARK
            if (s[levels + LEVELS - 1] >= 0.4f) out += BRIGHT
        }
        // Where.
        facts.where?.let { w ->
            w.place.forEach { out += fold(it); out += words(it) }
            w.region.forEach { out += fold(it); out += words(it) }
            out += fold(w.country)
            countries(w.country).forEach { out += fold(it); out += words(it) }
        }
        out.remove("")
        return out
    }
}
