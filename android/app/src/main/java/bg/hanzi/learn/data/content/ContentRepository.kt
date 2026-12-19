package bg.hanzi.learn.data.content

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import bg.hanzi.learn.data.db.SrsCardDao
import javax.inject.Inject
import javax.inject.Singleton

data class WordEntry(
    val hanzi: String,
    val pinyin: String,
    val pinyinTones: String,
    val pos: String,
    val glossEn: String,
    val glossBg: String,
    val hskLevel: String,
    val isVerb: Boolean,
    val freq: Int?,
    val audio: String? = null,
    /**
     * Where the Bulgarian gloss came from: "human" for the ones a person
     * wrote, "machine" for the machine translation, "human+machine" when
     * a human gloss leads and the machine senses follow it, and "" when
     * there is no Bulgarian gloss at all.
     *
     * The app shows this so the learner knows which glosses are worth
     * trusting -- a machine translation can be wrong, and a learner who
     * does not know that will trust it.
     */
    val glossSource: String = "",
    /** Primary Bulgarian dictionary lemma from bg-nlp-app (BulTreeBank). */
    val bgLemma: String = "",
    /** Universal POS tag of the primary Bulgarian sense (NOUN, VERB, ADJ, ...). */
    val bgUpos: String = "",
    /** Readable Bulgarian part-of-speech label (съществително име, глагол, ...). */
    val bgPosBg: String = "",
    /** Concise Bulgarian morphological note (e.g. женски род, несвършен вид). */
    val bgMorph: String = "",
) {
    /** Bulgarian part-of-speech label, falling back cleanly from legacy POS codes. */
    val displayPosBg: String
        get() = bgPosBg.ifBlank { BulgarianMorphology.posLabelBg(bgUpos, pos) }
    /** True when a person wrote part of the Bulgarian gloss. */
    val isHumanGloss: Boolean get() = glossSource.startsWith("human")

    /**
     * True when the gloss contains a machine translation the learner
     * should treat with care.
     */
    val hasMachineGloss: Boolean get() = glossSource.contains("machine")

    /**
     * True when the gloss the learner is shown came from the machine.
     *
     * The note "машинен превод — може да е неточен" belongs next to a
     * gloss that the machine wrote. A "human+machine" gloss LEADS with
     * the human one, and only the human part is shown, so the note
     * would sit next to a text a person wrote.
     */
    val displayHasMachineGloss: Boolean get() = glossSource == "machine"

    /**
     * The Bulgarian gloss as the app shows it.
     *
     * The gloss in the database is a dictionary row, and a beginner
     * cannot read a row: the senses are separated by ";" and "/" and
     * there are five of them where one is wanted. The rule that trims
     * it lives in [GlossText], so every screen that shows a gloss
     * trims it the same way.
     */
    val displayGlossBg: String
        get() = GlossText.bulgarian(glossBg, glossSource)

    /**
     * The English gloss as the app shows it.
     *
     * The English gloss is the SECONDARY anchor -- the Bulgarian one
     * is the learner's language -- and it is a raw CC-CEDICT row, so
     * it is trimmed to its first sense.
     */
    val displayGlossEn: String
        get() = GlossText.english(glossEn)

    /**
     * The meaning of the word, in the language the learner reads.
     *
     * The Bulgarian gloss when there is one, the English one otherwise.
     */
    val displayMeaning: String
        get() = displayGlossBg.ifBlank { displayGlossEn }
}

data class GrammarEntry(
    val id: Long,
    val title: String,
    val titleBg: String,
    val level: String,
    val category: String,
    val summary: String,
    /**
     * The Bulgarian summary.
     *
     * The app is for Bulgarian learners of Chinese, so this is what the
     * screen shows; the English [summary] is the fallback and the
     * source of the translation.
     */
    val summaryBg: String = "",
    val body: String,
    val examples: String,
)

data class SentenceEntry(
    val id: Long,
    val hanzi: String,
    val pinyin: String,
    val translationEn: String,
    val translationBg: String,
    val audioPath: String?,
)

data class LessonEntry(
    val id: Long,
    val title: String,
    val titleBg: String,
    val level: String,
    val ord: Int,
)

/**
 * One example sentence for a word.
 *
 * The sentence is what lets a learner work out a word they have never
 * seen: the sentence is made of words they know, and the word they
 * are looking for sits in the middle of it.
 *
 * @param hanzi the word the sentence is an example OF
 * @param sentence the Chinese sentence
 * @param pinyin the pinyin of the sentence
 * @param translationBg the Bulgarian translation of the sentence
 */
data class ExampleEntry(
    val hanzi: String,
    val sentence: String,
    val pinyin: String,
    val translationBg: String,
)

/**
 * A character with its stroke-order data.
 *
 * [medians] holds the centre-line of each stroke as a JSON array of
 * [x, y] pairs in a 1024x1024 coordinate system. Drawing them in order
 * is how the writing mode animates the correct stroke sequence.
 */
data class CharacterEntry(
    val char: String,
    val strokes: Int,
    val radical: String,
    val definition: String,
    val medians: String,
)

/**
 * The pinyin IME index, loaded once and kept in memory.
 *
 * A pinyin IME has to answer on every keystroke, so the index cannot be
 * queried from SQLite each time. It is a few thousand entries, which is
 * a few hundred kilobytes.
 */
data class ImeIndex(
    val syllableToWords: Map<String, List<String>>,
    val wordToPinyin: Map<String, String>,
    val wordToGloss: Map<String, String>,
    /**
     * The corpus frequency rank of each word, lower is commoner.
     *
     * The IME needs it to order the candidates: a syllable like "jian"
     * matches sixteen words and only twelve fit on the screen, so
     * without a frequency order the common ones fall off the end.
     */
    val wordToFreq: Map<String, Int> = emptyMap(),
)

/**
 * Read-only access to the bundled content database. All reads are cursor
 * based and close their cursors; nothing is cached in memory beyond the
 * SQLite page cache, which keeps the footprint small on 8 GB devices.
 */
@Singleton
class ContentRepository @Inject constructor(
    private val provider: ContentDatabaseProvider,
    /**
     * The SRS cards of the learner.
     *
     * The repository reads them for one thing only: the characters of
     * the words the learner has already met. That set is what says
     * whether an example sentence can be read by this learner or not,
     * and it lives in the user's database, not in the content one.
     */
    private val srsDao: SrsCardDao,
) {

    val isAvailable: Boolean get() = provider.database != null

    /**
     * The IME index, built on the first request and kept.
     *
     * The content database is read-only, so the index cannot change
     * under the app and there is nothing to invalidate it.
     */
    @Volatile
    private var cachedImeIndex: ImeIndex? = null

    @Volatile
    private var cachedLookupDbPath: String? = null

    @Volatile
    private var cachedWordLookup: Map<String, WordLookupEntry> = emptyMap()

    @Volatile
    private var cachedCharLookup: Map<String, CharLookupEntry> = emptyMap()

    private val lookupLock = Any()

    private fun <T> read(block: (SQLiteDatabase) -> T): T? {
        val db = provider.database ?: return null
        return try {
            block(db)
        } catch (e: IllegalStateException) {
            null
        }
    }

    fun levels(): List<String> = read { db ->
        db.rawQuery(
            "SELECT DISTINCT hsk_level FROM words WHERE hsk_level IS NOT NULL AND hsk_level != '' ORDER BY hsk_level",
            null,
        ).use { c -> c.collectStrings("hsk_level") }
    } ?: emptyList()

    fun wordCount(level: String): Int = read { db ->
        db.rawQuery("SELECT COUNT(*) FROM words WHERE hsk_level = ?", arrayOf(level)).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
    } ?: 0

    /**
     * Whether a level has pronunciation clips.
     *
     * Every level has clips now: the audio for HSK 7 to 9 was built in
     * November 2026. The flag is still read from the database rather
     * than assumed, because a level can lose its clips -- the level
     * picker then says so, so the learner is not left with an empty
     * listening exercise and no explanation.
     */
    fun levelHasAudio(level: String): Boolean = read { db ->
        db.rawQuery(
            "SELECT COUNT(*) FROM words WHERE hsk_level = ? AND audio != ''",
            arrayOf(level),
        ).use { c ->
            if (c.moveToFirst()) c.getInt(0) > 0 else false
        }
    } ?: false

    fun wordsForLevel(level: String, limit: Int = 200, offset: Int = 0): List<WordEntry> =
        read { db ->
            // LIMIT/OFFSET are inlined as integers: rawQuery binds every
            // argument as a string, which SQLite rejects for LIMIT.
            db.rawQuery(
                """
                SELECT $WORD_COLUMNS
                FROM words
                WHERE hsk_level = ?
                ORDER BY (freq IS NULL), freq, hanzi
                LIMIT $limit OFFSET $offset
                """.trimIndent(),
                arrayOf(level),
            ).use { c ->
                buildList {
                    while (c.moveToNext()) {
                        add(c.toWordEntry())
                    }
                }
            }
        } ?: emptyList()

    /**
     * The words of several levels at once, in level order.
     *
     * A limit of 0 means "all of them". The level groups are not all the
     * same size -- HSK 1 has 300 words and HSK 7-9 has 5 562 -- so a
     * fixed limit would either starve the big levels or cut the small
     * ones off.
     */
    fun wordsForLevels(levels: List<String>, limit: Int = 0): List<WordEntry> = read { db ->
        if (levels.isEmpty()) return@read emptyList()
        // The levels are bound as parameters, but LIMIT cannot be bound
        // (SQLite rejects a bound LIMIT), so it is inlined as an integer.
        val limitClause = if (limit > 0) "LIMIT $limit" else ""
        val placeholders = levels.joinToString(",") { "?" }
        db.rawQuery(
            """
            SELECT $WORD_COLUMNS
            FROM words
            WHERE hsk_level IN ($placeholders)
            ORDER BY hsk_level, (freq IS NULL), freq, hanzi
            $limitClause
            """.trimIndent(),
            levels.toTypedArray(),
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(c.toWordEntry())
                }
            }
        }
    } ?: emptyList()

    fun verbsForLevel(level: String, limit: Int = 100): List<WordEntry> = read { db ->
        db.rawQuery(
            """
            SELECT $WORD_COLUMNS
            FROM words
            WHERE hsk_level = ? AND is_verb = 1
            ORDER BY (freq IS NULL), freq, hanzi
            LIMIT $limit
            """.trimIndent(),
            arrayOf(level),
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(c.toWordEntry())
                }
            }
        }
    } ?: emptyList()

    fun wordByHanzi(hanzi: String): WordEntry? = read { db ->
        db.rawQuery(
            """
            SELECT $WORD_COLUMNS
            FROM words WHERE hanzi = ? LIMIT 1
            """.trimIndent(),
            arrayOf(hanzi),
        ).use { c ->
            if (!c.moveToFirst()) null else c.toWordEntry()
        }
    }

    /**
     * Search the dictionary.
     *
     * The pinyin is searched in its TONELESS form: a learner typing
     * "hao" has no reason to know that the character is written "hǎo",
     * and searching the tone-marked column would miss every such word.
     * The tone-marked form is still matched, for anyone who does type it.
     *
     * This is also the pinyin-prefix search the dictionary uses: the
     * query is matched against `pinyin_plain`, which is the toneless
     * form, and the results are ordered by the corpus frequency so the
     * commonest word comes first.
     *
     * THE CASE
     *
     * The query is lowercased and the Bulgarian gloss is matched
     * against `gloss_bg_lc`, a shadow column that holds the same gloss
     * lowercased. The reason is that SQLite's LIKE folds the case of
     * ASCII letters ONLY: a Bulgarian learner who types "Човек" would
     * find twelve words while "човек" finds ninety-six, and the two
     * sets are not the same. SQLite's own lower() is ASCII-only too, so
     * it cannot fold the query either -- and the column has to be
     * folded by the pipeline, which folds Unicode properly.
     *
     * The other columns need no shadow: the hanzi has no case, the
     * pinyin is ASCII, and LIKE folds ASCII on its own.
     *
     * @param query what the learner typed
     * @param limit how many rows to return
     * @param offset how many rows to skip -- the paging of a long list
     * @param humanGlossesOnly keep only the glosses a person wrote
     */
    fun search(
        query: String,
        limit: Int = 50,
        offset: Int = 0,
        humanGlossesOnly: Boolean = false,
        posFilter: DictionaryPosFilter = DictionaryPosFilter.ALL,
    ): List<WordEntry> = searchWithLemmaInfo(
        query = query,
        limit = limit,
        offset = offset,
        humanGlossesOnly = humanGlossesOnly,
        posFilter = posFilter,
    ).words

    /**
     * Lemma-aware offline dictionary search.
     *
     * For Cyrillic queries, resolves inflected Bulgarian words (e.g. "книгите",
     * "четох", "децата", "хората") via the BulTreeBank `bg_form_lemma` table
     * (plus a lightweight morphological fallback) and ranks exact primary-lemma
     * matches ahead of substring matches.
     */
    fun searchWithLemmaInfo(
        query: String,
        limit: Int = 50,
        offset: Int = 0,
        humanGlossesOnly: Boolean = false,
        posFilter: DictionaryPosFilter = DictionaryPosFilter.ALL,
    ): DictionarySearchResult {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return DictionarySearchResult(emptyList())
        val lower = trimmed.lowercase()
        val like = likePattern(trimmed)
        val cyrillicTokens = BulgarianMorphology.extractCyrillicWords(lower)

        return read { db ->
            val resolvedLemmas = LinkedHashSet<String>()
            val queryMatchedViaInflection = LinkedHashSet<String>()

            if (cyrillicTokens.isNotEmpty()) {
                // 1. Exact BulTreeBank lookup in bg_form_lemma.
                val placeholders = cyrillicTokens.joinToString(",") { "?" }
                val dbResolved = runCatching {
                    db.rawQuery(
                        "SELECT form, lemma FROM bg_form_lemma WHERE form IN ($placeholders)",
                        cyrillicTokens.toTypedArray(),
                    ).use { c ->
                        buildList {
                            while (c.moveToNext()) {
                                add(c.str("form") to c.str("lemma"))
                            }
                        }
                    }
                }.getOrDefault(emptyList())

                val formsHit = HashSet<String>()
                for ((form, lemma) in dbResolved) {
                    if (lemma.isNotBlank()) {
                        formsHit += form
                        resolvedLemmas += lemma
                        if (lemma != form) queryMatchedViaInflection += lemma
                    }
                }

                // 2. Include raw query words themselves as potential lemmas.
                for (tok in cyrillicTokens) {
                    resolvedLemmas += tok
                    // If BulTreeBank table did not have an entry for this inflected form,
                    // add lightweight morphological fallback candidates.
                    if (tok !in formsHit) {
                        for (cand in BulgarianMorphology.fallbackLemmaCandidates(tok)) {
                            resolvedLemmas += cand
                        }
                    }
                }
            }

            val posClause = if (posFilter == DictionaryPosFilter.ALL) {
                ""
            } else {
                val pMarks = posFilter.uposTags.joinToString(",") { "?" }
                "AND w.bg_upos IN ($pMarks)"
            }
            val posArgs = if (posFilter == DictionaryPosFilter.ALL) {
                emptyList()
            } else {
                posFilter.uposTags.toList()
            }

            val words = if (resolvedLemmas.isNotEmpty()) {
                val lemmaList = resolvedLemmas.toList().take(40)
                val lemmaMarks = lemmaList.joinToString(",") { "?" }
                runCatching {
                    val args = buildList {
                        add(trimmed)        // exact hanzi rank
                        addAll(lemmaList)   // primary lemma rank
                        add(lower)          // exact pinyin rank
                        addAll(lemmaList)   // secondary lemma rank
                        add(like)
                        add(like)
                        add(like)
                        add(like)
                        add(like)
                        addAll(lemmaList)   // WHERE bg_lemma_word
                        add(if (humanGlossesOnly) "1" else "0")
                        addAll(posArgs)
                    }
                    db.rawQuery(
                        """
                        SELECT $WORD_COLUMNS_W,
                               CASE
                                   WHEN w.hanzi = ? THEN 0
                                   WHEN w.bg_lemma IN ($lemmaMarks) THEN 0
                                   WHEN w.pinyin_plain = ? THEN 1
                                   WHEN EXISTS (
                                       SELECT 1 FROM bg_lemma_word blw
                                       WHERE blw.hanzi = w.hanzi
                                         AND blw.lemma IN ($lemmaMarks)
                                         AND blw.is_primary = 1
                                   ) THEN 1
                                   ELSE 2
                               END AS match_rank
                        FROM words w
                        WHERE (w.hanzi LIKE ? ESCAPE '\'
                            OR w.pinyin LIKE ? ESCAPE '\'
                            OR w.pinyin_plain LIKE ? ESCAPE '\'
                            OR w.gloss_en LIKE ? ESCAPE '\'
                            OR w.gloss_bg_lc LIKE ? ESCAPE '\'
                            OR EXISTS (
                                SELECT 1 FROM bg_lemma_word blw
                                WHERE blw.hanzi = w.hanzi AND blw.lemma IN ($lemmaMarks)
                            ))
                          AND (? = 0 OR w.gloss_source = 'human')
                          $posClause
                        ORDER BY match_rank, (w.freq IS NULL), w.freq, w.hanzi
                        LIMIT $limit OFFSET $offset
                        """.trimIndent(),
                        args.toTypedArray(),
                    ).use { c ->
                        buildList {
                            while (c.moveToNext()) add(c.toWordEntry())
                        }
                    }
                }.getOrElse {
                    legacyLikeSearch(db, like, humanGlossesOnly, posFilter, limit, offset)
                }
            } else {
                legacyLikeSearch(db, like, humanGlossesOnly, posFilter, limit, offset)
            }

            // Only show resolved-lemma hint when lemmas actually matched results and differ from input.
            val shownHints = queryMatchedViaInflection
                .filter { lem -> words.any { it.bgLemma == lem || it.glossBg.lowercase().contains(lem) } }
                .take(3)
            DictionarySearchResult(words = words, resolvedLemmas = shownHints)
        } ?: DictionarySearchResult(emptyList())
    }

    private fun legacyLikeSearch(
        db: SQLiteDatabase,
        like: String,
        humanGlossesOnly: Boolean,
        posFilter: DictionaryPosFilter,
        limit: Int,
        offset: Int,
    ): List<WordEntry> {
        val posClause = if (posFilter == DictionaryPosFilter.ALL) {
            ""
        } else {
            val pMarks = posFilter.uposTags.joinToString(",") { "?" }
            "AND bg_upos IN ($pMarks)"
        }
        val args = buildList {
            add(like)
            add(like)
            add(like)
            add(like)
            add(like)
            add(if (humanGlossesOnly) "1" else "0")
            if (posFilter != DictionaryPosFilter.ALL) addAll(posFilter.uposTags)
        }
        return db.rawQuery(
            """
            SELECT $WORD_COLUMNS
            FROM words
            WHERE (hanzi LIKE ? ESCAPE '\'
                OR pinyin LIKE ? ESCAPE '\'
                OR pinyin_plain LIKE ? ESCAPE '\'
                OR gloss_en LIKE ? ESCAPE '\'
                OR gloss_bg_lc LIKE ? ESCAPE '\')
              AND (? = 0 OR gloss_source = 'human')
              $posClause
            ORDER BY (freq IS NULL), freq, hanzi
            LIMIT $limit OFFSET $offset
            """.trimIndent(),
            args.toTypedArray(),
        ).use { c ->
            buildList {
                while (c.moveToNext()) add(c.toWordEntry())
            }
        }
    }

    /**
     * The words to browse when the learner has not typed anything.
     *
     * A dictionary that can only be searched is a dictionary that can
     * only be used if the learner already knows the word. This is the
     * commonest first: the app does not know what the learner wants,
     * but it knows what most people meet first.
     */
    fun browseWords(
        limit: Int = 50,
        offset: Int = 0,
        humanGlossesOnly: Boolean = false,
        posFilter: DictionaryPosFilter = DictionaryPosFilter.ALL,
    ): List<WordEntry> = read { db ->
        val posClause = if (posFilter == DictionaryPosFilter.ALL) {
            ""
        } else {
            val pMarks = posFilter.uposTags.joinToString(",") { "?" }
            "AND bg_upos IN ($pMarks)"
        }
        val args = buildList {
            add(if (humanGlossesOnly) "1" else "0")
            if (posFilter != DictionaryPosFilter.ALL) addAll(posFilter.uposTags)
        }
        db.rawQuery(
            """
            SELECT $WORD_COLUMNS
            FROM words
            WHERE gloss_bg != ''
              AND (? = 0 OR gloss_source = 'human')
              $posClause
            ORDER BY (freq IS NULL), freq, hanzi
            LIMIT $limit OFFSET $offset
            """.trimIndent(),
            args.toTypedArray(),
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(c.toWordEntry())
                }
            }
        }
    } ?: emptyList()

    /**
     * The grammar points, with their examples.
     *
     * The grammar mode needs the example sentences to quiz the learner on;
     * without them the grammar screen can only be read, which the
     * simulation shows is not learning.
     *
     * This used to exist twice -- once as `grammar()` and once as
     * `grammarWithExamples()` -- with the same body, and only one of
     * them was ever called. There is one function now.
     */
    fun grammar(level: String? = null): List<GrammarEntry> = read { db ->
        val sql = if (level == null) {
            "SELECT id, title, title_bg, level, category, summary, summary_bg, body, examples FROM grammar ORDER BY level, id"
        } else {
            "SELECT id, title, title_bg, level, category, summary, summary_bg, body, examples FROM grammar WHERE level = ? ORDER BY id"
        }
        val args = level?.let { arrayOf(it) } ?: emptyArray()
        db.rawQuery(sql, args).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        GrammarEntry(
                            id = c.getLong("id"),
                            title = c.str("title"),
                            titleBg = c.str("title_bg"),
                            level = c.str("level"),
                            category = c.str("category"),
                            summary = c.str("summary"),
                            summaryBg = c.str("summary_bg"),
                            body = c.str("body"),
                            examples = c.str("examples"),
                        ),
                    )
                }
            }
        }
    } ?: emptyList()

    fun lessons(level: String): List<LessonEntry> = read { db ->
        db.rawQuery(
            "SELECT id, title, title_bg, level, ord FROM lessons WHERE level = ? ORDER BY ord",
            arrayOf(level),
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        LessonEntry(
                            id = c.getLong("id"),
                            title = c.str("title"),
                            titleBg = c.str("title_bg"),
                            level = c.str("level"),
                            ord = c.getInt("ord"),
                        ),
                    )
                }
            }
        }
    } ?: emptyList()

    fun manifestValue(key: String): String? = read { db ->
        db.rawQuery("SELECT value FROM manifest WHERE key = ?", arrayOf(key)).use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }

    /**
     * The syllables the IME index knows, and the words each one appears in.
     *
     * A pinyin IME has to answer on every keystroke, so the index
     * cannot be queried from SQLite each time.
     *
     * It is built ONCE and kept. It used to be rebuilt every time the
     * practice screen loaded, which happens on every level change --
     * and the index is not small: 21 408 IME rows over 399 syllables,
     * plus the pinyin, the gloss and the frequency of all 10 896
     * words. That is several megabytes of maps and strings, thrown
     * away and rebuilt every time the learner picked another level.
     *
     * The content database is read-only, so the index cannot change
     * under the app. It is built lazily on the first call and reused
     * afterwards.
     */
    fun imeIndex(): ImeIndex {
        cachedImeIndex?.let { return it }
        val built = read { db ->
            val syllableToWords = mutableMapOf<String, MutableList<String>>()
            db.rawQuery("SELECT syllable, hanzi FROM ime", null).use { c ->
                while (c.moveToNext()) {
                    syllableToWords.getOrPut(c.str("syllable")) { mutableListOf() }
                        .add(c.str("hanzi"))
                }
            }

            val wordToPinyin = mutableMapOf<String, String>()
            val wordToGloss = mutableMapOf<String, String>()
            val wordToFreq = mutableMapOf<String, Int>()
            db.rawQuery(
                "SELECT hanzi, pinyin_plain, pinyin, gloss_bg, gloss_en, freq FROM words",
                null,
            ).use { c ->
                while (c.moveToNext()) {
                    val hanzi = c.str("hanzi")
                    // The IME matches against the TONELESS pinyin: the learner
                    // types letters, not tone marks.
                    wordToPinyin[hanzi] = c.str("pinyin_plain").ifBlank { c.str("pinyin") }
                    wordToGloss[hanzi] = c.str("gloss_bg").ifBlank { c.str("gloss_en") }
                    if (!c.isNull("freq")) {
                        wordToFreq[hanzi] = c.getInt("freq")
                    }
                }
            }

            ImeIndex(syllableToWords, wordToPinyin, wordToGloss, wordToFreq)
        } ?: ImeIndex(emptyMap(), emptyMap(), emptyMap())
        cachedImeIndex = built
        return built
    }

    /** A character with its stroke-order data, for the writing mode. */
    fun character(char: String): CharacterEntry? = read { db ->
        db.rawQuery(
            "SELECT char, strokes, radical, definition, medians FROM characters WHERE char = ? LIMIT 1",
            arrayOf(char),
        ).use { c ->
            if (!c.moveToFirst()) return@read null
            CharacterEntry(
                char = c.str("char"),
                strokes = c.int("strokes"),
                radical = c.str("radical"),
                definition = c.str("definition"),
                medians = c.str("medians"),
            )
        }
    }

    /**
     * Sentences that carry a Bulgarian translation.
     *
     * These are the sentences the word-order mode works on: the learner
     * rearranges the Chinese characters into the right order, and the
     * Bulgarian translation is what they are aiming at.
     *
     * The result is SHUFFLED. The query used to sort by length and take
     * the first N, which meant the learner always met the same handful
     * of shortest sentences -- "Изгаси лампата." over and over -- and
     * then ran into "Няма повече изречения" after a few dozen exercises.
     *
     * The shuffle happens in SQL so that the whole set is available and
     * the order is decided by the database rather than by a LIMIT
     * applied to a length-sorted list. The learner gets a different
     * sentence every time.
     */
    fun sentencesWithBulgarian(limit: Int = 50): List<SentenceEntry> = read { db ->
        val parsedHighQuality = runCatching {
            db.rawQuery(
                """
                SELECT s.id, s.hanzi, s.pinyin, s.translation_en, s.translation_bg, s.audio_path
                FROM sentences s
                INNER JOIN bg_sentence_parse p ON p.text_bg = s.translation_bg
                WHERE s.translation_bg != ''
                  AND p.quality >= 80
                ORDER BY RANDOM()
                LIMIT $limit
                """.trimIndent(),
                null,
            ).use { c ->
                buildList {
                    while (c.moveToNext()) {
                        add(c.toSentenceEntry())
                    }
                }
            }
        }.getOrDefault(emptyList())
        if (parsedHighQuality.isNotEmpty()) return@read parsedHighQuality
        db.rawQuery(
            """
            SELECT s.id, s.hanzi, s.pinyin, s.translation_en, s.translation_bg, s.audio_path
            FROM sentences s
            WHERE s.translation_bg != ''
            ORDER BY RANDOM()
            LIMIT $limit
            """.trimIndent(),
            null,
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(c.toSentenceEntry())
                }
            }
        }
    } ?: emptyList()

    /**
     * Full BulTreeBank dependency parse for a Bulgarian sentence, if cached in
     * `bg_sentence_parse`. Returns null gracefully on legacy databases.
     */
    fun sentenceParse(textBg: String): BgSentenceParse? {
        val key = textBg.trim()
        if (key.isEmpty()) return null
        return sentenceParsesFor(listOf(key))[key]
    }

    /**
     * Batched lookup of BulTreeBank dependency parses by Bulgarian text.
     */
    fun sentenceParsesFor(textsBg: Collection<String>): Map<String, BgSentenceParse> {
        val unique = textsBg.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (unique.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, BgSentenceParse>()
        return try {
            unique.chunked(CHARACTER_BATCH).forEach { batch ->
                val placeholders = batch.joinToString(",") { "?" }
                read { db ->
                    db.rawQuery(
                        """
                        SELECT text_bg, quality, tokens_json
                        FROM bg_sentence_parse
                        WHERE text_bg IN ($placeholders)
                        """.trimIndent(),
                        batch.toTypedArray(),
                    ).use { c ->
                        while (c.moveToNext()) {
                            val txt = c.str("text_bg")
                            val q = c.int("quality")
                            val json = c.str("tokens_json")
                            BulgarianMorphology.parseSentenceJson(txt, q, json)?.let { parsed ->
                                result[txt] = parsed
                            }
                        }
                    }
                }
            }
            result
        } catch (_: android.database.sqlite.SQLiteException) {
            emptyMap()
        }
    }

    /**
     * The example sentences of a word, best first, at most four.
     *
     * The examples are what let a learner meet a word they have never
     * seen: the sentence is built of words they know, and the new word
     * sits in the middle of it.
     *
     * The rows are read in the order the `ord` column gives them and
     * the first four are kept -- a learner who is guessing does not
     * read five sentences. The `ord` column is the rank the pipeline
     * wrote, so the first rows are the ones it judged the best.
     *
     * The table `word_example` is built by the pipeline. When it is
     * not in the content database yet, the query fails and the learner
     * is shown no example at all -- the screen works without it.
     *
     * @param hanzi the word the sentences are examples OF
     */
    fun examplesFor(hanzi: String): List<ExampleEntry> {
        if (hanzi.isBlank()) return emptyList()
        return try {
            read { db ->
                db.rawQuery(
                    """
                    SELECT hanzi, sentence, pinyin, translation_bg
                    FROM word_example
                    WHERE hanzi = ?
                    ORDER BY ord
                    LIMIT 4
                    """.trimIndent(),
                    arrayOf(hanzi),
                ).use { c ->
                    buildList {
                        while (c.moveToNext()) {
                            add(
                                ExampleEntry(
                                    hanzi = c.str("hanzi"),
                                    sentence = c.str("sentence"),
                                    pinyin = c.str("pinyin"),
                                    translationBg = c.str("translation_bg"),
                                ),
                            )
                        }
                    }
                }
            } ?: emptyList()
        } catch (e: android.database.sqlite.SQLiteException) {
            // The table is not in the content database yet. There is
            // nothing to show, and nothing is broken.
            emptyList()
        }
    }

    /**
     * Batched lookup of words by hanzi, avoiding N+1 SQLite queries when
     * opening a lesson or review session.
     */
    fun wordsByHanzi(hanziList: Collection<String>): Map<String, WordEntry> {
        val unique = hanziList.filter { it.isNotBlank() }.distinct()
        if (unique.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, WordEntry>()
        unique.chunked(CHARACTER_BATCH).forEach { batch ->
            val placeholders = batch.joinToString(",") { "?" }
            read { db ->
                db.rawQuery(
                    """
                    SELECT $WORD_COLUMNS
                    FROM words WHERE hanzi IN ($placeholders)
                    """.trimIndent(),
                    batch.toTypedArray(),
                ).use { c ->
                    while (c.moveToNext()) {
                        val entry = c.toWordEntry()
                        result.putIfAbsent(entry.hanzi, entry)
                    }
                }
            }
        }
        return result
    }

    /**
     * Batched lookup of stroke-order character entries.
     */
    fun charactersByChars(chars: Collection<String>): Map<String, CharacterEntry> {
        val unique = chars.filter { it.isNotBlank() }.distinct()
        if (unique.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, CharacterEntry>()
        unique.chunked(CHARACTER_BATCH).forEach { batch ->
            val placeholders = batch.joinToString(",") { "?" }
            read { db ->
                db.rawQuery(
                    "SELECT char, strokes, radical, definition, medians FROM characters WHERE char IN ($placeholders)",
                    batch.toTypedArray(),
                ).use { c ->
                    while (c.moveToNext()) {
                        val entry = CharacterEntry(
                            char = c.str("char"),
                            strokes = c.int("strokes"),
                            radical = c.str("radical"),
                            definition = c.str("definition"),
                            medians = c.str("medians"),
                        )
                        result.putIfAbsent(entry.char, entry)
                    }
                }
            }
        }
        return result
    }

    /**
     * Batched lookup of the best (lowest `ord`) example sentence for each word.
     */
    fun firstExamplesFor(hanziList: Collection<String>): Map<String, ExampleEntry> {
        val unique = hanziList.filter { it.isNotBlank() }.distinct()
        if (unique.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, ExampleEntry>()
        return try {
            unique.chunked(CHARACTER_BATCH).forEach { batch ->
                val placeholders = batch.joinToString(",") { "?" }
                read { db ->
                    db.rawQuery(
                        """
                        SELECT hanzi, sentence, pinyin, translation_bg
                        FROM word_example
                        WHERE hanzi IN ($placeholders)
                        ORDER BY hanzi, ord
                        """.trimIndent(),
                        batch.toTypedArray(),
                    ).use { c ->
                        while (c.moveToNext()) {
                            val hanzi = c.str("hanzi")
                            if (hanzi !in result) {
                                result[hanzi] = ExampleEntry(
                                    hanzi = hanzi,
                                    sentence = c.str("sentence"),
                                    pinyin = c.str("pinyin"),
                                    translationBg = c.str("translation_bg"),
                                )
                            }
                        }
                    }
                }
            }
            result
        } catch (e: android.database.sqlite.SQLiteException) {
            emptyMap()
        }
    }

    /**
     * Preloads the lightweight in-memory dictionary & character lookup maps
     * used by tap-to-circle meaning balloons. Call on Dispatchers.IO.
     */
    fun preloadLookupCache() {
        val db = provider.database ?: return
        val dbPath = db.path
        if (cachedLookupDbPath == dbPath && cachedWordLookup.isNotEmpty()) return
        synchronized(lookupLock) {
            if (cachedLookupDbPath == dbPath && cachedWordLookup.isNotEmpty()) return
            val words = HashMap<String, WordLookupEntry>(12_000)
            read { database ->
                database.rawQuery(
                    "SELECT hanzi, pinyin, gloss_bg, gloss_en, gloss_source, audio FROM words ORDER BY (freq IS NULL), freq",
                    null,
                ).use { c ->
                    while (c.moveToNext()) {
                        val hanzi = c.str("hanzi")
                        if (hanzi.isBlank() || hanzi in words) continue
                        val glossBg = GlossText.bulgarian(c.str("gloss_bg"), c.str("gloss_source"))
                        val meaning = glossBg.ifBlank { GlossText.english(c.str("gloss_en")) }
                        if (meaning.isBlank()) continue
                        words[hanzi] = WordLookupEntry(
                            hanzi = hanzi,
                            pinyin = c.str("pinyin"),
                            meaning = meaning,
                            audio = c.strOrNull("audio")?.takeIf { it.isNotBlank() },
                        )
                    }
                }
            }
            val chars = HashMap<String, CharLookupEntry>(3_200)
            read { database ->
                database.rawQuery(
                    "SELECT char, strokes, radical, definition FROM characters",
                    null,
                ).use { c ->
                    while (c.moveToNext()) {
                        val ch = c.str("char")
                        if (ch.isBlank() || ch in chars) continue
                        chars[ch] = CharLookupEntry(
                            char = ch,
                            definition = c.str("definition"),
                            radical = c.str("radical"),
                            strokes = c.int("strokes"),
                        )
                    }
                }
            }
            cachedWordLookup = words
            cachedCharLookup = chars
            cachedLookupDbPath = dbPath
        }
    }

    /**
     * Instant offline lookup of the Chinese character at [index] inside [text].
     * Uses the in-memory lookup map once preloaded (sub-millisecond).
     */
    fun lookupCharacterInText(text: String, index: Int): HanziLookupResult? {
        if (cachedLookupDbPath != provider.database?.path || cachedWordLookup.isEmpty()) {
            preloadLookupCache()
        }
        return HanziLookup.resolve(
            text = text,
            index = index,
            words = cachedWordLookup,
            characters = cachedCharLookup,
        )
    }

    /**
     * The characters of the words the learner has already met.
     *
     * It is the measure of what the learner can read: a sentence made
     * of these characters is a sentence they can work out, and a
     * sentence with other characters in it is not.
     *
     * The words are read in batches -- one query for a few hundred
     * words -- instead of one query per word: a learner with a few
     * hundred cards in the queue would otherwise spend a second of the
     * app's time waiting for the phone.
     *
     * The characters come from the dictionary, not from the card ids:
     * the id of a card is the hanzi of the word, and the hanzi of a
     * word is made of characters. An id the dictionary does not know
     * contributes its own characters, because the learner met them
     * either way.
     */
    suspend fun knownCharacters(): Set<String> {
        val learned = srsDao.allLearnedItemIds()
        if (learned.isEmpty()) return emptySet()

        val characters = mutableSetOf<String>()
        learned.distinct().chunked(CHARACTER_BATCH).forEach { batch ->
            val placeholders = batch.joinToString(",") { "?" }
            // The words of the dictionary that the learner met, in one
            // query for the whole batch.
            val words: Set<String> = read { db ->
                db.rawQuery(
                    "SELECT hanzi FROM words WHERE hanzi IN ($placeholders)",
                    batch.toTypedArray(),
                ).use { c -> c.collectStrings("hanzi").toSet() }
            } ?: emptySet()
            // The word of the dictionary, or the id itself when the
            // word has left the dictionary: the learner met its
            // characters either way.
            (words + (batch.toSet() - words)).forEach { word ->
                word.forEach { ch -> characters.add(ch.toString()) }
            }
        }
        return characters
    }

    private companion object {
        /**
         * How many words are read in one query.
         *
         * SQLite takes 999 bound arguments by default, and the query
         * is faster with a few hundred rows than with a few thousand.
         */
        const val CHARACTER_BATCH = 400
        const val WORD_COLUMNS =
            "hanzi, pinyin, pinyin_tones, pos, gloss_en, gloss_bg, hsk_level, " +
                "is_verb, freq, audio, gloss_source, bg_lemma, bg_upos, bg_pos_bg, bg_morph"
        const val WORD_COLUMNS_W =
            "w.hanzi, w.pinyin, w.pinyin_tones, w.pos, w.gloss_en, w.gloss_bg, w.hsk_level, " +
                "w.is_verb, w.freq, w.audio, w.gloss_source, w.bg_lemma, w.bg_upos, w.bg_pos_bg, w.bg_morph"
    }
}

private fun Cursor.toWordEntry() = WordEntry(
    hanzi = str("hanzi"),
    pinyin = str("pinyin"),
    pinyinTones = str("pinyin_tones"),
    pos = str("pos"),
    glossEn = str("gloss_en"),
    glossBg = str("gloss_bg"),
    hskLevel = str("hsk_level"),
    isVerb = int("is_verb") == 1,
    freq = if (isNull("freq")) null else getInt("freq"),
    audio = strOrNull("audio"),
    glossSource = str("gloss_source"),
    bgLemma = strOrNull("bg_lemma").orEmpty(),
    bgUpos = strOrNull("bg_upos").orEmpty(),
    bgPosBg = strOrNull("bg_pos_bg").orEmpty(),
    bgMorph = strOrNull("bg_morph").orEmpty(),
)

private fun Cursor.toSentenceEntry() = SentenceEntry(
    id = getLong("id"),
    hanzi = str("hanzi"),
    pinyin = str("pinyin"),
    translationEn = str("translation_en"),
    translationBg = str("translation_bg"),
    audioPath = strOrNull("audio_path"),
)

private fun Cursor.str(name: String): String = getString(getColumnIndexOrThrow(name)) ?: ""

/**
 * The LIKE pattern for a query, with the wildcards escaped and the case
 * folded.
 *
 * ESCAPING: `%` and `_` are LIKE wildcards. A learner who types "%"
 * asks for every word there is, and a learner who types "a_b" asks for
 * "axb" too. The backslash escapes them, and the ESCAPE clause in the
 * query tells SQLite what the escape character is.
 *
 * FOLDING: `lowercase()` folds Unicode properly, so the Cyrillic query
 * is folded the way the shadow column is. The ASCII part of the query
 * is folded too, which is harmless: LIKE folds ASCII on its own.
 */
private fun likePattern(query: String): String {
    val escaped = query
        .replace("\\", "\\\\")
        .replace("%", "\\%")
        .replace("_", "\\_")
    return "%${escaped.lowercase()}%"
}

private fun Cursor.strOrNull(name: String): String? {
    val idx = getColumnIndex(name)
    return if (idx < 0 || isNull(idx)) null else getString(idx)
}

private fun Cursor.int(name: String): Int = getInt(getColumnIndexOrThrow(name))

// The platform Cursor accessors take an Int column index. These overloads
// take the column NAME instead: the member getInt(Int) is not applicable to
// a String argument, so the call site resolves to the extension. Using the
// name keeps the SQL in one place instead of repeating column indexes.
private fun Cursor.getInt(name: String): Int = getInt(getColumnIndexOrThrow(name))

private fun Cursor.getLong(name: String): Long = getLong(getColumnIndexOrThrow(name))

private fun Cursor.isNull(name: String): Boolean = isNull(getColumnIndexOrThrow(name))

private inline fun Cursor.collectStrings(column: String): List<String> = buildList {
    val idx = getColumnIndex(column)
    if (idx >= 0) {
        while (moveToNext()) {
            add(getString(idx) ?: "")
        }
    }
}
