package bg.hanzi.learn.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/**
 * User-owned state. The read-only content (dictionary, vocabulary, grammar)
 * lives in a separate content.db that is shipped as an asset and copied on
 * first launch — it never needs migration.
 */
@Entity(tableName = "srs_card")
data class SrsCardEntity(
    @PrimaryKey val itemId: String,
    val level: String,
    val dueAt: Long,
    val stability: Double,
    val difficulty: Double,
    val reps: Int,
    val lapses: Int,
    val state: Int,
    val lastReviewAt: Long?,
)

@Entity(tableName = "daily_stats")
data class DailyStatsEntity(
    @PrimaryKey val day: String,
    val reviews: Int,
    val correct: Int,
    val newWords: Int,
)

@Dao
interface SrsCardDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(card: SrsCardEntity)

    @Query("SELECT * FROM srs_card WHERE dueAt <= :now ORDER BY dueAt ASC LIMIT :limit")
    suspend fun dueCards(now: Long, limit: Int): List<SrsCardEntity>

    @Query("SELECT COUNT(*) FROM srs_card WHERE dueAt <= :now")
    fun dueCount(now: Long): Flow<Int>

    /**
     * The cards that come due in a window of time.
     *
     * The card of a taught word is due at the START of tomorrow, so
     * the cards of tomorrow are the words the learner met today. The
     * path screen shows that number on a day when there is nothing to
     * review, so the learner can see that the review system exists
     * before it has anything for them -- without it, the review
     * button simply is not on the screen on day one and the learner
     * finds out about it on day two.
     *
     * @param from the start of the window
     * @param until the end of the window
     */
    @Query("SELECT COUNT(*) FROM srs_card WHERE dueAt >= :from AND dueAt < :until")
    fun dueCountBetween(from: Long, until: Long): Flow<Int>

    @Query("SELECT * FROM srs_card WHERE itemId = :itemId LIMIT 1")
    suspend fun findById(itemId: String): SrsCardEntity?

    @Query("SELECT COUNT(*) FROM srs_card")
    fun totalCards(): Flow<Int>

    /** The same count, read once instead of observed. */
    @Query("SELECT COUNT(*) FROM srs_card")
    suspend fun totalCardsOnce(): Int

    @Query("SELECT COUNT(*) FROM srs_card WHERE level = :level")
    suspend fun learnedCount(level: String): Int

    /**
     * The words the learner has met, for the given levels.
     *
     * The review screen needs them so it can offer the words the
     * learner has NOT met yet: without that it offered the same first
     * words of the level for ever.
     */
    @Query("SELECT itemId FROM srs_card WHERE level IN (:levels)")
    suspend fun learnedItemIds(levels: List<String>): List<String>

    /**
     * Every word the learner has met, whatever level it is on.
     *
     * The learning path is not organised by HSK level, so the words of
     * the path cannot be found by level: a lesson may hold words of
     * several levels, and the review of a lesson needs everything the
     * learner already knows.
     */
    @Query("SELECT itemId FROM srs_card")
    suspend fun allLearnedItemIds(): List<String>
}

@Dao
interface DailyStatsDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(stats: DailyStatsEntity)

    @Query("SELECT * FROM daily_stats WHERE day = :day")
    fun forDay(day: String): Flow<DailyStatsEntity?>

    @Query("SELECT COALESCE(SUM(reviews), 0) FROM daily_stats WHERE day >= :since")
    fun reviewsSince(since: String): Flow<Int>

    /**
     * The days that have at least one review, newest first.
     *
     * The streak is computed from this list rather than in SQL: a streak
     * is a run of consecutive days, and expressing that in SQLite needs
     * a recursive query that is much harder to read than the loop that
     * consumes this list.
     */
    @Query("SELECT day FROM daily_stats WHERE reviews > 0 ORDER BY day DESC")
    fun activeDays(): Flow<List<String>>

    /**
     * Record one graded review.
     *
     * The counters are incremented in the database rather than read,
     * written and written back, so two reviews in the same second
     * cannot lose one another.
     */
    @Query(
        """
        INSERT INTO daily_stats (day, reviews, correct, newWords)
        VALUES (:day, :reviews, :correct, :newWords)
        ON CONFLICT(day) DO UPDATE SET
            reviews = reviews + :reviews,
            correct = correct + :correct,
            newWords = newWords + :newWords
        """
    )
    suspend fun recordReview(day: String, reviews: Int, correct: Int, newWords: Int)
}

@Database(
    entities = [
        SrsCardEntity::class,
        DailyStatsEntity::class,
        LessonProgressEntity::class,
        BadgeEntity::class,
        LearnerSettingEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class HanziUserDatabase : RoomDatabase() {
    abstract fun srsCardDao(): SrsCardDao
    abstract fun dailyStatsDao(): DailyStatsDao
    abstract fun lessonProgressDao(): LessonProgressDao
    abstract fun badgeDao(): BadgeDao
    abstract fun learnerSettingDao(): LearnerSettingDao
}
