package com.airoadtrip.data.db

import androidx.room.TypeConverter
import com.airoadtrip.core.models.POICategory
import com.airoadtrip.core.models.ImageSource
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

/**
 * Room type converters for complex types.
 */
class Converters {

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    // String List converter
    private val stringListType = Types.newParameterizedType(List::class.java, String::class.java)
    private val stringListAdapter = moshi.adapter<List<String>>(stringListType)

    // Map<String, Any> converter
    private val mapType = Types.newParameterizedType(
        Map::class.java,
        String::class.java,
        Any::class.java
    )
    private val mapAdapter = moshi.adapter<Map<String, Any>>(mapType)

    @TypeConverter
    fun fromStringList(value: List<String>?): String? {
        return value?.let { stringListAdapter.toJson(it) }
    }

    @TypeConverter
    fun toStringList(value: String?): List<String>? {
        return value?.let { stringListAdapter.fromJson(it) }
    }

    @TypeConverter
    fun fromMap(value: Map<String, Any>?): String? {
        return value?.let { mapAdapter.toJson(it) }
    }

    @TypeConverter
    fun toMap(value: String?): Map<String, Any>? {
        return value?.let { mapAdapter.fromJson(it) }
    }

    @TypeConverter
    fun fromPOICategory(value: POICategory): String {
        return value.name
    }

    @TypeConverter
    fun toPOICategory(value: String): POICategory {
        return POICategory.valueOf(value)
    }

    @TypeConverter
    fun fromImageSource(value: ImageSource): String {
        return value.name
    }

    @TypeConverter
    fun toImageSource(value: String): ImageSource {
        return ImageSource.valueOf(value)
    }
}
