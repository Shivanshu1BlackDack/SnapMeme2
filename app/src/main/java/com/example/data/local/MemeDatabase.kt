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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "meme_templates")
data class MemeTemplateEntity(
    @PrimaryKey val id: String,
    val title: String,
    val drawableName: String,
    val imageUrl: String? = null,
    val sourceName: String = "Live Feed",
    val isUserImported: Boolean = false,
    val postLink: String? = null,
    val upvotes: Int = 0,
    val regionCode: String,
    val vibe: String,
    val tags: String,
    val defaultTop: String,
    val defaultBottom: String,
    val description: String,
    val usageCount: Int = 0
)

@Entity(tableName = "saved_stickers")
data class SavedStickerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val templateId: String,
    val drawableName: String,
    val imageUrl: String? = null,
    val title: String,
    val topCaption: String,
    val bottomCaption: String,
    val languageTag: String,
    val vibe: String,
    val chatContext: String,
    val accentCode: String,
    val isFavorite: Boolean = true,
    val shareCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface MemeDao {
    @Query(
        "SELECT * FROM meme_templates ORDER BY isUserImported DESC, usageCount DESC, upvotes DESC, title ASC"
    )
    fun observeTemplates(): Flow<List<MemeTemplateEntity>>

    @Query("SELECT * FROM meme_templates ORDER BY isUserImported DESC, usageCount DESC, upvotes DESC")
    suspend fun getTemplatesOnce(): List<MemeTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTemplates(templates: List<MemeTemplateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTemplate(template: MemeTemplateEntity)

    @Query("DELETE FROM meme_templates WHERE id = :id AND isUserImported = 1")
    suspend fun deleteUserTemplate(id: String)

    @Query("DELETE FROM meme_templates WHERE imageUrl IS NULL AND isUserImported = 0")
    suspend fun removeLegacyBundledTemplates()

    @Query("UPDATE meme_templates SET usageCount = usageCount + 1 WHERE id = :templateId")
    suspend fun incrementTemplateUsage(templateId: String)

    @Query("SELECT * FROM saved_stickers ORDER BY createdAt DESC")
    fun observeSavedStickers(): Flow<List<SavedStickerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedSticker(sticker: SavedStickerEntity): Long

    @Query("UPDATE saved_stickers SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE saved_stickers SET shareCount = shareCount + 1 WHERE id = :id")
    suspend fun incrementShareCount(id: Long)

    @Query("DELETE FROM saved_stickers WHERE id = :id")
    suspend fun deleteSavedSticker(id: Long)
}

@Database(
    entities = [MemeTemplateEntity::class, SavedStickerEntity::class],
    version = 2,
    exportSchema = false
)
abstract class MemeDatabase : RoomDatabase() {
    abstract fun memeDao(): MemeDao

    companion object {
        @Volatile
        private var instance: MemeDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE meme_templates ADD COLUMN imageUrl TEXT")
                db.execSQL("ALTER TABLE meme_templates ADD COLUMN sourceName TEXT NOT NULL DEFAULT 'Built-in'")
                db.execSQL("ALTER TABLE meme_templates ADD COLUMN isUserImported INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE meme_templates ADD COLUMN postLink TEXT")
                db.execSQL("ALTER TABLE meme_templates ADD COLUMN upvotes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE saved_stickers ADD COLUMN imageUrl TEXT")
                // Remove legacy AI-generated cartoon templates so the catalog uses real viral memes.
                db.execSQL("DELETE FROM meme_templates WHERE imageUrl IS NULL AND isUserImported = 0")
            }
        }

        fun getInstance(context: Context): MemeDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MemeDatabase::class.java,
                    "snapmeme.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}
