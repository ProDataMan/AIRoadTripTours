package com.airoadtrip.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.airoadtrip.core.models.POI

/**
 * Utility functions for navigation.
 */
object NavigationUtils {

    /**
     * Opens Google Maps navigation to a POI.
     * Falls back to showing the location if navigation app is not available.
     */
    fun navigateToPOI(context: Context, poi: POI) {
        try {
            // Create navigation URI
            val uri = Uri.parse(
                "google.navigation:q=${poi.location.latitude},${poi.location.longitude}&mode=d"
            )
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage("com.google.android.apps.maps")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }

            // Try to start Google Maps
            context.startActivity(intent)
        } catch (e: Exception) {
            // Fallback: Open in any maps app
            try {
                val fallbackUri = Uri.parse(
                    "geo:${poi.location.latitude},${poi.location.longitude}?q=${poi.location.latitude},${poi.location.longitude}(${Uri.encode(poi.name)})"
                )
                val fallbackIntent = Intent(Intent.ACTION_VIEW, fallbackUri).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(fallbackIntent)
            } catch (fallbackException: Exception) {
                // Could not open any navigation app
                fallbackException.printStackTrace()
            }
        }
    }

    /**
     * Checks if Google Maps is installed.
     */
    fun isGoogleMapsInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo("com.google.android.apps.maps", 0)
            true
        } catch (e: Exception) {
            false
        }
    }
}
