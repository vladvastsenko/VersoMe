package fi.vladi.versome.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import fi.vladi.versome.avatar.*
import fi.vladi.versome.game.Catalog
import fi.vladi.versome.game.CatalogLocalization
import fi.vladi.versome.game.Languages
import fi.vladi.versome.game.Session
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.util.Locale

private val Context.settingsStore by preferencesDataStore("versome_settings")
private val codec = Json { ignoreUnknownKeys = true }

data class Settings(val name: String = "", val language: String = deviceLanguage(), val theme: String = "system", val appearance: Appearance? = null, val favorites: Set<String> = emptySet())
fun deviceLanguage(): String = Languages.availableOrEnglish(Locale.getDefault().language)

class Preferences(private val context: Context) {
    private val name = stringPreferencesKey("name")
    private val language = stringPreferencesKey("language")
    private val theme = stringPreferencesKey("theme")
    private val session = stringPreferencesKey("active_session")
    private val appearance = stringPreferencesKey("appearance_v1")
    private val favorites = stringSetPreferencesKey("favorite_character_ids")
    val settings: Flow<Settings> = context.settingsStore.data.map {
        Settings(it[name].orEmpty(), it[language]?.let(Languages::availableOrEnglish) ?: deviceLanguage(), it[theme] ?: "system", AvatarScenes.decodeAppearance(it[appearance]), it[favorites].orEmpty().toSet())
    }
    suspend fun toggleFavorite(id: String) {
        context.settingsStore.edit { state ->
            val current = state[favorites].orEmpty()
            state[favorites] = if (id in current) current - id else current + id
        }
    }
    suspend fun mergeCollectionPreferences(ids: Set<String>, saved: Appearance?) {
        context.settingsStore.edit { state ->
            if (ids.isNotEmpty()) state[favorites] = state[favorites].orEmpty() + ids
            if (saved != null && AvatarScenes.decodeAppearance(state[appearance]) == null)
                state[appearance] = AvatarScenes.encodeAppearance(saved)
        }
    }
    suspend fun name(value: String) { context.settingsStore.edit { it[name] = value.trim().take(40) } }
    suspend fun language(value: String) { require(value in Languages.active); context.settingsStore.edit { it[language] = value } }
    suspend fun theme(value: String) { require(value in setOf("system","dark","light")); context.settingsStore.edit { it[theme] = value } }
    suspend fun session(): Session? = context.settingsStore.data.first()[session]?.let { runCatching { codec.decodeFromString(Session.serializer(), it) }.getOrNull() }
    suspend fun saveSession(value: Session?, remember: Appearance? = null) {
        context.settingsStore.edit {
            if (value == null) it.remove(session) else it[session] = codec.encodeToString(Session.serializer(), value)
            if (remember != null) it[appearance] = AvatarScenes.encodeAppearance(remember)
        }
    }
    suspend fun saveAppearance(value: Appearance?) {
        context.settingsStore.edit { if (value == null) it.remove(appearance) else it[appearance] = AvatarScenes.encodeAppearance(value) }
    }
    suspend fun removeAllAppearance(): Session? {
        var cleaned: Session? = null
        context.settingsStore.edit {
            it.remove(appearance)
            val active = it[session]?.let { raw -> runCatching { codec.decodeFromString(Session.serializer(), raw) }.getOrNull() }
            cleaned = active?.copy(appearance = null)
            val sanitized = cleaned
            if (sanitized != null) it[session] = codec.encodeToString(Session.serializer(), sanitized)
            else it.remove(session)
        }
        return cleaned
    }
}
@Entity(tableName = "results")
data class ResultRow(
    @PrimaryKey val id: String,
    val universeId: String,
    val characterId: String,
    val profile: String,
    val createdAt: Long,
    val catalogVersion: Int,
    val appearanceSnapshot: String? = null
) {
    fun avatarScene(): AvatarScene? = AvatarScenes.decode(appearanceSnapshot, universeId, characterId)
}
@Dao
interface ResultsDao {
    @Query("SELECT * FROM results ORDER BY createdAt DESC") fun observe(): Flow<List<ResultRow>>
    @Query("SELECT * FROM results ORDER BY createdAt DESC") suspend fun snapshot(): List<ResultRow>
    @Query("SELECT DISTINCT characterId FROM results") suspend fun unlocked(): List<String>
    @Query("SELECT * FROM results WHERE id = :id LIMIT 1") suspend fun byId(id: String): ResultRow?
    @Query("UPDATE results SET appearanceSnapshot = NULL WHERE appearanceSnapshot IS NOT NULL") suspend fun removeAppearance()
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(result: ResultRow): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertAll(results: List<ResultRow>): List<Long>
}
@Database(entities = [ResultRow::class, QuestRun::class, BookDraft::class], version = 6, exportSchema = false)
abstract class VersoDatabase : RoomDatabase() {
    abstract fun results(): ResultsDao
    abstract fun quests(): QuestDao
    abstract fun bookDrafts(): BookDraftDao
    companion object {
        internal val MIGRATION_1_2 = object : Migration(1,2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE results ADD COLUMN appearanceSnapshot TEXT")
            }
        }
        internal val MIGRATION_2_3 = object : Migration(2,3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS quest_runs (id TEXT NOT NULL PRIMARY KEY, resultId TEXT NOT NULL, characterId TEXT NOT NULL, questId TEXT NOT NULL, path TEXT NOT NULL, createdAt INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_quest_runs_resultId ON quest_runs(resultId)")
            }
        }
        internal val MIGRATION_3_4 = object : Migration(3,4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE quest_runs ADD COLUMN completedAt INTEGER")
                db.execSQL("ALTER TABLE quest_runs ADD COLUMN completionDay INTEGER")
            }
        }
        internal val MIGRATION_4_5 = object : Migration(4,5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS book_drafts (resultId TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, chapterIds TEXT NOT NULL, coverRunId TEXT, coverPanel INTEGER NOT NULL, theme TEXT NOT NULL, includeAvatar INTEGER NOT NULL)")
            }
        }
        internal val MIGRATION_5_6 = object : Migration(5,6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE book_drafts_new (resultId TEXT NOT NULL, title TEXT NOT NULL, chapterIds TEXT NOT NULL, coverRunId TEXT, coverPanel INTEGER NOT NULL, theme TEXT NOT NULL, includeAvatar INTEGER NOT NULL, bookId TEXT NOT NULL PRIMARY KEY, updatedAt INTEGER NOT NULL)")
                db.execSQL("INSERT INTO book_drafts_new (resultId,title,chapterIds,coverRunId,coverPanel,theme,includeAvatar,bookId,updatedAt) SELECT resultId,title,chapterIds,coverRunId,coverPanel,theme,includeAvatar,resultId,0 FROM book_drafts")
                db.execSQL("DROP TABLE book_drafts")
                db.execSQL("ALTER TABLE book_drafts_new RENAME TO book_drafts")
                db.execSQL("CREATE INDEX index_book_drafts_resultId ON book_drafts(resultId)")
            }
        }
        @Volatile private var instance: VersoDatabase? = null
        fun get(context: Context): VersoDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, VersoDatabase::class.java, "versome.db")
                .addMigrations(MIGRATION_1_2,MIGRATION_2_3,MIGRATION_3_4,MIGRATION_4_5,MIGRATION_5_6).build().also { instance = it }
        }
    }
}
fun loadCatalog(context: Context): Catalog {
    val assets = context.assets
    val catalog = assets.open("catalog.json").bufferedReader(Charsets.UTF_8).use {
        codec.decodeFromString(Catalog.serializer(),it.readText())
    }
    val packs = assets.list("catalog-i18n").orEmpty().filter { it.endsWith(".json") }.associate { file ->
        file.removeSuffix(".json") to assets.open("catalog-i18n/$file").bufferedReader(Charsets.UTF_8).use {
            codec.decodeFromString<Map<String,String>>(it.readText())
        }
    }
    return CatalogLocalization.withPacks(catalog,packs,Languages.active.keys)
}
