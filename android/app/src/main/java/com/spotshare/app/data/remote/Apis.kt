package com.spotshare.app.data.remote

import com.spotshare.app.data.model.AppNotification
import com.spotshare.app.data.model.AuthResponse
import com.spotshare.app.data.model.Comment
import com.spotshare.app.data.model.CommentRequest
import com.spotshare.app.data.model.Conversation
import com.spotshare.app.data.model.FavoriteList
import com.spotshare.app.data.model.FeedResponse
import com.spotshare.app.data.model.FollowSummary
import com.spotshare.app.data.model.ListItemRequest
import com.spotshare.app.data.model.ListRequest
import com.spotshare.app.data.model.LoginRequest
import com.spotshare.app.data.model.Message
import com.spotshare.app.data.model.MessageRequest
import com.spotshare.app.data.model.Post
import com.spotshare.app.data.model.PostSummary
import com.spotshare.app.data.model.RatingRequest
import com.spotshare.app.data.model.ReactionRequest
import com.spotshare.app.data.model.RegisterRequest
import com.spotshare.app.data.model.ShareRequest
import com.spotshare.app.data.model.Stats
import com.spotshare.app.data.model.UnreadCount
import com.spotshare.app.data.model.UpdateProfileRequest
import com.spotshare.app.data.model.User
import com.spotshare.app.data.model.UserRef
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.PartMap
import retrofit2.http.Path
import retrofit2.http.Query

interface UsersApi {
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): AuthResponse

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): AuthResponse

    @GET("users/me")
    suspend fun me(): User

    @PUT("users/me")
    suspend fun updateMe(@Body body: UpdateProfileRequest): User

    @GET("users")
    suspend fun search(@Query("q") query: String): List<User>

    @GET("users/{id}")
    suspend fun user(@Path("id") id: Int): User
}

interface ContentApi {
    @GET("posts/feed")
    suspend fun feed(
        @Query("category") category: String? = null,
        @Query("limit") limit: Int = 50,
    ): FeedResponse

    @GET("posts")
    suspend fun posts(
        @Query("q") query: String? = null,
        @Query("category") category: String? = null,
        @Query("type") type: String? = null,
        @Query("author_id") authorId: Int? = null,
        @Query("ids") ids: String? = null,
        @Query("sort") sort: String = "recent",
        @Query("limit") limit: Int = 50,
    ): List<Post>

    @GET("posts/{id}")
    suspend fun post(@Path("id") id: Int): Post

    @Multipart
    @POST("posts")
    suspend fun create(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part image: MultipartBody.Part?,
    ): Post

    @DELETE("posts/{id}")
    suspend fun delete(@Path("id") id: Int): Response<Unit>
}

interface InteractionsApi {
    @GET("interactions/posts/{id}/comments")
    suspend fun comments(@Path("id") postId: Int): List<Comment>

    @POST("interactions/posts/{id}/comments")
    suspend fun addComment(@Path("id") postId: Int, @Body body: CommentRequest): Comment

    @DELETE("interactions/comments/{id}")
    suspend fun deleteComment(@Path("id") commentId: Int): Response<Unit>

    @PUT("interactions/posts/{id}/rating")
    suspend fun rate(@Path("id") postId: Int, @Body body: RatingRequest): PostSummary

    @DELETE("interactions/posts/{id}/rating")
    suspend fun removeRating(@Path("id") postId: Int): PostSummary

    @PUT("interactions/posts/{id}/reaction")
    suspend fun react(@Path("id") postId: Int, @Body body: ReactionRequest): PostSummary

    @DELETE("interactions/posts/{id}/reaction")
    suspend fun removeReaction(@Path("id") postId: Int): PostSummary

    @POST("interactions/posts/{id}/view")
    suspend fun view(@Path("id") postId: Int): Response<Unit>

    @GET("interactions/posts/{id}/summary")
    suspend fun summary(@Path("id") postId: Int): PostSummary

    @GET("interactions/stats")
    suspend fun stats(@Query("post_ids") postIds: String, @Query("days") days: Int = 14): Stats
}

interface SocialApi {
    @POST("social/follow/{id}")
    suspend fun follow(@Path("id") userId: Int): FollowSummary

    @DELETE("social/follow/{id}")
    suspend fun unfollow(@Path("id") userId: Int): FollowSummary

    @GET("social/users/{id}/summary")
    suspend fun followSummary(@Path("id") userId: Int): FollowSummary

    @GET("social/users/{id}/following")
    suspend fun following(@Path("id") userId: Int): List<UserRef>

    @GET("social/lists")
    suspend fun lists(): List<FavoriteList>

    @POST("social/lists")
    suspend fun createList(@Body body: ListRequest): FavoriteList

    @GET("social/lists/{id}")
    suspend fun list(@Path("id") listId: Int): FavoriteList

    @DELETE("social/lists/{id}")
    suspend fun deleteList(@Path("id") listId: Int): Response<Unit>

    @POST("social/lists/{id}/items")
    suspend fun addToList(@Path("id") listId: Int, @Body body: ListItemRequest): FavoriteList

    @DELETE("social/lists/{id}/items/{postId}")
    suspend fun removeFromList(@Path("id") listId: Int, @Path("postId") postId: Int): FavoriteList

    @GET("social/lists/containing/{postId}")
    suspend fun listsContaining(@Path("postId") postId: Int): List<Int>

    @GET("social/conversations")
    suspend fun conversations(): List<Conversation>

    @GET("social/messages/{userId}")
    suspend fun messages(@Path("userId") userId: Int, @Query("after_id") afterId: Int = 0): List<Message>

    @POST("social/messages/{userId}")
    suspend fun send(@Path("userId") userId: Int, @Body body: MessageRequest): Message

    @POST("social/share")
    suspend fun share(@Body body: ShareRequest): List<Message>
}

interface NotificationsApi {
    @GET("notifications")
    suspend fun list(@Query("after_id") afterId: Int? = null): List<AppNotification>

    @GET("notifications/unread-count")
    suspend fun unreadCount(): UnreadCount

    @POST("notifications/read-all")
    suspend fun readAll(): Response<Unit>
}
