package com.spotshare.app.data.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

fun Response<Unit>.orThrow() {
    if (!isSuccessful) throw HttpException(this)
}

fun Throwable.isUnavailable(): Boolean =
    this is IOException || (this is HttpException && code() in listOf(502, 503, 504))

fun Throwable.userMessage(): String = when (this) {
    is IOException -> "Can't reach the server. Check your connection."
    is HttpException -> when (code()) {
        401 -> detailFrom(this) ?: "Please log in again."
        403 -> "You're not allowed to do that."
        404 -> "Not found. It may have been deleted."
        502, 503, 504 -> "This feature is temporarily unavailable. Try again in a moment."
        else -> detailFrom(this) ?: "Something went wrong (${code()})."
    }
    else -> message ?: "Something went wrong."
}

private val errorJson = Json { ignoreUnknownKeys = true }

private fun detailFrom(e: HttpException): String? = try {
    val body = e.response()?.errorBody()?.string() ?: return null
    when (val detail = errorJson.parseToJsonElement(body).jsonObject["detail"]) {
        is JsonPrimitive -> detail.content
        is JsonArray -> ((detail.firstOrNull() as? JsonObject)?.get("msg") as? JsonPrimitive)?.content
        else -> null
    }
} catch (_: Exception) {
    null
}
