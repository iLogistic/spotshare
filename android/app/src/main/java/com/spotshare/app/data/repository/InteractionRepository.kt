package com.spotshare.app.data.repository

import com.spotshare.app.data.model.Comment
import com.spotshare.app.data.model.CommentRequest
import com.spotshare.app.data.model.PostSummary
import com.spotshare.app.data.model.RatingRequest
import com.spotshare.app.data.model.ReactionRequest
import com.spotshare.app.data.model.Stats
import com.spotshare.app.data.remote.InteractionsApi
import com.spotshare.app.data.remote.orThrow

class InteractionRepository(private val api: InteractionsApi) {

    suspend fun comments(postId: Int): List<Comment> = api.comments(postId)

    suspend fun addComment(postId: Int, text: String): Comment =
        api.addComment(postId, CommentRequest(text.trim()))

    suspend fun deleteComment(commentId: Int) = api.deleteComment(commentId).orThrow()

    suspend fun summary(postId: Int): PostSummary = api.summary(postId)

    suspend fun rate(postId: Int, stars: Int): PostSummary = api.rate(postId, RatingRequest(stars))

    suspend fun removeRating(postId: Int): PostSummary = api.removeRating(postId)

    suspend fun react(postId: Int, value: Int?): PostSummary =
        if (value == null) api.removeReaction(postId) else api.react(postId, ReactionRequest(value))

    suspend fun registerView(postId: Int) = api.view(postId).orThrow()

    suspend fun stats(postIds: List<Int>): Stats = api.stats(postIds.joinToString(","))
}
