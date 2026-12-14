package com.example.data.local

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
import com.example.model.AspectRatioOption
import com.example.model.AudioConfig
import com.example.model.BgMusicMood
import com.example.model.GeneratedScript
import com.example.model.PrivacyLevel
import com.example.model.ProjectStatus
import com.example.model.ScriptScene
import com.example.model.TransitionType
import com.example.model.VideoQuality
import com.example.model.VideoStyle
import com.example.model.VoiceDialect
import com.example.model.VoiceEmotion
import com.example.model.VoiceRole
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val creatorName: String,
    val slug: String,
    val title: String,
    val description: String,
    val style: String,
    val status: String,
    val privacy: String,
    val aspectRatio: String,
    val quality: String,
    val durationSec: Int,
    val scriptJson: String,
    val audioConfigJson: String,
    val outputMp4Path: String?,
    val outputFileSizeBytes: Long,
    val viewsCount: Int,
    val downloadsCount: Int,
    val sharesCount: Int,
    val errorMessage: String?,
    val updatedAtMillis: Long,
)

@Entity(tableName = "demo_renders")
data class DemoRenderEntity(
    @PrimaryKey val slug: String,
    val status: String,
    val filePath: String?,
    val fileSizeBytes: Long,
    val errorMessage: String?,
    val updatedAtMillis: Long,
)

@Entity(tableName = "download_history")
data class DownloadHistoryEntity(
    @PrimaryKey val id: String,
    val slug: String,
    val title: String,
    val filePath: String,
    val fileSizeBytes: Long,
    val quality: String,
    val downloadedAtMillis: Long,
)

@Entity(tableName = "local_logs")
data class LocalLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val level: String,
    val source: String,
    val message: String,
    val createdAtMillis: Long,
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProjectEntity?

    @Query("SELECT * FROM projects WHERE slug = :slug LIMIT 1")
    suspend fun getBySlug(slug: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface DemoRenderDao {
    @Query("SELECT * FROM demo_renders")
    fun observeAll(): Flow<List<DemoRenderEntity>>

    @Query("SELECT * FROM demo_renders WHERE slug = :slug LIMIT 1")
    suspend fun getBySlug(slug: String): DemoRenderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DemoRenderEntity)
}

@Dao
interface DownloadHistoryDao {
    @Query("SELECT * FROM download_history ORDER BY downloadedAtMillis DESC")
    fun observeAll(): Flow<List<DownloadHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: DownloadHistoryEntity)
}

@Dao
interface LocalLogDao {
    @Query("SELECT * FROM local_logs ORDER BY createdAtMillis DESC LIMIT 100")
    fun observeRecent(): Flow<List<LocalLogEntity>>

    @Insert
    suspend fun insert(entity: LocalLogEntity)

    @Query("DELETE FROM local_logs")
    suspend fun clearAll()
}

@Database(
    entities = [
        ProjectEntity::class,
        DemoRenderEntity::class,
        DownloadHistoryEntity::class,
        LocalLogEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class NegmDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun demoRenderDao(): DemoRenderDao
    abstract fun downloadHistoryDao(): DownloadHistoryDao
    abstract fun localLogDao(): LocalLogDao

    companion object {
        @Volatile
        private var INSTANCE: NegmDatabase? = null

        fun getInstance(context: Context): NegmDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NegmDatabase::class.java,
                    "negm_ai_studio.db",
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

object StudioJsonCodec {
    fun scriptToJson(script: GeneratedScript): String {
        val root = JSONObject()
        root.put("title", script.title)
        root.put("description", script.description)
        root.put("fullScript", script.fullScript)
        root.put("characterBible", script.characterBible)
        root.put("musicMood", script.musicMood)
        root.put("engineUsed", script.engineUsed)
        root.put("isLiveAi", script.isLiveAi)
        val scenesArr = JSONArray()
        script.scenes.forEach { scene ->
            scenesArr.put(
                JSONObject().apply {
                    put("sceneNumber", scene.sceneNumber)
                    put("durationSec", scene.durationSec)
                    put("title", scene.title)
                    put("backgroundDesc", scene.backgroundDesc)
                    put("characterAction", scene.characterAction)
                    put("motionDesc", scene.motionDesc)
                    put("cameraInstruction", scene.cameraInstruction)
                    put("sfxCue", scene.sfxCue)
                    put("musicMood", scene.musicMood)
                    put("voiceoverText", scene.voiceoverText)
                    put("subtitleText", scene.subtitleText)
                    put("transition", scene.transition.name)
                    if (!scene.imageOverlayPath.isNullOrBlank()) {
                        put("imageOverlayPath", scene.imageOverlayPath)
                    }
                }
            )
        }
        root.put("scenes", scenesArr)
        return root.toString()
    }

    fun scriptFromJson(raw: String): GeneratedScript? {
        if (raw.isBlank()) return null
        return runCatching {
            val root = JSONObject(raw)
            val arr = root.optJSONArray("scenes") ?: JSONArray()
            val scenes = (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                ScriptScene(
                    sceneNumber = obj.optInt("sceneNumber", idx + 1),
                    durationSec = obj.optInt("durationSec", 10).coerceIn(3, 60),
                    title = obj.optString("title", "Scene ${idx + 1}"),
                    backgroundDesc = obj.optString("backgroundDesc", ""),
                    characterAction = obj.optString("characterAction", ""),
                    motionDesc = obj.optString("motionDesc", ""),
                    cameraInstruction = obj.optString("cameraInstruction", ""),
                    sfxCue = obj.optString("sfxCue", ""),
                    musicMood = obj.optString("musicMood", ""),
                    voiceoverText = obj.optString("voiceoverText", ""),
                    subtitleText = obj.optString("subtitleText", ""),
                    transition = TransitionType.entries.firstOrNull {
                        it.name == obj.optString("transition")
                    } ?: TransitionType.PENCIL_DISSOLVE,
                    imageOverlayPath = obj.optString("imageOverlayPath").takeIf { it.isNotBlank() },
                )
            }
            GeneratedScript(
                title = root.optString("title", ""),
                description = root.optString("description", ""),
                fullScript = root.optString("fullScript", ""),
                characterBible = root.optString("characterBible", ""),
                musicMood = root.optString("musicMood", ""),
                scenes = scenes,
                engineUsed = root.optString("engineUsed", "NEGM Script Director"),
                isLiveAi = root.optBoolean("isLiveAi", false),
            )
        }.getOrNull()
    }

    fun audioToJson(config: AudioConfig): String {
        return JSONObject().apply {
            put("dialect", config.dialect.name)
            put("role", config.role.name)
            put("emotion", config.emotion.name)
            put("speed", config.speed.toDouble())
            put("pitch", config.pitch.toDouble())
            put("volume", config.volume.toDouble())
            put("bgMusic", config.bgMusic.name)
            put("musicVolume", config.musicVolume.toDouble())
            put("sfxEnabled", config.sfxEnabled)
            put("ambientRainOrWind", config.ambientRainOrWind)
            put("syncSubtitles", config.syncSubtitles)
        }.toString()
    }

    fun audioFromJson(raw: String): AudioConfig {
        if (raw.isBlank()) return AudioConfig()
        return runCatching {
            val obj = JSONObject(raw)
            AudioConfig(
                dialect = VoiceDialect.entries.firstOrNull { it.name == obj.optString("dialect") }
                    ?: VoiceDialect.EGYPTIAN_ARABIC,
                role = VoiceRole.entries.firstOrNull { it.name == obj.optString("role") }
                    ?: VoiceRole.STORYTELLER,
                emotion = VoiceEmotion.entries.firstOrNull { it.name == obj.optString("emotion") }
                    ?: VoiceEmotion.INSPIRING,
                speed = obj.optDouble("speed", 1.0).toFloat().coerceIn(0.5f, 2.0f),
                pitch = obj.optDouble("pitch", 1.0).toFloat().coerceIn(0.6f, 1.6f),
                volume = obj.optDouble("volume", 0.9).toFloat().coerceIn(0f, 1f),
                bgMusic = BgMusicMood.entries.firstOrNull { it.name == obj.optString("bgMusic") }
                    ?: BgMusicMood.GRAPHITE_LOFI,
                musicVolume = obj.optDouble("musicVolume", 0.35).toFloat().coerceIn(0f, 1f),
                sfxEnabled = obj.optBoolean("sfxEnabled", true),
                ambientRainOrWind = obj.optBoolean("ambientRainOrWind", true),
                syncSubtitles = obj.optBoolean("syncSubtitles", true),
            )
        }.getOrDefault(AudioConfig())
    }

    fun safeStyle(raw: String): VideoStyle =
        VideoStyle.entries.firstOrNull { it.name == raw } ?: VideoStyle.PENCIL_ANIME

    fun safeStatus(raw: String): ProjectStatus =
        ProjectStatus.entries.firstOrNull { it.name == raw } ?: ProjectStatus.DRAFT

    fun safePrivacy(raw: String): PrivacyLevel =
        PrivacyLevel.entries.firstOrNull { it.name == raw } ?: PrivacyLevel.PRIVATE

    fun safeAspect(raw: String): AspectRatioOption =
        AspectRatioOption.entries.firstOrNull { it.name == raw } ?: AspectRatioOption.RATIO_16_9

    fun safeQuality(raw: String): VideoQuality =
        VideoQuality.entries.firstOrNull { it.name == raw } ?: VideoQuality.HD_720P
}
