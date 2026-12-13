package com.spotshare.app.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import com.spotshare.app.data.model.Post

@Entity(tableName = "cached_posts", primaryKeys = ["cacheKey", "id"])
data class CachedPost(
    val cacheKey: String,
    val position: Int,
    val id: Int,
    val authorId: Int,
    val authorUsername: String,
    val type: String,
    val category: String,
    val title: String,
    val body: String,
    val imageUrl: String?,
    val thumbUrl: String?,
    val source: String,
    val latitude: Double?,
    val longitude: Double?,
    val deviceTilt: Double?,
    val views: Int,
    val likes: Int,
    val dislikes: Int,
    val comments: Int,
    val ratingAvg: Double,
    val ratingCount: Int,
    val createdAt: String,
)

fun Post.toCached(key: String, position: Int) = CachedPost(
    key, position, id, authorId, authorUsername, type, category, title, body, imageUrl, thumbUrl,
    source, latitude, longitude, deviceTilt, views, likes, dislikes, comments, ratingAvg,
    ratingCount, createdAt,
)

fun CachedPost.toPost() = Post(
    id, authorId, authorUsername, type, category, title, body, imageUrl, thumbUrl, source,
    latitude, longitude, deviceTilt, views, likes, dislikes, comments, ratingAvg, ratingCount,
    createdAt,
)

@Dao
abstract class PostDao {
    @Query("SELECT * FROM cached_posts WHERE cacheKey = :key ORDER BY position")
    abstract suspend fun get(key: String): List<CachedPost>

    @Query("SELECT * FROM cached_posts WHERE id = :id LIMIT 1")
    abstract suspend fun byId(id: Int): CachedPost?

    @Query("DELETE FROM cached_posts WHERE cacheKey = :key")
    abstract suspend fun clear(key: String)

    @Query("DELETE FROM cached_posts")
    abstract suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAll(posts: List<CachedPost>)

    @Transaction
    open suspend fun replace(key: String, posts: List<CachedPost>) {
        clear(key)
        insertAll(posts)
    }
}

@Database(entities = [CachedPost::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun postDao(): PostDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "spotshare.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
