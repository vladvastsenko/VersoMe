package fi.vladi.versome.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import fi.vladi.versome.game.Catalog
import fi.vladi.versome.game.Session
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.util.Locale

private val Context.settingsStore by preferencesDataStore("versome_settings")
private val codec = Json { ignoreUnknownKeys = true }

data class Settings(val name: String = "", val language: String = deviceLanguage(), val theme: String = "system")
fun deviceLanguage(): String = Locale.getDefault().language.takeIf { it == "ru" } ?: "en"

class Preferences(private val context: Context) {
    private val name = stringPreferencesKey("name")
    private val language = stringPreferencesKey("language")
    private val theme = stringPreferencesKey("theme")
    private val session = stringPreferencesKey("active_session")
    val settings: Flow<Settings> = context.settingsStore.data.map {
        Settings(it[name].orEmpty(), it[language] ?: deviceLanguage(), it[theme] ?: "system")
    }
    suspend fun name(value: String) { context.settingsStore.edit { it[name] = value.trim().take(40) } }
    suspend fun language(value: String) { require(value in setOf("en","ru")); context.settingsStore.edit { it[language] = value } }
    suspend fun theme(value: String) { require(value in setOf("system","dark","light")); context.settingsStore.edit { it[theme] = value } }
    suspend fun session(): Session? = context.settingsStore.data.first()[session]?.let { runCatching { codec.decodeFromString(Session.serializer(), it) }.getOrNull() }
    suspend fun saveSession(value: Session?) {
        context.settingsStore.edit { if (value == null) it.remove(session) else it[session] = codec.encodeToString(Session.serializer(), value) }
    }
}
@Entity(tableName = "results")
data class ResultRow(
    @PrimaryKey val id: String,
    val universeId: String,
    val characterId: String,
    val profile: String,
    val createdAt: Long,
    val catalogVersion: Int
)
@Dao
interface ResultsDao {
    @Query("SELECT * FROM results ORDER BY createdAt DESC") fun observe(): Flow<List<ResultRow>>
    @Query("SELECT * FROM results ORDER BY createdAt DESC") suspend fun snapshot(): List<ResultRow>
    @Query("SELECT DISTINCT characterId FROM results") suspend fun unlocked(): List<String>
    @Query("SELECT * FROM results WHERE id = :id LIMIT 1") suspend fun byId(id: String): ResultRow?
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(result: ResultRow): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertAll(results: List<ResultRow>): List<Long>
}
@Database(entities = [ResultRow::class], version = 1, exportSchema = false)
abstract class VersoDatabase : RoomDatabase() {
    abstract fun results(): ResultsDao
    companion object {
        @Volatile private var instance: VersoDatabase? = null
        fun get(context: Context): VersoDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, VersoDatabase::class.java, "versome.db")
                .build().also { instance = it }
        }
    }
}
fun loadCatalog(context: Context): Catalog =
    context.assets.open("catalog.json").bufferedReader().use { codec.decodeFromString(Catalog.serializer(), it.readText()) }
