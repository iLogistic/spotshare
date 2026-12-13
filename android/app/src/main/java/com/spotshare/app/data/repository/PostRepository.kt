package com.spotshare.app.data.repository

import android.content.ContentResolver
import android.net.Uri
import com.spotshare.app.data.local.PostDao
import com.spotshare.app.data.local.toCached
import com.spotshare.app.data.local.toPost
import com.spotshare.app.data.model.Post
import com.spotshare.app.data.remote.ContentApi
import com.spotshare.app.data.remote.isUnavailable
import com.spotshare.app.data.remote.orThrow
import com.spotshare.app.data.remote.userMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import kotlin.coroutines.cancellation.CancellationException

data class NewPost(
    val type: String,
    val category: String,
    val title: String,
    val body: String,
    val source: String,
    val latitude: Double?,
    val longitude: Double?,
    val deviceTilt: Float?,
    val imageUri: Uri?,
)

data class LoadedPosts(
    val posts: List<Post>,
    val fromCache: Boolean = false,
    val error: String? = null,
    val mode: String = "",
    val degraded: Boolean = false,
)

class PostRepository(
    private val api: ContentApi,
    private val dao: PostDao,
    private val resolver: ContentResolver,
) {
    suspend fun feed(category: String?): LoadedPosts = withCache("feed:${category ?: "all"}") {
        val response = api.feed(category)
        LoadedPosts(response.posts, mode = response.mode, degraded = response.degraded)
    }

    suspend fun byAuthor(authorId: Int): LoadedPosts = withCache("author:$authorId") {
        LoadedPosts(api.posts(authorId = authorId, limit = 100))
    }

    private suspend fun withCache(key: String, load: suspend () -> LoadedPosts): LoadedPosts {
        return try {
            val result = load()
            dao.replace(key, result.posts.mapIndexed { i, post -> post.toCached(key, i) })
            result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val saved = dao.get(key)
            if (!e.isUnavailable() || saved.isEmpty()) throw e
            LoadedPosts(saved.map { it.toPost() }, fromCache = true, error = e.userMessage())
        }
    }

    suspend fun post(id: Int): Pair<Post, Boolean> {
        return try {
            api.post(id) to false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val saved = if (e.isUnavailable()) dao.byId(id) else null
            (saved ?: throw e).toPost() to true
        }
    }

    suspend fun search(query: String, category: String?, type: String?, sort: String): List<Post> =
        api.posts(query = query.trim().ifBlank { null }, category = category, type = type, sort = sort)

    suspend fun byIds(ids: List<Int>): List<Post> =
        if (ids.isEmpty()) emptyList() else api.posts(ids = ids.joinToString(","), limit = 100)

    suspend fun create(draft: NewPost): Post {
        val fields = buildMap<String, RequestBody> {
            put("type", draft.type.asPart())
            put("category", draft.category.asPart())
            put("title", draft.title.trim().asPart())
            put("body", draft.body.trim().asPart())
            put("source", draft.source.asPart())
            draft.latitude?.let { put("latitude", it.toString().asPart()) }
            draft.longitude?.let { put("longitude", it.toString().asPart()) }
            draft.deviceTilt?.let { put("device_tilt", it.toString().asPart()) }
        }
        val image = draft.imageUri?.let { uri ->
            val bytes = withContext(Dispatchers.IO) {
                resolver.openInputStream(uri)?.use { it.readBytes() }
            } ?: throw IllegalStateException("Couldn't read the photo")
            MultipartBody.Part.createFormData("image", "photo.jpg", bytes.toRequestBody("image/jpeg".toMediaType()))
        }
        return api.create(fields, image)
    }

    suspend fun delete(id: Int) = api.delete(id).orThrow()

    private fun String.asPart(): RequestBody = toRequestBody("text/plain".toMediaType())
}
