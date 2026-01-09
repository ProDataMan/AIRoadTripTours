# =============================================================================
# AI Road Trip Tours - ProGuard Rules
# =============================================================================
# Optimizes and obfuscates release builds while preserving required classes

# =============================================================================
# General Android
# =============================================================================

# Keep Android framework classes
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Application
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider

# Keep native methods
-keepclasseswithmembernames class * {
    native <methods>;
}

# Keep view constructors (used by Android layout inflation)
-keepclasseswithmembers class * {
    public <init>(android.content.Context, android.util.AttributeSet);
}
-keepclasseswithmembers class * {
    public <init>(android.content.Context, android.util.AttributeSet, int);
}

# Keep enums
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Parcelable implementations
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# Keep Serializable classes
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}

# =============================================================================
# Kotlin
# =============================================================================

# Keep Kotlin metadata
-keep class kotlin.Metadata { *; }

# Keep Kotlin coroutines
-keepclassmembernames class kotlinx.** {
    volatile <fields>;
}
-keep class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**

# Keep Kotlin reflection
-keep class kotlin.reflect.** { *; }
-dontwarn kotlin.reflect.**

# =============================================================================
# Jetpack Compose
# =============================================================================

# Keep Compose runtime classes
-keep class androidx.compose.runtime.** { *; }
-keep class androidx.compose.ui.** { *; }
-keep class androidx.compose.foundation.** { *; }
-keep class androidx.compose.material3.** { *; }

# Keep Composable functions
-keep @androidx.compose.runtime.Composable class * {
    *;
}

# Keep Compose compiler metadata
-keepclassmembers class androidx.compose.** {
    *;
}

# =============================================================================
# Hilt / Dagger
# =============================================================================

# Keep Hilt components
-keep class dagger.** { *; }
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-dontwarn dagger.internal.**

# Keep generated Hilt classes
-keep class * extends dagger.hilt.android.internal.managers.ViewComponentManager$FragmentContextWrapper { *; }
-keep class **_HiltModules { *; }
-keep class **_HiltComponents { *; }
-keep class **_Factory { *; }
-keep class **_MembersInjector { *; }

# Keep classes with @AndroidEntryPoint
-keep @dagger.hilt.android.AndroidEntryPoint class * {
    *;
}

# Keep ViewModels injected by Hilt
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# =============================================================================
# Retrofit & OkHttp
# =============================================================================

# Keep Retrofit interfaces and annotations
-keep interface retrofit2.** { *; }
-keep class retrofit2.** { *; }
-keepclasseswithmembers class * {
    @retrofit2.http.* <methods>;
}

# Keep API service interfaces
-keep interface com.airoadtrip.data.api.** { *; }

# Keep OkHttp
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**

# Keep generic signatures for Retrofit
-keepattributes Signature
-keepattributes Exceptions

# Keep Retrofit annotations
-keepattributes RuntimeVisibleAnnotations
-keepattributes RuntimeInvisibleAnnotations
-keepattributes RuntimeVisibleParameterAnnotations
-keepattributes RuntimeInvisibleParameterAnnotations

# Keep Retrofit response/call wrappers
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

# =============================================================================
# Moshi (JSON Parsing)
# =============================================================================

# Keep Moshi annotations
-keepclassmembers class * {
    @com.squareup.moshi.* <fields>;
    @com.squareup.moshi.* <methods>;
}

# Keep Moshi generated adapters
-keep class **JsonAdapter {
    <init>(...);
    <fields>;
}
-keep @com.squareup.moshi.JsonQualifier interface *

# Keep Moshi Kotlin classes
-keep class kotlin.reflect.jvm.internal.impl.builtins.BuiltInsLoaderImpl
-keepclassmembers class kotlin.Metadata {
    public <methods>;
}

# =============================================================================
# Room Database
# =============================================================================

# Keep Room classes
-keep class androidx.room.** { *; }
-keep interface androidx.room.** { *; }
-dontwarn androidx.room.**

# Keep Room DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao interface *

# Keep database and DAO classes
-keep class com.airoadtrip.data.database.** { *; }

# =============================================================================
# Google Play Services
# =============================================================================

# Keep Google Play Services Location
-keep class com.google.android.gms.location.** { *; }
-keep interface com.google.android.gms.location.** { *; }
-dontwarn com.google.android.gms.**

# Keep Google Maps
-keep class com.google.android.gms.maps.** { *; }
-keep interface com.google.android.gms.maps.** { *; }

# Keep Google Maps Compose
-keep class com.google.maps.android.compose.** { *; }

# =============================================================================
# Application Models & Core Classes
# =============================================================================

# Keep all model classes (used by JSON parsing and database)
-keep class com.airoadtrip.core.models.** { *; }
-keep class com.airoadtrip.core.error.** { *; }

# Keep domain layer classes (may be used via reflection)
-keep class com.airoadtrip.domain.model.** { *; }

# Keep data classes (used for serialization)
-keepclassmembers class * {
    @com.squareup.moshi.Json <fields>;
}

# =============================================================================
# Android Services & Receivers
# =============================================================================

# Keep foreground services
-keep class com.airoadtrip.service.TourAudioService { *; }

# Keep ViewModels
-keep class com.airoadtrip.ui.viewmodel.** { *; }

# =============================================================================
# Text-to-Speech (TTS)
# =============================================================================

# Keep TTS classes (may use reflection)
-keep class android.speech.tts.** { *; }
-keep interface android.speech.tts.** { *; }

# Keep our TTS service
-keep class com.airoadtrip.domain.service.TTSService { *; }

# =============================================================================
# Coil (Image Loading)
# =============================================================================

# Keep Coil classes
-keep class coil.** { *; }
-dontwarn coil.**

# =============================================================================
# Accompanist (Permissions, etc.)
# =============================================================================

-keep class com.google.accompanist.** { *; }

# =============================================================================
# Debugging & Optimization
# =============================================================================

# Keep line numbers for stack traces
-keepattributes SourceFile,LineNumberTable

# Rename source file to "SourceFile" to reduce APK size
-renamesourcefileattribute SourceFile

# Remove logging in release builds (except errors)
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
    public static *** w(...);
}

# Keep custom exception classes for crash reporting
-keep class com.airoadtrip.core.error.** { *; }

# =============================================================================
# R8 Optimizations
# =============================================================================

# Enable aggressive optimizations
-optimizationpasses 5
-allowaccessmodification
-dontpreverify

# Optimization options
-optimizations !code/simplification/arithmetic,!code/simplification/cast,!field/*,!class/merging/*

# =============================================================================
# Warnings to Ignore
# =============================================================================

# Ignore warnings for missing classes (expected in Android)
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn java.lang.instrument.ClassFileTransformer
-dontwarn sun.misc.SignalHandler

# =============================================================================
# Custom Application Classes
# =============================================================================

# Keep Application class
-keep class com.airoadtrip.AIRoadTripApp { *; }

# Keep MainActivity
-keep class com.airoadtrip.MainActivity { *; }

# =============================================================================
# END OF PROGUARD RULES
# =============================================================================
