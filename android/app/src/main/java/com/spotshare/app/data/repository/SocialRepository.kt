package com.spotshare.app.data.repository

import com.spotshare.app.data.model.Conversation
import com.spotshare.app.data.model.FavoriteList
import com.spotshare.app.data.model.FollowSummary
import com.spotshare.app.data.model.ListItemRequest
import com.spotshare.app.data.model.ListRequest
import com.spotshare.app.data.model.Message
import com.spotshare.app.data.model.MessageRequest
import com.spotshare.app.data.model.ShareRequest
import com.spotshare.app.data.model.UserRef
import com.spotshare.app.data.remote.SocialApi
import com.spotshare.app.data.remote.orThrow

class SocialRepository(private val api: SocialApi) {

    suspend fun followSummary(userId: Int): FollowSummary = api.followSummary(userId)

    suspend fun setFollowing(userId: Int, follow: Boolean): FollowSummary =
        if (follow) api.follow(userId) else api.unfollow(userId)

    suspend fun following(userId: Int): List<UserRef> = api.following(userId)

    suspend fun lists(): List<FavoriteList> = api.lists()

    suspend fun list(listId: Int): FavoriteList = api.list(listId)

    suspend fun createList(name: String): FavoriteList = api.createList(ListRequest(name.trim()))

    suspend fun deleteList(listId: Int) = api.deleteList(listId).orThrow()

    suspend fun listsContaining(postId: Int): List<Int> = api.listsContaining(postId)

    suspend fun setInList(listId: Int, postId: Int, inList: Boolean): FavoriteList =
        if (inList) api.addToList(listId, ListItemRequest(postId)) else api.removeFromList(listId, postId)

    suspend fun conversations(): List<Conversation> = api.conversations()

    suspend fun messages(userId: Int, afterId: Int = 0): List<Message> = api.messages(userId, afterId)

    suspend fun send(userId: Int, text: String, postId: Int? = null): Message =
        api.send(userId, MessageRequest(text.trim(), postId))

    suspend fun share(postId: Int, userIds: List<Int>, text: String): List<Message> =
        api.share(ShareRequest(postId, userIds, text.trim()))
}
