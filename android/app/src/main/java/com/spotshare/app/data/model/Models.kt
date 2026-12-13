package com.spotshare.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class User(
    val id: Int,
    val username: String,
    val description: String = "",
    val interests: List<String> = emptyList(),
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class AuthResponse(val token: String, val user: User)

@Serializable
data class LoginRequest(val username: String, val password: String)

@Serializable
data class RegisterRequest(
    val username: String,
    val password: String,
    val description: String,
    val interests: List<String>,
)

@Serializable
data class UpdateProfileRequest(val description: String, val interests: List<String>)

@Serializable
data class Post(
    val id: Int,
    @SerialName("author_id") val authorId: Int,
    @SerialName("author_username") val authorUsername: String,
    val type: String,
    val category: String,
    val title: String,
    val body: String = "",
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("thumb_url") val thumbUrl: String? = null,
    val source: String = "text",
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("device_tilt") val deviceTilt: Double? = null,
    val views: Int = 0,
    val likes: Int = 0,
    val dislikes: Int = 0,
    val comments: Int = 0,
    @SerialName("rating_avg") val ratingAvg: Double = 0.0,
    @SerialName("rating_count") val ratingCount: Int = 0,
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class FeedResponse(val mode: String, val degraded: Boolean, val posts: List<Post>)

@Serializable
data class Comment(
    val id: Int,
    @SerialName("post_id") val postId: Int,
    @SerialName("user_id") val userId: Int,
    val username: String,
    val text: String,
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class CommentRequest(val text: String)

@Serializable
data class RatingRequest(val stars: Int)

@Serializable
data class ReactionRequest(val value: Int)

@Serializable
data class PostSummary(
    @SerialName("post_id") val postId: Int,
    val views: Int,
    val likes: Int,
    val dislikes: Int,
    val comments: Int,
    @SerialName("rating_avg") val ratingAvg: Double,
    @SerialName("rating_count") val ratingCount: Int,
    @SerialName("rating_histogram") val ratingHistogram: Map<String, Int> = emptyMap(),
    @SerialName("my_rating") val myRating: Int? = null,
    @SerialName("my_reaction") val myReaction: Int? = null,
)

@Serializable
data class DayCount(val day: String, val count: Int)

@Serializable
data class Stats(
    val totals: PostSummary,
    @SerialName("per_post") val perPost: List<PostSummary>,
    @SerialName("views_per_day") val viewsPerDay: List<DayCount>,
)

@Serializable
data class UserRef(val id: Int, val username: String)

@Serializable
data class FollowSummary(
    @SerialName("user_id") val userId: Int,
    val followers: Int,
    val following: Int,
    @SerialName("is_following") val isFollowing: Boolean? = null,
)

@Serializable
data class FavoriteList(
    val id: Int,
    val name: String,
    @SerialName("post_ids") val postIds: List<Int> = emptyList(),
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class ListRequest(val name: String)

@Serializable
data class ListItemRequest(@SerialName("post_id") val postId: Int)

@Serializable
data class Message(
    val id: Int,
    @SerialName("sender_id") val senderId: Int,
    @SerialName("sender_username") val senderUsername: String,
    @SerialName("recipient_id") val recipientId: Int,
    @SerialName("recipient_username") val recipientUsername: String,
    val text: String = "",
    @SerialName("post_id") val postId: Int? = null,
    val read: Boolean = false,
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class MessageRequest(val text: String, @SerialName("post_id") val postId: Int? = null)

@Serializable
data class ShareRequest(
    @SerialName("post_id") val postId: Int,
    @SerialName("to_user_ids") val toUserIds: List<Int>,
    val text: String,
)

@Serializable
data class Conversation(
    @SerialName("user_id") val userId: Int,
    val username: String,
    @SerialName("last_text") val lastText: String,
    @SerialName("last_post_id") val lastPostId: Int? = null,
    @SerialName("last_at") val lastAt: String = "",
    val unread: Int = 0,
)

@Serializable
data class AppNotification(
    val id: Int,
    val type: String,
    val text: String,
    @SerialName("post_id") val postId: Int? = null,
    @SerialName("actor_id") val actorId: Int? = null,
    @SerialName("actor_username") val actorUsername: String? = null,
    val read: Boolean = false,
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class UnreadCount(val unread: Int, @SerialName("latest_id") val latestId: Int)
