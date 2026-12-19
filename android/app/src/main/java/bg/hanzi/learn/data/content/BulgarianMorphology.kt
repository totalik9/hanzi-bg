package bg.hanzi.learn.data.content

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/**
 * Bulgarian linguistic helpers backed by BulTreeBank / CLASSLA-Stanza analyses
 * produced at build time by bg-nlp-app (ИИКТ-БАН).
 *
 * Everything here is pure Kotlin with zero Android dependencies so it can be
 * unit-tested directly on the JVM and runs completely offline on device.
 */
data class BgParsedToken(
    val id: Int,
    val form: String,
    val lemma: String,
    val upos: String,
    val head: Int,
    val deprel: String,
    val feats: Map<String, String> = emptyMap(),
) {
    val isPunctuation: Boolean get() = upos == "PUNCT" || upos == "SYM"
    val posBg: String get() = BulgarianMorphology.posLabelBg(upos)
    val deprelBg: String get() = BulgarianMorphology.deprelLabelBg(deprel)
    val morphBg: String get() = BulgarianMorphology.formatFeatsBg(feats)
}

data class BgSentenceParse(
    val textBg: String,
    val quality: Int,
    val tokens: List<BgParsedToken>,
)

/**
 * Syntactic summary of a parsed Bulgarian sentence plus Bulgarian -> Chinese
 * grammar cues derived directly from the BulTreeBank dependency tree.
 */
data class BgSyntaxSummary(
    val subject: String? = null,
    val predicate: String? = null,
    val directObject: String? = null,
    val modifiers: List<String> = emptyList(),
    val chineseTips: List<String> = emptyList(),
)

/**
 * Bulgarian part-of-speech filter for the Dictionary screen.
 */
enum class DictionaryPosFilter(
    val labelBg: String,
    val uposTags: Set<String>,
) {
    ALL("Всички", emptySet()),
    NOUN("Съществителни", setOf("NOUN", "PROPN")),
    VERB("Глаголи", setOf("VERB", "AUX")),
    ADJ("Прилагателни", setOf("ADJ")),
    ADV("Наречия", setOf("ADV")),
    OTHER("Други", setOf("NUM", "PRON", "DET", "ADP", "PART", "CCONJ", "SCONJ", "INTJ")),
}

/**
 * Dictionary search result including any BulTreeBank lemma(s) that an inflected
 * Bulgarian query resolved to (e.g. "книгите" -> ["книга"]).
 */
data class DictionarySearchResult(
    val words: List<WordEntry>,
    val resolvedLemmas: List<String> = emptyList(),
)

object BulgarianMorphology {

    private val json = Json { ignoreUnknownKeys = true }

    private val UPOS_LABELS_BG = mapOf(
        "ADJ" to "прилагателно име",
        "ADP" to "предлог",
        "ADV" to "наречие",
        "AUX" to "спомагателен глагол",
        "CCONJ" to "съюз",
        "DET" to "определител",
        "INTJ" to "междуметие",
        "NOUN" to "съществително име",
        "NUM" to "числително име",
        "PART" to "частица",
        "PRON" to "местоимение",
        "PROPN" to "собствено име",
        "PUNCT" to "препинателен знак",
        "SCONJ" to "съюз",
        "SYM" to "символ",
        "VERB" to "глагол",
        "X" to "друго",
    )

    private val UPOS_SHORT_BG = mapOf(
        "ADJ" to "прил.",
        "ADP" to "предл.",
        "ADV" to "нареч.",
        "AUX" to "спом. гл.",
        "CCONJ" to "съюз",
        "DET" to "опред.",
        "INTJ" to "межд.",
        "NOUN" to "същ.",
        "NUM" to "числ.",
        "PART" to "част.",
        "PRON" to "мест.",
        "PROPN" to "собств.",
        "SCONJ" to "съюз",
        "VERB" to "глаг.",
    )

    private val LEGACY_POS_BG = mapOf(
        "n." to "съществително име",
        "v." to "глагол",
        "adj." to "прилагателно име",
        "adv." to "наречие",
        "num." to "числително име",
        "pron." to "местоимение",
        "prep." to "предлог",
        "part." to "частица",
        "conj." to "съюз",
        "int." to "междуметие",
        "cl." to "бройна дума",
        "phr." to "израз",
        "prov." to "поговорка",
    )

    private val GRAMMAR_CATEGORIES_BG = mapOf(
        "Grammar" to "Граматика",
        "Verb" to "Глагол",
        "Adverb" to "Наречие",
        "Noun" to "Съществително име",
        "Adjective" to "Прилагателно име",
        "Particle" to "Частица",
        "Phrase" to "Израз",
        "Number" to "Числително",
        "Verb phrase" to "Глаголен израз",
        "Expression" to "Израз",
        "Measure word" to "Бройна дума",
        "Preposition" to "Предлог",
        "Grammar structure" to "Граматична структура",
        "Conjunction" to "Съюз",
    )

    private val DEPREL_LABELS_BG = mapOf(
        "root" to "Сказуемо",
        "nsubj" to "Подлог",
        "nsubj:pass" to "Подлог",
        "csubj" to "Подлог",
        "obj" to "Пряко допълнение",
        "iobj" to "Непряко допълнение",
        "obl" to "Обстоятелство",
        "obl:tmod" to "Обстоятелство за време",
        "advmod" to "Пояснение",
        "amod" to "Определение",
        "nmod" to "Определение",
        "det" to "Определител",
        "nummod" to "Числително",
        "aux" to "Спомагателен глагол",
        "aux:pass" to "Спомагателен глагол",
        "cop" to "Спомагателен глагол",
        "case" to "Предлог",
        "cc" to "Съюз",
        "mark" to "Съюз",
        "xcomp" to "Допълващо действие",
        "ccomp" to "Подчинено изречение",
        "advcl" to "Обстоятелствено изречение",
        "acl" to "Определително изречение",
        "conj" to "Еднородна част",
        "expl" to "Възвратна частица",
        "fixed" to "Устойчив израз",
        "flat" to "Съставно име",
        "vocative" to "Обръщение",
        "discourse" to "Вметната дума",
        "appos" to "Приложение",
        "parataxis" to "Вметнато изречение",
    )

    private val QUESTION_WORDS = setOf(
        "какво", "кой", "коя", "кое", "кои", "кого", "кому",
        "къде", "кога", "колко", "как", "защо", "какъв", "каква", "какво", "какви", "чий",
    )

    private val CYRILLIC_WORD_REGEX = Regex("[а-яёъь-]+")

    fun posLabelBg(upos: String, legacyPos: String = ""): String {
        UPOS_LABELS_BG[upos.trim().uppercase()]?.let { return it }
        val parts = legacyPos.split(",")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
        if (parts.isEmpty()) return ""
        return parts.mapNotNull { LEGACY_POS_BG[it] }.distinct().joinToString(" / ")
    }

    fun shortPosBg(upos: String): String =
        UPOS_SHORT_BG[upos.trim().uppercase()].orEmpty()

    fun grammarCategoryBg(category: String): String {
        val trimmed = category.trim()
        if (trimmed.isEmpty()) return ""
        return GRAMMAR_CATEGORIES_BG[trimmed] ?: trimmed
    }

    fun deprelLabelBg(deprel: String): String {
        val clean = deprel.trim().lowercase()
        if (clean.isEmpty()) return ""
        DEPREL_LABELS_BG[clean]?.let { return it }
        val base = clean.substringBefore(':')
        return DEPREL_LABELS_BG[base] ?: clean
    }

    fun decodeCompactFeats(encoded: String): Map<String, String> {
        if (encoded.isBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        for (part in encoded.split('|')) {
            val eq = part.indexOf('=')
            if (eq > 0 && eq < part.lastIndex) {
                out[part.substring(0, eq)] = part.substring(eq + 1)
            }
        }
        return out
    }

    fun formatFeatsBg(feats: Map<String, String>): String {
        if (feats.isEmpty()) return ""
        val parts = mutableListOf<String>()
        when (feats["T"]) {
            "Pres" -> parts += "сегашно време"
            "Past" -> parts += "минало време"
            "Imp" -> parts += "минало несвършено"
        }
        when (feats["M"]) {
            "Imp" -> parts += "повелително"
        }
        when (feats["P"]) {
            "1" -> parts += "1 л."
            "2" -> parts += "2 л."
            "3" -> parts += "3 л."
        }
        when (feats["G"]) {
            "Masc" -> parts += "м. р."
            "Fem" -> parts += "ж. р."
            "Neut" -> parts += "ср. р."
        }
        when (feats["N"]) {
            "Sing" -> parts += "ед. ч."
            "Plur" -> parts += "мн. ч."
        }
        when (feats["D"]) {
            "Def" -> parts += "членувано"
        }
        when (feats["A"]) {
            "Imp" -> parts += "несв. вид"
            "Perf" -> parts += "св. вид"
        }
        when (feats["Deg"]) {
            "Cmp" -> parts += "сравн. степен"
            "Sup" -> parts += "превъзх. степен"
        }
        when (feats["V"]) {
            "Pass" -> parts += "страдателен залог"
        }
        when (feats["C"]) {
            "Acc" -> parts += "вин. падеж"
            "Dat" -> parts += "дат. падеж"
            "Voc" -> parts += "звателна форма"
        }
        return parts.joinToString(" · ")
    }

    /**
     * Decodes a compact `tokens_json` payload stored in `bg_sentence_parse`.
     * Format per token: [form, lemma, upos, head, deprel, compactFeats].
     */
    fun parseSentenceJson(
        textBg: String,
        quality: Int,
        tokensJson: String,
    ): BgSentenceParse? {
        if (tokensJson.isBlank()) return null
        return runCatching {
            val arr = json.parseToJsonElement(tokensJson).jsonArray
            val tokens = arr.mapIndexedNotNull { idx, elem ->
                val tuple = elem.jsonArray
                if (tuple.size < 5) return@mapIndexedNotNull null
                val form = tuple[0].jsonPrimitive.content
                val lemma = tuple[1].jsonPrimitive.content
                val upos = tuple[2].jsonPrimitive.content
                val head = tuple[3].jsonPrimitive.intOrNull ?: 0
                val deprel = tuple[4].jsonPrimitive.content
                val featsStr = if (tuple.size >= 6) tuple[5].jsonPrimitive.content else ""
                BgParsedToken(
                    id = idx + 1,
                    form = form,
                    lemma = lemma,
                    upos = upos,
                    head = head,
                    deprel = deprel,
                    feats = decodeCompactFeats(featsStr),
                )
            }
            if (tokens.isEmpty()) null else BgSentenceParse(textBg, quality, tokens)
        }.getOrNull()
    }

    /**
     * Derives high-level Bulgarian syntactic roles and Bulgarian -> Chinese
     * grammatical mapping cues from a BulTreeBank dependency parse.
     */
    fun analyzeSyntaxForChinese(parse: BgSentenceParse): BgSyntaxSummary {
        val tokens = parse.tokens
        if (tokens.isEmpty()) return BgSyntaxSummary()

        val root = tokens.firstOrNull { it.deprel == "root" && !it.isPunctuation }
            ?: tokens.firstOrNull { !it.isPunctuation }
        val subjectTok = tokens.firstOrNull {
            it.deprel == "nsubj" || it.deprel == "nsubj:pass" || it.deprel == "csubj"
        }
        val objTok = tokens.firstOrNull { it.deprel == "obj" }
        val modifiers = tokens.filter {
            !it.isPunctuation && (it.deprel == "obl" || it.deprel == "advmod") &&
                it.lemma.lowercase() != "не"
        }.map { it.form }

        val subjectPhrase = subjectTok?.let { buildPhrase(it, tokens) }
        val predicatePhrase = root?.let { buildPredicatePhrase(it, tokens) }
        val objectPhrase = objTok?.let { buildPhrase(it, tokens) }

        val tips = mutableListOf<String>()

        // 1. Explicit SVO word-order mapping when S + V + O are present.
        if (subjectPhrase != null && predicatePhrase != null && objectPhrase != null) {
            tips += "Словоред (Подлог → Глагол → Допълнение): $subjectPhrase → $predicatePhrase → $objectPhrase"
        } else if (subjectPhrase != null && predicatePhrase != null) {
            tips += "Словоред (Подлог → Сказуемо): $subjectPhrase → $predicatePhrase"
        }

        // 2. Pro-drop detection: Bulgarian drops subject pronouns because the verb carries person/number;
        //    Chinese verbs have no conjugation, so the subject pronoun is normally stated.
        if (subjectTok == null && root != null) {
            val verbCarrier = if (root.feats.containsKey("P")) {
                root
            } else {
                tokens.firstOrNull { it.head == root.id && (it.deprel == "aux" || it.deprel == "cop") && it.feats.containsKey("P") }
            }
            if (verbCarrier != null && verbCarrier.feats["M"] != "Imp") {
                val p = verbCarrier.feats["P"]
                val n = verbCarrier.feats["N"]
                val pronHint = when {
                    p == "1" && n == "Sing" -> "1 л. ед. ч. → „我“ (аз)"
                    p == "2" && n == "Sing" -> "2 л. ед. ч. → „你“ (ти)"
                    p == "1" && n == "Plur" -> "1 л. мн. ч. → „我们“ (ние)"
                    p == "2" && n == "Plur" -> "2 л. мн. ч. → „你们“ (вие)"
                    p == "3" && n == "Plur" -> "3 л. мн. ч. → „他们“ (те)"
                    else -> null
                }
                if (pronHint != null) {
                    tips += "Скрит подлог в българския ($pronHint) — китайският глагол не се спряга, затова подлогът обикновено се поставя."
                }
            }
        }

        // 3. Negation cue.
        val hasNeg = tokens.any {
            it.feats["Pol"] == "Neg" || it.lemma.lowercase() in setOf("не", "няма", "никога", "никой", "нищо")
        }
        val hasPast = tokens.any { it.feats["T"] == "Past" || it.feats["T"] == "Imp" }
        val hasFuture = tokens.any { it.lemma.lowercase() == "ще" && (it.upos == "AUX" || it.upos == "PART") }
        val hasCmp = tokens.any { it.feats["Deg"] == "Cmp" }
        val hasQuestionMark = parse.textBg.contains('?')
        val hasWhWord = tokens.any { it.lemma.lowercase() in QUESTION_WORDS || it.form.lowercase() in QUESTION_WORDS }

        if (hasNeg) {
            tips += if (hasPast) {
                "Отрицание в минало време: в китайския обикновено се използва 没 / 没有 пред глагола."
            } else {
                "Отрицание: в китайския 不 стои пред глагола (или 没 за „нямам“ / минало)."
            }
        }

        if (hasPast && !hasNeg) {
            tips += "Минало време: китайският глагол не се изменя — завършеното действие се отбелязва с 了 или 过."
        } else if (hasFuture) {
            tips += "Бъдеще време („ще“): в китайския се изразява с 会 / 要 или с дума за време преди глагола."
        }

        if (hasCmp) {
            tips += "Сравнителна степен („по-“): в китайския се строи по модела A 比 B + прилагателно."
        }

        if (hasQuestionMark) {
            tips += if (hasWhWord) {
                "Въпрос с въпросителна дума: в китайския тя остава на мястото на отговора (без да се мести в началото)."
            } else {
                "Въпрос „да/не“: в китайския обикновено се добавя частицата 吗 в края на изречението."
            }
        }

        return BgSyntaxSummary(
            subject = subjectPhrase,
            predicate = predicatePhrase,
            directObject = objectPhrase,
            modifiers = modifiers.distinct(),
            chineseTips = tips.take(3),
        )
    }

    private fun buildPhrase(head: BgParsedToken, tokens: List<BgParsedToken>): String {
        val children = tokens.filter {
            it.head == head.id && it.deprel in setOf("det", "amod", "nummod", "case", "flat")
        }
        val combined = (children + head).sortedBy { it.id }
        return combined.joinToString(" ") { it.form }
    }

    private fun buildPredicatePhrase(root: BgParsedToken, tokens: List<BgParsedToken>): String {
        val auxes = tokens.filter {
            it.head == root.id && (
                it.deprel in setOf("aux", "aux:pass", "cop", "expl") ||
                    (it.deprel == "advmod" && it.lemma.lowercase() == "не")
                )
        }
        val combined = (auxes + root).sortedBy { it.id }
        return combined.joinToString(" ") { it.form }
    }

    /**
     * Extracts normalized lowercase Cyrillic words from a search query.
     */
    fun extractCyrillicWords(query: String): List<String> =
        CYRILLIC_WORD_REGEX.findAll(query.lowercase())
            .map { it.value.trim('-') }
            .filter { it.length >= 2 }
            .distinct()
            .toList()

    /**
     * Lightweight offline fallback normalizer for Bulgarian inflected forms
     * not present in the BulTreeBank `bg_form_lemma` lookup table.
     */
    fun fallbackLemmaCandidates(word: String): List<String> {
        val w = word.trim().lowercase()
        if (w.length < 3) return listOfNotNull(w.takeIf { it.isNotEmpty() })
        val out = LinkedHashSet<String>()
        out += w

        // Strip comparative / superlative prefixes ("по-голям" -> "голям", "най-добър" -> "добър")
        val strippedPrefix = when {
            w.startsWith("най-") && w.length > 5 -> w.removePrefix("най-")
            w.startsWith("по-") && w.length > 4 -> w.removePrefix("по-")
            else -> w
        }
        if (strippedPrefix != w) {
            out += strippedPrefix
        }

        val bases = listOf(w, strippedPrefix).distinct()
        for (b in bases) {
            // Definite articles: -ът, -ят, -та, -то, -те, -ият, -ия
            if (b.endsWith("ият") && b.length > 5) out += b.dropLast(3)
            if (b.endsWith("ия") && b.length > 4) out += b.dropLast(2)
            if (b.endsWith("ът") && b.length > 4) out += b.dropLast(2)
            if (b.endsWith("ят") && b.length > 4) {
                out += b.dropLast(2)
                out += b.dropLast(2) + "й"
            }
            if (b.endsWith("ите") && b.length > 5) {
                val stem = b.dropLast(3)
                out += stem
                out += stem + "а"
                out += stem + "я"
            }
            if (b.endsWith("овете") && b.length > 7) out += b.dropLast(5)
            if (b.endsWith("евете") && b.length > 7) out += b.dropLast(5)
            if (b.endsWith("та") && b.length > 4) out += b.dropLast(2)
            if (b.endsWith("то") && b.length > 4) out += b.dropLast(2)
            if (b.endsWith("те") && b.length > 4) out += b.dropLast(2)
            // Common plural / feminine / neuter endings
            if (b.endsWith("ове") && b.length > 5) out += b.dropLast(3)
            if (b.endsWith("еве") && b.length > 5) out += b.dropLast(3)
            if (b.endsWith("и") && b.length > 3) {
                val stem = b.dropLast(1)
                out += stem
                out += stem + "а"
                out += stem + "я"
            }
            if (b.endsWith("а") && b.length > 3) out += b.dropLast(1)
            if (b.endsWith("о") && b.length > 3) out += b.dropLast(1)
        }
        return out.filter { it.length >= 2 }
    }
}
