package com.music.saturn.backend

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "liked_songs")
data class LikedSongEntity(
    @PrimaryKey val songId: String,
    val likedAt: Long,
)

@Entity(tableName = "recent_songs")
data class RecentSongEntity(
    @PrimaryKey val songId: String,
    val playedAt: Long,
    val progressMs: Long = 0L,
)

@Entity(tableName = "recent_searches")
data class RecentSearchEntity(
    @PrimaryKey val query: String,
    val searchedAt: Long,
)

@Entity(tableName = "cached_songs")
data class CachedSongEntity(
    @PrimaryKey val id: String,
    val videoId: String?,
    val title: String,
    val artistId: String,
    val artistName: String,
    val albumId: String,
    val albumTitle: String,
    val artworkRes: Int,
    val artworkUrl: String?,
    val durationSeconds: Int,
    val trackNumber: Int,
    val year: Int,
    val genre: String,
    val moods: String,
    val explicit: Boolean,
    val lyrics: String?,
) {
    companion object {
        const val MOOD_SEPARATOR = "\u001f"
    }
}

@Entity(tableName = "library_items")
data class LibraryItemEntity(
    @PrimaryKey val itemKey: String,
    val type: String,
    val itemId: String,
    val title: String,
    val subtitle: String,
    val description: String,
    val artworkUrl: String?,
    val addedAt: Long,
)

@Entity(tableName = "player_state")
data class PlayerStateEntity(
    @PrimaryKey val id: Int = 0,
    val queueIds: String,
    val currentIndex: Int,
    val positionMs: Long,
    val shuffle: Boolean,
    val repeatMode: String,
    val radioActive: Boolean,
    val radioSeedId: String?,
    val updatedAt: Long,
)

@Entity(tableName = "cached_lyrics")
data class CachedLyricsEntity(
    @PrimaryKey val songId: String,
    val plain: String?,
    val syncedJson: String?,
    val source: String,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Dao
interface LikedSongsDao {
    @Query("SELECT * FROM liked_songs ORDER BY likedAt DESC")
    fun observeAll(): Flow<List<LikedSongEntity>>

    @Query("SELECT * FROM liked_songs ORDER BY likedAt DESC LIMIT 20")
    suspend fun getRecent(): List<LikedSongEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM liked_songs WHERE songId = :songId)")
    suspend fun exists(songId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: LikedSongEntity)

    @Query("DELETE FROM liked_songs WHERE songId = :songId")
    suspend fun delete(songId: String)
}

@Dao
interface RecentSongsDao {
    @Query("SELECT * FROM recent_songs ORDER BY playedAt DESC LIMIT 30")
    fun observeAll(): Flow<List<RecentSongEntity>>

    @Query("SELECT * FROM recent_songs ORDER BY playedAt DESC LIMIT 25")
    suspend fun getRecent(): List<RecentSongEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentSongEntity)

    @Query("UPDATE recent_songs SET progressMs = :progressMs WHERE songId = :songId")
    suspend fun updateProgress(songId: String, progressMs: Long)
}

@Dao
interface RecentSearchesDao {
    @Query("SELECT * FROM recent_searches ORDER BY searchedAt DESC LIMIT 10")
    fun observeAll(): Flow<List<RecentSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentSearchEntity)

    @Query("DELETE FROM recent_searches WHERE query = :query")
    suspend fun delete(query: String)

    @Query("DELETE FROM recent_searches")
    suspend fun clear()
}

@Dao
interface CachedSongsDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CachedSongEntity>)

    @Query("SELECT * FROM cached_songs")
    suspend fun getAll(): List<CachedSongEntity>

    @Query("SELECT * FROM cached_songs")
    fun observeAll(): Flow<List<CachedSongEntity>>
}

@Dao
interface LibraryDao {
    @Query("SELECT * FROM library_items ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<LibraryItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<LibraryItemEntity>)
}

@Dao
interface PlayerStateDao {
    @Query("SELECT * FROM player_state WHERE id = 0")
    suspend fun get(): PlayerStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PlayerStateEntity)
}

@Dao
interface CachedLyricsDao {
    @Query("SELECT * FROM cached_lyrics WHERE songId = :songId")
    suspend fun get(songId: String): CachedLyricsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CachedLyricsEntity)

    @Query("DELETE FROM cached_lyrics")
    suspend fun clear()
}

@Database(
    entities = [
        LikedSongEntity::class,
        RecentSongEntity::class,
        RecentSearchEntity::class,
        CachedSongEntity::class,
        LibraryItemEntity::class,
        PlayerStateEntity::class,
        CachedLyricsEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class BitChordDatabase : RoomDatabase() {
    abstract fun likedSongsDao(): LikedSongsDao
    abstract fun recentSongsDao(): RecentSongsDao
    abstract fun recentSearchesDao(): RecentSearchesDao
    abstract fun cachedSongsDao(): CachedSongsDao
    abstract fun libraryDao(): LibraryDao
    abstract fun playerStateDao(): PlayerStateDao
    abstract fun cachedLyricsDao(): CachedLyricsDao
}
