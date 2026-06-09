package com.airoadtrip.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POICategory
import com.airoadtrip.domain.model.UserPhoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Date
import java.util.UUID

/**
 * Result of a photo upload operation.
 */
data class PhotoUploadResult(
    val photoId: String,
    val primaryUrl: String,
    val socialMediaUrl: String? = null,
    val thumbnailUrl: String? = null,
    val metadata: PhotoMetadata
)

/**
 * Metadata for photo storage and social media posting.
 */
data class PhotoMetadata(
    val userId: String,
    val poiId: String,
    val poiName: String,
    val location: Location,
    val caption: String?,
    val uploadedAt: Long,
    val category: POICategory
) {
    /**
     * Generates Instagram-style caption with metadata.
     */
    fun generateSocialMediaCaption(username: String): String {
        val builder = StringBuilder()
        builder.append("📍 $poiName\n")
        builder.append("🎯 Contributed by @$username to AI Road Trip Tours\n")

        caption?.let {
            builder.append("📸 $it\n")
        }

        builder.append("\n")
        builder.append("#AIRoadTripTours ")
        builder.append("#POI_${poiId.take(8)} ")
        builder.append("#${category.name.replace(" ", "")} ")
        builder.append("#RoadTrip #Travel #Explore")

        return builder.toString()
    }

    /**
     * Generates Instagram alt text with structured metadata.
     */
    fun generateAltText(): String {
        return "Photo of $poiName. POI ID: $poiId, " +
               "Coordinates: ${location.latitude},${location.longitude}, " +
               "Uploaded: ${Date(uploadedAt)}"
    }

    /**
     * Generates hashtags for social media.
     */
    fun generateHashtags(): List<String> {
        return listOf(
            "#AIRoadTripTours",
            "#POI_${poiId.take(8)}",
            "#${category.name.replace(" ", "")}",
            "#RoadTrip",
            "#Travel",
            "#Explore"
        )
    }
}

/**
 * Types of photo storage backends.
 */
enum class PhotoStorageType {
    LOCAL,
    CLOUD_CDN,
    SOCIAL_MEDIA,
    HYBRID
}

/**
 * Protocol for photo storage backends (local, CDN, social media).
 */
interface PhotoStorageService {
    /**
     * Uploads a photo and returns the result with URLs.
     */
    suspend fun upload(
        photo: UserPhoto,
        imageData: ByteArray,
        metadata: PhotoMetadata
    ): PhotoUploadResult

    /**
     * Retrieves photo data from storage.
     */
    suspend fun retrieve(photoId: String): ByteArray

    /**
     * Deletes a photo from storage.
     */
    suspend fun delete(photoId: String)

    /**
     * Checks if a photo exists in storage.
     */
    suspend fun exists(photoId: String): Boolean

    /**
     * Returns the storage type identifier.
     */
    val storageType: PhotoStorageType
}

/**
 * Local file system photo storage implementation.
 */
class LocalPhotoStorage(private val context: Context) : PhotoStorageService {
    override val storageType: PhotoStorageType = PhotoStorageType.LOCAL

    private val baseDirectory: File by lazy {
        File(context.filesDir, "UserPhotos").apply {
            if (!exists()) {
                mkdirs()
            }
        }
    }

    override suspend fun upload(
        photo: UserPhoto,
        imageData: ByteArray,
        metadata: PhotoMetadata
    ): PhotoUploadResult = withContext(Dispatchers.IO) {
        val fileName = "${photo.id}.jpg"
        val file = File(baseDirectory, fileName)

        FileOutputStream(file).use { output ->
            output.write(imageData)
        }

        val thumbnailUrl = generateThumbnail(imageData, photo.id)

        PhotoUploadResult(
            photoId = photo.id,
            primaryUrl = file.absolutePath,
            socialMediaUrl = null,
            thumbnailUrl = thumbnailUrl,
            metadata = metadata
        )
    }

    override suspend fun retrieve(photoId: String): ByteArray = withContext(Dispatchers.IO) {
        val fileName = "$photoId.jpg"
        val file = File(baseDirectory, fileName)

        if (!file.exists()) {
            throw PhotoStorageException.PhotoNotFound(photoId)
        }

        file.readBytes()
    }

    override suspend fun delete(photoId: String) = withContext(Dispatchers.IO) {
        val fileName = "$photoId.jpg"
        val file = File(baseDirectory, fileName)

        if (file.exists()) {
            file.delete()
        }

        val thumbnailName = "${photoId}_thumb.jpg"
        val thumbnailFile = File(baseDirectory, thumbnailName)
        if (thumbnailFile.exists()) {
            thumbnailFile.delete()
        }
    }

    override suspend fun exists(photoId: String): Boolean = withContext(Dispatchers.IO) {
        val fileName = "$photoId.jpg"
        val file = File(baseDirectory, fileName)
        file.exists()
    }

    private suspend fun generateThumbnail(
        imageData: ByteArray,
        photoId: String
    ): String = withContext(Dispatchers.IO) {
        val bitmap = BitmapFactory.decodeByteArray(imageData, 0, imageData.size)

        val thumbnailSize = 300
        val aspectRatio = bitmap.width.toFloat() / bitmap.height.toFloat()

        val (thumbnailWidth, thumbnailHeight) = if (aspectRatio > 1) {
            thumbnailSize to (thumbnailSize / aspectRatio).toInt()
        } else {
            (thumbnailSize * aspectRatio).toInt() to thumbnailSize
        }

        val thumbnail = Bitmap.createScaledBitmap(
            bitmap,
            thumbnailWidth,
            thumbnailHeight,
            true
        )

        val thumbnailName = "${photoId}_thumb.jpg"
        val thumbnailFile = File(baseDirectory, thumbnailName)

        FileOutputStream(thumbnailFile).use { output ->
            thumbnail.compress(Bitmap.CompressFormat.JPEG, 70, output)
        }

        bitmap.recycle()
        thumbnail.recycle()

        thumbnailFile.absolutePath
    }
}

/**
 * Hybrid storage that combines local, CDN, and social media.
 */
class HybridPhotoStorage(
    private val localStorage: LocalPhotoStorage,
    private val cloudStorage: PhotoStorageService? = null,
    private val socialMediaStorage: PhotoStorageService? = null
) : PhotoStorageService {
    override val storageType: PhotoStorageType = PhotoStorageType.HYBRID

    override suspend fun upload(
        photo: UserPhoto,
        imageData: ByteArray,
        metadata: PhotoMetadata
    ): PhotoUploadResult {
        val localResult = localStorage.upload(photo, imageData, metadata)

        // TODO: Upload to cloud storage in background
        // TODO: Post to social media in background

        return localResult
    }

    override suspend fun retrieve(photoId: String): ByteArray {
        if (localStorage.exists(photoId)) {
            return localStorage.retrieve(photoId)
        }

        // TODO: Fallback to cloud storage
        throw PhotoStorageException.PhotoNotFound(photoId)
    }

    override suspend fun delete(photoId: String) {
        localStorage.delete(photoId)
        // TODO: Delete from cloud storage
        // TODO: Delete from social media
    }

    override suspend fun exists(photoId: String): Boolean {
        return localStorage.exists(photoId)
    }
}

/**
 * Errors related to photo storage operations.
 */
sealed class PhotoStorageException(message: String) : Exception(message) {
    data class PhotoNotFound(val photoId: String) :
        PhotoStorageException("Photo not found: $photoId")

    object InvalidImageData :
        PhotoStorageException("Invalid image data")

    object ThumbnailGenerationFailed :
        PhotoStorageException("Failed to generate thumbnail")

    data class UploadFailed(val reason: String) :
        PhotoStorageException("Upload failed: $reason")

    data class DeleteFailed(val reason: String) :
        PhotoStorageException("Delete failed: $reason")

    object UnsupportedPlatform :
        PhotoStorageException("Photo operations not supported on this platform")
}
