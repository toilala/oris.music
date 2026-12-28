package com.orismusic.client.lyrics

data class LyricWord(val startMs: Long, val text: String)
data class LyricLine(
    val timeMs: Long?,
    val text: String,
    val words: List<LyricWord>? = null,
    // {agent:v1}/{agent:v2} voice tags and {bg} background-vocal marks, when the source carries them
    val agent: String? = null,
    val isBackground: Boolean = false,
    // Latin-script reading of the line, filled in the pane when romanized lyrics are on
    val romanizedText: String? = null,
    // Translation of the line, filled in the pane when translated lyrics are on
    val translatedText: String? = null,
)
data class LyricCredit(val label: String, val url: String)
data class LyricsDocument(val source: String, val lines: List<LyricLine>, val credits: List<LyricCredit> = emptyList()) {
    val timed: Boolean get() = lines.any { it.timeMs != null }
}

/** Parse ordinary and repeated LRC timestamps without discarding untimed lyrics. */
fun readLrc(value: String): List<LyricLine> {
    val clock = Regex("\\[(\\d+):(\\d{2})(?:[.:](\\d{1,3}))?]")
    val offset = Regex("\\[offset:([+-]?\\d+)]", RegexOption.IGNORE_CASE)
        .find(value)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
    val output = mutableListOf<LyricLine>()
    value.lineSequence().forEach { raw ->
        val stamps = clock.findAll(raw).toList()
        val stripped = raw.replace(clock, "").replace(Regex("<\\d+:\\d{2}(?:[.:]\\d{1,3})?>"), "")
        val agent = Regex("\\{agent:([^}]+)\\}").find(stripped)?.groupValues?.get(1)
        val withoutAgent = stripped.replace(Regex("\\{agent:[^}]+\\}"), "")
        val isBackground = withoutAgent.trimStart().startsWith("{bg}")
        val text = withoutAgent.replace(Regex("\\{bg\\}"), "").trim()
        if (stamps.isEmpty()) {
            if (text.isNotBlank() && !text.startsWith("[")) output += LyricLine(null, text, agent = agent, isBackground = isBackground)
        } else stamps.forEach { match ->
            val fraction = match.groupValues[3].padEnd(3, '0').take(3).toLongOrNull() ?: 0L
            val millis = match.groupValues[1].toLong()*60000 + match.groupValues[2].toLong()*1000 + fraction
            // Enhanced LRC word timing: <mm:ss.xx> before each sung word, on the same clock as line tags
            val wordTag = Regex("<(\\d+):(\\d{2})(?:[.:](\\d{1,3}))?>")
            val tagRuns = wordTag.findAll(raw.replace(clock, "")).toList()
            val words = if (tagRuns.isEmpty()) null else tagRuns.mapIndexed { wi, wm ->
                val wf = wm.groupValues[3].padEnd(3, '0').take(3).toLongOrNull() ?: 0L
                val wStart = wm.groupValues[1].toLong()*60000 + wm.groupValues[2].toLong()*1000 + wf
                val wEnd = if (wi + 1 < tagRuns.size) tagRuns[wi + 1].range.first else raw.replace(clock, "").length
                val wText = raw.replace(clock, "").substring(wm.range.last + 1, wEnd).replace(Regex("\\{agent:[^}]+\\}"), "").replace(Regex("\\{bg\\}"), "").trim()
                LyricWord((wStart + offset).coerceAtLeast(0), wText)
            }.filter { it.text.isNotBlank() }.ifEmpty { null }
            output += LyricLine((millis + offset).coerceAtLeast(0), text, words = words, agent = agent, isBackground = isBackground)
        }
    }
    return if (output.any { it.timeMs != null }) output.filter { it.timeMs != null }.sortedBy { it.timeMs } else output
}

/**
 * Parse a Lyricsfile YAML document (LRCLIB's `lyricsfile` field). Only the small subset the
 * records use: a `lines:` list with text/start_ms and an optional `words:` list of the same
 * shape. Returns an empty list when nothing timed is found so callers fall back to LRC.
 */
fun readLyricsfile(value: String): List<LyricLine> {
    if (!value.contains("lines:")) return emptyList()
    fun unquote(raw: String): String {
        val t = raw.trim()
        if (t.length >= 2 && t.first() == '"' && t.last() == '"') {
            val body = t.substring(1, t.length - 1)
            val out = StringBuilder()
            var i = 0
            while (i < body.length) {
                val c = body[i]
                if (c == '\\' && i + 1 < body.length) {
                    when (body[i + 1]) {
                        'n' -> out.append('\n')
                        't' -> out.append('\t')
                        '"' -> out.append('"')
                        '\\' -> out.append('\\')
                        else -> { out.append(c); out.append(body[i + 1]) }
                    }
                    i += 2
                } else { out.append(c); i++ }
            }
            return out.toString()
        }
        if (t.length >= 2 && t.first() == '\'' && t.last() == '\'')
            return t.substring(1, t.length - 1).replace("''", "'")
        return t
    }
    val itemRe = Regex("^(\\s*)-\\s*(text|start_ms|end_ms)\\s*:\\s*(.*)$")
    val fieldRe = Regex("^(\\s*)(text|start_ms|end_ms)\\s*:\\s*(.*)$")
    var inLines = false
    var inWords = false
    var lineIndent = -1
    val lines = mutableListOf<LyricLine>()
    var lText: String? = null
    var lStart: Long? = null
    var lWords = mutableListOf<LyricWord>()
    var wText: String? = null
    var wStart: Long? = null
    fun closeWord() {
        val t = wText; val st = wStart
        if (t != null && st != null) lWords += LyricWord(st, t)
        wText = null; wStart = null
    }
    fun closeLine() {
        closeWord()
        val t = lText
        if (t != null) lines += LyricLine(lStart, t, lWords.toList().ifEmpty { null })
        lText = null; lStart = null; lWords = mutableListOf(); inWords = false
    }
    for (raw in value.lineSequence()) {
        if (raw.isBlank()) continue
        val trimmed = raw.trim()
        if (trimmed == "lines:") { inLines = true; continue }
        if (!inLines) continue
        if (trimmed == "words:") { inWords = true; continue }
        val item = itemRe.find(raw)
        if (item != null) {
            val indent = item.groupValues[1].length
            val key = item.groupValues[2]
            val v = item.groupValues[3]
            if (!inWords || indent <= lineIndent) {
                // a new line item (word items always sit deeper than their line)
                closeLine()
                lineIndent = indent
                if (key == "text") lText = unquote(v) else if (key == "start_ms") lStart = v.trim().toLongOrNull()
            } else {
                closeWord()
                if (key == "text") wText = unquote(v) else if (key == "start_ms") wStart = v.trim().toLongOrNull()
            }
            continue
        }
        val f = fieldRe.find(raw) ?: continue
        val key = f.groupValues[2]
        val v = f.groupValues[3]
        if (inWords) {
            if (key == "text") wText = unquote(v) else if (key == "start_ms") wStart = v.trim().toLongOrNull()
        } else {
            if (key == "text") lText = unquote(v) else if (key == "start_ms") lStart = v.trim().toLongOrNull()
        }
    }
    closeLine()
    return lines.filter { it.timeMs != null }.sortedBy { it.timeMs }
}

fun activeLyric(lines: List<LyricLine>, positionMs: Long): Int =
    lines.indexOfLast { it.timeMs?.let { time -> time <= positionMs } == true }

/**
 * A Latin reading of Devanagari text, worked out on the phone.
 *
 * This exists so that Hindi and Nepali lines get a reading aid with no network, no downloaded
 * dictionary and no third-party service: the table is the whole implementation. It is a reading
 * aid, not a transliteration standard and not a claim about how a line is sung - it follows
 * Devanagari's own letter-to-sound mapping, keeps the inherent vowel, and drops a word-final
 * inherent "a" the way Hindi speech usually does. Conjuncts are spelled out letter by letter, so
 * a cluster can read more literally than it is pronounced.
 */
object Devanagari {
    private val independent = mapOf(
        'अ' to "a", 'आ' to "ā", 'इ' to "i", 'ई' to "ī", 'उ' to "u", 'ऊ' to "ū",
        'ऋ' to "r̥", 'ॠ' to "r̥̄", 'ऌ' to "l̥", 'ए' to "e", 'ऐ' to "ai", 'ओ' to "o", 'औ' to "au",
        'ऍ' to "ŏ", 'ऑ' to "ô", 'ॲ' to "ŏ",
    )

    private val consonants = mapOf(
        'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh", 'ङ' to "ṅ",
        'च' to "c", 'छ' to "ch", 'ज' to "j", 'झ' to "jh", 'ञ' to "ñ",
        'ट' to "ṭ", 'ठ' to "ṭh", 'ड' to "ḍ", 'ढ' to "ḍh", 'ण' to "ṇ",
        'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
        'प' to "p", 'फ' to "ph", 'ब' to "b", 'भ' to "bh", 'म' to "m",
        'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "v", 'ळ' to "ḷ",
        'श' to "ś", 'ष' to "ṣ", 'स' to "s", 'ह' to "h",
        'क़' to "q", 'ख़' to "kh", 'ग़' to "ġ", 'ज़' to "z", 'ड़' to "ṛ", 'ढ़' to "ṛh", 'फ़' to "f", 'य़' to "ẏ",
    )

    private val signs = mapOf(
        'ा' to "ā", 'ि' to "i", 'ी' to "ī", 'ु' to "u", 'ू' to "ū", 'ृ' to "r̥", 'ॄ' to "r̥̄",
        'ॢ' to "l̥", 'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au", 'ॅ' to "ŏ", 'ॉ' to "ô",
    )

    private val digits = mapOf(
        '०' to "0", '१' to "1", '२' to "2", '३' to "3", '४' to "4",
        '५' to "5", '६' to "6", '७' to "7", '८' to "8", '९' to "9",
    )

    private const val VIRAMA = '\u094D'   // ्
    private const val NUKTA = '\u093C'    // ़
    private const val ANUSVARA = '\u0902' // ं
    private const val CANDRABINDU = '\u0901'
    private const val VISARGA = '\u0903'  // ः

    fun hasDevanagari(text: String): Boolean = text.any { it in '\u0900'..'\u097F' }

    /** The Latin reading of [text], or null when it holds no Devanagari at all. */
    fun romanize(text: String): String? {
        if (!hasDevanagari(text)) return null
        val out = StringBuilder(text.length * 2)
        val word = StringBuilder()
        // A consonant waits for the letter that follows it: a sign replaces its inherent "a",
        // a virama removes it, anything else leaves it as "a".
        var pending: String? = null

        fun flushWord() {
            if (word.isEmpty()) return
            // Hindi and Nepali usually drop the final inherent "a": "राम" reads "rām", not "rāma".
            if (word.length > 2 && word.endsWith("a")) word.setLength(word.length - 1)
            out.append(word)
            word.setLength(0)
        }

        fun settlePending() {
            pending?.let { word.append(it).append('a') }
            pending = null
        }

        for (ch in text) {
            val cons = consonants[ch]
            val sign = signs[ch]
            val indep = independent[ch]
            when {
                cons != null -> { settlePending(); pending = cons }
                sign != null -> {
                    word.append(pending ?: ""); pending = null; word.append(sign)
                }
                // A virama keeps the consonant and takes its vowel: "प्यार" is p-y-ā-r, not y-ā-r.
                ch == VIRAMA -> { pending?.let { word.append(it) }; pending = null }
                ch == NUKTA -> Unit
                ch == ANUSVARA || ch == CANDRABINDU -> { settlePending(); word.append('n') }
                ch == VISARGA -> { settlePending(); word.append('ḥ') }
                indep != null -> { settlePending(); word.append(indep) }
                digits[ch] != null -> { settlePending(); flushWord(); out.append(digits.getValue(ch)) }
                ch == '।' -> { settlePending(); flushWord(); out.append('.') }
                ch == '\u0965' -> { settlePending(); flushWord(); out.append("..") }
                ch == '\u0950' -> { settlePending(); flushWord(); out.append("om") }
                !ch.isLetterOrDigit() -> {
                    settlePending(); flushWord(); out.append(ch)
                }
                else -> { settlePending(); word.append(ch) }
            }
        }
        settlePending()
        flushWord()
        return out.toString()
    }
}
