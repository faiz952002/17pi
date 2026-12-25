package com.seventeenpi.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/*
 * Learn New Skills progress (Dec 2026). Separate database: the protection and growth databases are untouched.
 * Course text ships inside the app (works offline); only the user's own progress is stored here, on this phone.
 */

@Entity(tableName = "chapter_state", primaryKeys = ["courseId", "chapterId"])
data class ChapterStateEntity(
    val courseId: String,
    val chapterId: String,
    val completedAt: Long? = null,
    /** Best chapter-quiz score in percent, or null if never taken. */
    val bestQuiz: Int? = null,
    val bookmarked: Boolean = false,
    /** Index of the first visible block: where reading continues. */
    val position: Int = 0,
    val note: String = "",
    /** Highlighted block indexes, comma separated. */
    val highlights: String = "",
    val lastOpened: Long = 0,
)

@Entity(tableName = "course_state")
data class CourseStateEntity(
    @PrimaryKey val courseId: String,
    val lastChapterId: String? = null,
    val lastOpened: Long = 0,
    val examBest: Int? = null,
    val projectText: String = "",
    val projectDoneAt: Long? = null,
    val certificateAt: Long? = null,
)

@Entity(tableName = "learn_day")
data class LearnDayEntity(@PrimaryKey val day: Long, val minutes: Int)

@Entity(tableName = "learn_profile")
data class LearnProfileEntity(
    @PrimaryKey val id: Int = 1,
    val level: String = "Beginner",
    val goal: String = "",
    val dailyMinutes: Int = 15,
    /** Name printed on certificates; typed by the user, optional. */
    val name: String = "",
)

@Dao
interface LearnDao {
    @Query("SELECT * FROM chapter_state") fun chapters(): Flow<List<ChapterStateEntity>>
    @Query("SELECT * FROM chapter_state WHERE courseId = :c AND chapterId = :ch") suspend fun chapter(c: String, ch: String): ChapterStateEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putChapter(e: ChapterStateEntity)

    @Query("SELECT * FROM course_state") fun courses(): Flow<List<CourseStateEntity>>
    @Query("SELECT * FROM course_state WHERE courseId = :c") suspend fun course(c: String): CourseStateEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putCourse(e: CourseStateEntity)

    @Query("SELECT * FROM learn_day") fun days(): Flow<List<LearnDayEntity>>
    @Query("SELECT * FROM learn_day WHERE day = :d") suspend fun day(d: Long): LearnDayEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putDay(e: LearnDayEntity)

    @Query("SELECT * FROM learn_profile WHERE id = 1") fun profile(): Flow<LearnProfileEntity?>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putProfile(e: LearnProfileEntity)

    @Query("DELETE FROM chapter_state") suspend fun clearChapters()
    @Query("DELETE FROM course_state") suspend fun clearCourses()
    @Query("DELETE FROM learn_day") suspend fun clearDays()
    @Query("DELETE FROM learn_profile") suspend fun clearProfile()
}

@Database(entities = [ChapterStateEntity::class, CourseStateEntity::class, LearnDayEntity::class, LearnProfileEntity::class], version = 1, exportSchema = true)
abstract class LearnDatabase : RoomDatabase() {
    abstract fun dao(): LearnDao

    companion object {
        fun create(context: Context): LearnDatabase =
            Room.databaseBuilder(context, LearnDatabase::class.java, "seventeenpi-learn.db").build()
    }
}
