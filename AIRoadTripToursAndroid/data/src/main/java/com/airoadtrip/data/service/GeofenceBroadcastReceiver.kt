package com.airoadtrip.data.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent

/**
 * Broadcast receiver for geofence transition events.
 *
 * Handles geofence enter/exit events and triggers appropriate tour narration actions.
 */
class GeofenceBroadcastReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val geofencingEvent = GeofencingEvent.fromIntent(intent)

        if (geofencingEvent == null) {
            Log.e(TAG, "Geofencing event is null")
            return
        }

        if (geofencingEvent.hasError()) {
            Log.e(TAG, "Geofencing error: ${geofencingEvent.errorCode}")
            return
        }

        val geofenceTransition = geofencingEvent.geofenceTransition

        // Get the geofences that triggered
        val triggeringGeofences = geofencingEvent.triggeringGeofences

        if (triggeringGeofences.isNullOrEmpty()) {
            Log.w(TAG, "No triggering geofences")
            return
        }

        when (geofenceTransition) {
            Geofence.GEOFENCE_TRANSITION_ENTER -> {
                handleGeofenceEnter(context, triggeringGeofences)
            }
            Geofence.GEOFENCE_TRANSITION_EXIT -> {
                handleGeofenceExit(context, triggeringGeofences)
            }
            Geofence.GEOFENCE_TRANSITION_DWELL -> {
                handleGeofenceDwell(context, triggeringGeofences)
            }
            else -> {
                Log.w(TAG, "Unknown geofence transition: $geofenceTransition")
            }
        }
    }

    /**
     * Handles geofence enter events.
     */
    private fun handleGeofenceEnter(context: Context, geofences: List<Geofence>) {
        for (geofence in geofences) {
            val requestId = geofence.requestId
            Log.d(TAG, "Entered geofence: $requestId")

            // Parse geofence ID: "{poi_id}_{zone_type}"
            val parts = requestId.split("_")
            if (parts.size < 2) {
                Log.w(TAG, "Invalid geofence request ID: $requestId")
                continue
            }

            val poiId = parts.dropLast(1).joinToString("_")
            val zoneType = parts.last()

            // Send broadcast to notify tour playback manager
            val narrationIntent = Intent(ACTION_GEOFENCE_NARRATION_TRIGGER).apply {
                setPackage(context.packageName) // Deliver only to this app's receiver
                putExtra(EXTRA_POI_ID, poiId)
                putExtra(EXTRA_ZONE_TYPE, zoneType)
                putExtra(EXTRA_TRANSITION_TYPE, "enter")
            }
            context.sendBroadcast(narrationIntent)

            Log.d(TAG, "📍 Triggered $zoneType zone for POI $poiId")
        }
    }

    /**
     * Handles geofence exit events.
     */
    private fun handleGeofenceExit(context: Context, geofences: List<Geofence>) {
        for (geofence in geofences) {
            val requestId = geofence.requestId
            Log.d(TAG, "Exited geofence: $requestId")

            val parts = requestId.split("_")
            if (parts.size < 2) continue

            val poiId = parts.dropLast(1).joinToString("_")
            val zoneType = parts.last()

            // Send broadcast for exit events
            val narrationIntent = Intent(ACTION_GEOFENCE_NARRATION_TRIGGER).apply {
                setPackage(context.packageName) // Deliver only to this app's receiver
                putExtra(EXTRA_POI_ID, poiId)
                putExtra(EXTRA_ZONE_TYPE, zoneType)
                putExtra(EXTRA_TRANSITION_TYPE, "exit")
            }
            context.sendBroadcast(narrationIntent)

            Log.d(TAG, "📍 Exited $zoneType zone for POI $poiId")
        }
    }

    /**
     * Handles geofence dwell events (user stayed in geofence for specified time).
     */
    private fun handleGeofenceDwell(context: Context, geofences: List<Geofence>) {
        for (geofence in geofences) {
            val requestId = geofence.requestId
            Log.d(TAG, "Dwelling in geofence: $requestId")

            val parts = requestId.split("_")
            if (parts.size < 2) continue

            val poiId = parts.dropLast(1).joinToString("_")
            val zoneType = parts.last()

            // Only trigger dwell actions for arrival zone
            if (zoneType == "arrival") {
                val narrationIntent = Intent(ACTION_GEOFENCE_NARRATION_TRIGGER).apply {
                setPackage(context.packageName) // Deliver only to this app's receiver
                    putExtra(EXTRA_POI_ID, poiId)
                    putExtra(EXTRA_ZONE_TYPE, zoneType)
                    putExtra(EXTRA_TRANSITION_TYPE, "dwell")
                }
                context.sendBroadcast(narrationIntent)

                Log.d(TAG, "📍 User dwelling at POI $poiId - may want guided tour")
            }
        }
    }

    companion object {
        private const val TAG = "GeofenceBroadcastRcvr"

        // Broadcast action for narration triggers
        const val ACTION_GEOFENCE_NARRATION_TRIGGER = "com.airoadtrip.GEOFENCE_NARRATION_TRIGGER"

        // Intent extras
        const val EXTRA_POI_ID = "poi_id"
        const val EXTRA_ZONE_TYPE = "zone_type" // teaser, detailed, arrival, exit
        const val EXTRA_TRANSITION_TYPE = "transition_type" // enter, exit, dwell
    }
}
