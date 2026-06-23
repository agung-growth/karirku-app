package com.example.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

// --- 1. ENTITIES ---

@Entity(tableName = "cv_table")
data class CvEntity(
    @PrimaryKey val id: Int = 1,
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val summary: String = "",
    val education: String = "",
    val experience: String = "",
    val skills: String = ""
)

@Entity(tableName = "roadmap_table")
data class RoadmapEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val description: String,
    val category: String, // SMA, Mahasiswa, Fresh Graduate
    val stepsJson: String, // JSON list of steps
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "test_result_table")
data class TestResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val category: String, // SMA, Mahasiswa, Fresh Graduate
    val answersJson: String, // JSON answers or results
    val recommendedCareer: String,
    val description: String,
    val reasoning: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "interview_table")
data class InterviewSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val jobPosition: String,
    val difficulty: String,
    val transcriptJson: String, // List of QA messages
    val evaluationScore: Int = 0,
    val feedbackText: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "course_table")
data class CourseEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val category: String, // Teknologi, Bisnis, Desain, Komunikasi
    val level: String, // Pemula, Menengah, Mahir
    val progress: Int = 0, // 0 - 100
    val isCompleted: Boolean = false,
    val modulesJson: String // String modules separated by |
)

// --- 2. DAOS ---

@Dao
interface CareerDao {
    // CV
    @Query("SELECT * FROM cv_table WHERE id = 1 LIMIT 1")
    fun getCvFlow(): Flow<CvEntity?>

    @Query("SELECT * FROM cv_table WHERE id = 1 LIMIT 1")
    suspend fun getCvDirect(): CvEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCv(cv: CvEntity)

    // Roadmap
    @Query("SELECT * FROM roadmap_table ORDER BY timestamp DESC")
    fun getAllRoadmaps(): Flow<List<RoadmapEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoadmap(roadmap: RoadmapEntity)

    @Query("DELETE FROM roadmap_table WHERE id = :id")
    suspend fun deleteRoadmap(id: Int)

    // Test Results
    @Query("SELECT * FROM test_result_table ORDER BY timestamp DESC")
    fun getAllTestResults(): Flow<List<TestResultEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTestResult(result: TestResultEntity)

    // Interviews
    @Query("SELECT * FROM interview_table ORDER BY timestamp DESC")
    fun getAllInterviews(): Flow<List<InterviewSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInterview(interview: InterviewSessionEntity)

    // Courses
    @Query("SELECT * FROM course_table")
    fun getAllCourses(): Flow<List<CourseEntity>>

    @Query("SELECT * FROM course_table WHERE category = :category")
    fun getCoursesByCategory(category: String): Flow<List<CourseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourses(courses: List<CourseEntity>)

    @Query("UPDATE course_table SET progress = :progress, isCompleted = :isCompleted WHERE id = :courseId")
    suspend fun updateCourseProgress(courseId: String, progress: Int, isCompleted: Boolean)
}

// --- 3. DATABASE ---

@Database(
    entities = [
        CvEntity::class,
        RoadmapEntity::class,
        TestResultEntity::class,
        InterviewSessionEntity::class,
        CourseEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun careerDao(): CareerDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "karierku_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

// --- 4. REPOSITORY ---

class CareerRepository(private val dao: CareerDao) {
    val cv: Flow<CvEntity?> = dao.getCvFlow()
    val roadmaps: Flow<List<RoadmapEntity>> = dao.getAllRoadmaps()
    val testResults: Flow<List<TestResultEntity>> = dao.getAllTestResults()
    val interviews: Flow<List<InterviewSessionEntity>> = dao.getAllInterviews()
    val courses: Flow<List<CourseEntity>> = dao.getAllCourses()

    suspend fun getCvDirect(): CvEntity? = dao.getCvDirect()
    suspend fun saveCv(cv: CvEntity) = dao.saveCv(cv)
    suspend fun insertRoadmap(roadmap: RoadmapEntity) = dao.insertRoadmap(roadmap)
    suspend fun deleteRoadmap(id: Int) = dao.deleteRoadmap(id)
    suspend fun insertTestResult(result: TestResultEntity) = dao.insertTestResult(result)
    suspend fun insertInterview(interview: InterviewSessionEntity) = dao.insertInterview(interview)
    suspend fun updateCourseProgress(courseId: String, progress: Int, isCompleted: Boolean) =
        dao.updateCourseProgress(courseId, progress, isCompleted)
    suspend fun insertCourses(courses: List<CourseEntity>) = dao.insertCourses(courses)
}
