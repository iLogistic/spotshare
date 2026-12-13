package com.spotshare.app.ui.create

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.spotshare.app.device.PhotoUriFactory
import com.spotshare.app.ui.common.Banner
import com.spotshare.app.ui.common.Categories
import com.spotshare.app.ui.common.SimpleTopBar
import com.spotshare.app.ui.common.appViewModel
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CreatePostScreen(isOnline: Boolean, onPublished: (Int) -> Unit) {
    val vm = appViewModel { CreatePostViewModel(it.postRepository, it.locationProvider, it.tiltSensor) }
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        if (saved) pendingCameraUri?.let { vm.onPhoto(it, "camera") }
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { vm.onPhoto(it, "gallery") }
    }

    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result -> vm.onLocationPermission(result.values.any { it }) }
    val askLocation = {
        locationPermission.launch(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
        )
    }
    LaunchedEffect(Unit) {
        if (state.latitude == null) {
            if (vm.hasLocationPermission()) vm.fetchLocation() else askLocation()
        }
    }

    LaunchedEffect(state.publishedId) {
        state.publishedId?.let {
            onPublished(it)
            vm.publishedHandled()
        }
    }

    Scaffold(topBar = { SimpleTopBar("New spot") }) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = state.type == "photo", onClick = { vm.setType("photo") }, label = { Text("📷 Photo") })
                FilterChip(selected = state.type == "note", onClick = { vm.setType("note") }, label = { Text("📝 Note") })
            }

            if (state.type == "photo") {
                PhotoPreview(state.imageUri)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                vm.captureTilt()
                                val uri = PhotoUriFactory.create(context)
                                pendingCameraUri = uri
                                cameraLauncher.launch(uri)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.PhotoCamera, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Camera")
                    }
                    OutlinedButton(
                        onClick = {
                            galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Gallery")
                    }
                }
                if (state.imageUri != null && state.source == "camera") {
                    val tilt = state.tilt
                    Text(
                        if (tilt != null) "Phone tilt when taken: ${tilt.roundToInt()}°" else "Tilt sensor not available",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text("Category", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Categories.all.forEach { category ->
                    FilterChip(
                        selected = state.category == category.id,
                        onClick = { vm.setCategory(category.id) },
                        label = { Text("${category.emoji} ${category.label}") },
                    )
                }
            }

            OutlinedTextField(
                value = state.title,
                onValueChange = vm::setTitle,
                label = { Text("Title") },
                singleLine = true,
                supportingText = { Text("${state.title.length}/80") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = state.body,
                onValueChange = vm::setBody,
                label = { Text(if (state.type == "note") "What's special about this place?" else "Description (optional)") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            LocationCard(state, onRetry = vm::fetchLocation, onAllow = askLocation)

            if (!isOnline) {
                Banner("You're offline. Publishing needs a connection.", Icons.Outlined.CloudOff, warning = true)
            }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            Button(
                onClick = vm::publish,
                enabled = state.canPublish && isOnline,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (state.publishing) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text("Publish")
                }
            }
            if (!state.canPublish && !state.publishing) {
                Text(
                    when {
                        state.type == "photo" && state.imageUri == null -> "Add a photo to continue."
                        state.category == null -> "Pick a category."
                        state.title.isBlank() -> "Give your spot a title."
                        else -> ""
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PhotoPreview(uri: Uri?) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(4f / 3f)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (uri != null) {
            AsyncImage(model = uri, contentDescription = "Selected photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Outlined.AddPhotoAlternate,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Take a photo or pick one from your gallery", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun LocationCard(state: CreatePostUiState, onRetry: () -> Unit, onAllow: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            val lat = state.latitude
            val lng = state.longitude
            Text(
                text = when {
                    state.locating -> "Getting your location…"
                    lat != null && lng != null -> String.format(Locale.US, "%.5f, %.5f", lat, lng)
                    state.locationDenied -> "Location permission denied"
                    else -> "Location unavailable"
                },
                modifier = Modifier.weight(1f),
            )
            when {
                state.locating -> CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                state.locationDenied -> TextButton(onClick = onAllow) { Text("Allow") }
                lat == null -> TextButton(onClick = onRetry) { Text("Retry") }
            }
        }
    }
}
