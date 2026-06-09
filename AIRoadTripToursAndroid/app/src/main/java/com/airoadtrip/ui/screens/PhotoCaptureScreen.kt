package com.airoadtrip.ui.screens

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.models.UserProfile
import com.airoadtrip.data.storage.LocalPhotoStorage
import com.airoadtrip.data.storage.PhotoMetadata
import com.airoadtrip.domain.model.PhotoGuidelines
import com.airoadtrip.domain.model.PhotoValidationResult
import com.airoadtrip.domain.model.UserPhoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Date
import java.util.UUID

/**
 * Screen for capturing or selecting photos to contribute to a POI.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoCaptureScreen(
    poi: POI,
    userProfile: UserProfile?,
    onPhotoSubmitted: (UserProfile) -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var capturedImage by remember { mutableStateOf<Bitmap?>(null) }
    var caption by remember { mutableStateOf("") }
    var validationResult by remember { mutableStateOf<PhotoValidationResult?>(null) }
    var isValidating by remember { mutableStateOf(false) }
    var isUploading by remember { mutableStateOf(false) }
    var showSuccess by remember { mutableStateOf(false) }
    var showError by remember { mutableStateOf<String?>(null) }

    var photoUri by remember { mutableStateOf<Uri?>(null) }

    val photoStorage = remember { LocalPhotoStorage(context) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && photoUri != null) {
            scope.launch {
                val bitmap = loadBitmapFromUri(context, photoUri!!)
                capturedImage = bitmap
                bitmap?.let { validatePhoto(it) { validationResult = it; isValidating = false } }
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            scope.launch {
                val bitmap = loadBitmapFromUri(context, it)
                capturedImage = bitmap
                bitmap?.let { validatePhoto(it) { validationResult = it; isValidating = false } }
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            photoUri = createImageUri(context)
            photoUri?.let { cameraLauncher.launch(it) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Contribute Photo") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            if (userProfile != null && capturedImage != null) {
                                scope.launch {
                                    submitPhoto(
                                        context = context,
                                        poi = poi,
                                        userProfile = userProfile,
                                        image = capturedImage!!,
                                        caption = caption,
                                        photoStorage = photoStorage,
                                        onUploadingChange = { isUploading = it },
                                        onSuccess = { updatedProfile ->
                                            showSuccess = true
                                            onPhotoSubmitted(updatedProfile)
                                        },
                                        onError = { error -> showError = error }
                                    )
                                }
                            }
                        },
                        enabled = capturedImage != null && !isValidating && !isUploading
                    ) {
                        Text("Submit")
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Add Photo",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )

                            if (capturedImage != null) {
                                Image(
                                    bitmap = capturedImage!!.asImageBitmap(),
                                    contentDescription = "Captured photo",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(300.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Crop
                                )

                                Button(
                                    onClick = {
                                        capturedImage = null
                                        validationResult = null
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Remove Photo")
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Camera")
                                    }

                                    OutlinedButton(
                                        onClick = { galleryLauncher.launch("image/*") },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Photo, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Gallery")
                                    }
                                }
                            }
                        }
                    }
                }

                if (capturedImage != null) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Caption (Optional)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )

                                OutlinedTextField(
                                    value = caption,
                                    onValueChange = { caption = it },
                                    placeholder = { Text("Add a caption...") },
                                    modifier = Modifier.fillMaxWidth(),
                                    minLines = 3,
                                    maxLines = 6
                                )
                            }
                        }
                    }

                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Guidelines",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )

                                PhotoGuidelines.requirements.forEach { requirement ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = requirement,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    validationResult?.let { result ->
                        item {
                            when (result) {
                                PhotoValidationResult.Valid -> {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.primaryContainer
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = result.message,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.errorContainer
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Warning,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                            Text(
                                                text = result.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isUploading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            CircularProgressIndicator()
                            Text("Uploading photo...")
                        }
                    }
                }
            }
        }
    }

    if (showSuccess) {
        AlertDialog(
            onDismissRequest = { showSuccess = false; onNavigateBack() },
            icon = { Icon(Icons.Default.CheckCircle, contentDescription = null) },
            title = { Text("Photo Submitted!") },
            text = {
                Text("Thank you for contributing! You've earned 1 token. Your photo will be reviewed before being added to the community.")
            },
            confirmButton = {
                TextButton(onClick = { showSuccess = false; onNavigateBack() }) {
                    Text("Done")
                }
            }
        )
    }

    showError?.let { error ->
        AlertDialog(
            onDismissRequest = { showError = null },
            icon = { Icon(Icons.Default.Error, contentDescription = null) },
            title = { Text("Upload Failed") },
            text = { Text(error) },
            confirmButton = {
                TextButton(onClick = { showError = null }) {
                    Text("OK")
                }
            }
        )
    }
}

private suspend fun loadBitmapFromUri(context: Context, uri: Uri): Bitmap? =
    withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                BitmapFactory.decodeStream(inputStream)
            }
        } catch (e: Exception) {
            null
        }
    }

private fun createImageUri(context: Context): Uri? {
    val imageFile = File(context.cacheDir, "photo_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        imageFile
    )
}

private suspend fun validatePhoto(
    image: Bitmap,
    onResult: (PhotoValidationResult) -> Unit
) = withContext(Dispatchers.Default) {
    val width = image.width
    val height = image.height

    if (width < 1024 || height < 768) {
        onResult(PhotoValidationResult.TooSmall)
        return@withContext
    }

    // TODO: Add AI-based validation for people detection
    onResult(PhotoValidationResult.Valid)
}

private suspend fun submitPhoto(
    context: Context,
    poi: POI,
    userProfile: UserProfile,
    image: Bitmap,
    caption: String,
    photoStorage: LocalPhotoStorage,
    onUploadingChange: (Boolean) -> Unit,
    onSuccess: (UserProfile) -> Unit,
    onError: (String) -> Unit
) = withContext(Dispatchers.IO) {
    try {
        onUploadingChange(true)

        val imageData = ByteArrayOutputStream().use { stream ->
            image.compress(Bitmap.CompressFormat.JPEG, 80, stream)
            stream.toByteArray()
        }

        val photoId = UUID.randomUUID().toString()
        val userPhoto = UserPhoto(
            id = photoId,
            userId = userProfile.id,
            poiId = poi.id,
            localFilePath = "",
            caption = caption.takeIf { it.isNotBlank() },
            uploadedAt = System.currentTimeMillis()
        )

        val metadata = PhotoMetadata(
            userId = userProfile.id,
            poiId = poi.id,
            poiName = poi.name,
            location = poi.location,
            caption = caption.takeIf { it.isNotBlank() },
            uploadedAt = System.currentTimeMillis(),
            category = poi.category
        )

        photoStorage.upload(userPhoto, imageData, metadata)

        val updatedProfile = userProfile.awardTokens(1, "Photo uploaded for ${poi.name}")

        withContext(Dispatchers.Main) {
            onUploadingChange(false)
            onSuccess(updatedProfile)
        }
    } catch (e: Exception) {
        withContext(Dispatchers.Main) {
            onUploadingChange(false)
            onError(e.message ?: "Unknown error occurred")
        }
    }
}
