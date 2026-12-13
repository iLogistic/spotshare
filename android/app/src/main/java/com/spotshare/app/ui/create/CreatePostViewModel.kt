package com.spotshare.app.ui.create

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spotshare.app.data.remote.userMessage
import com.spotshare.app.data.repository.NewPost
import com.spotshare.app.data.repository.PostRepository
import com.spotshare.app.device.LocationProvider
import com.spotshare.app.device.TiltSensor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

data class CreatePostUiState(
    val type: String = "photo",
    val imageUri: Uri? = null,
    val source: String = "camera",
    val tilt: Float? = null,
    val category: String? = null,
    val title: String = "",
    val body: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locating: Boolean = false,
    val locationDenied: Boolean = false,
    val publishing: Boolean = false,
    val error: String? = null,
    val publishedId: Int? = null,
) {
    val canPublish: Boolean
        get() = !publishing && category != null && title.isNotBlank() && (type == "note" || imageUri != null)
}

class CreatePostViewModel(
    private val posts: PostRepository,
    private val location: LocationProvider,
    private val tiltSensor: TiltSensor,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreatePostUiState())
    val uiState: StateFlow<CreatePostUiState> = _uiState.asStateFlow()

    fun setType(type: String) = _uiState.update { it.copy(type = type, error = null) }
    fun setCategory(category: String) = _uiState.update { it.copy(category = category, error = null) }
    fun setTitle(title: String) = _uiState.update { it.copy(title = title.take(80), error = null) }
    fun setBody(body: String) = _uiState.update { it.copy(body = body.take(1000)) }

    fun hasLocationPermission() = location.hasPermission()

    suspend fun captureTilt() {
        val degrees = tiltSensor.readDegrees()
        _uiState.update { it.copy(tilt = degrees) }
    }

    fun onPhoto(uri: Uri, source: String) = _uiState.update {
        it.copy(imageUri = uri, source = source, tilt = if (source == "camera") it.tilt else null)
    }

    fun onLocationPermission(granted: Boolean) {
        if (granted) fetchLocation() else _uiState.update { it.copy(locationDenied = true) }
    }

    fun fetchLocation() {
        viewModelScope.launch {
            _uiState.update { it.copy(locating = true, locationDenied = false) }
            val fix = location.current()
            _uiState.update { it.copy(latitude = fix?.latitude, longitude = fix?.longitude, locating = false) }
        }
    }

    fun publish() {
        val s = _uiState.value
        val category = s.category
        if (!s.canPublish || category == null) return
        viewModelScope.launch {
            _uiState.update { it.copy(publishing = true, error = null) }
            try {
                val isPhoto = s.type == "photo"
                val post = posts.create(
                    NewPost(
                        type = s.type,
                        category = category,
                        title = s.title,
                        body = s.body,
                        source = if (isPhoto) s.source else "text",
                        latitude = s.latitude,
                        longitude = s.longitude,
                        deviceTilt = if (isPhoto && s.source == "camera") s.tilt else null,
                        imageUri = if (isPhoto) s.imageUri else null,
                    ),
                )
                _uiState.value = CreatePostUiState(
                    latitude = s.latitude,
                    longitude = s.longitude,
                    publishedId = post.id,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(publishing = false, error = e.userMessage()) }
            }
        }
    }

    fun publishedHandled() = _uiState.update { it.copy(publishedId = null) }
}
