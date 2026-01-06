package com.airoadtrip

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class AIRoadTripApp : Application() {

    override fun onCreate() {
        super.onCreate()

        // Initialize any global dependencies
        initializeLogging()
        initializeAnalytics()
    }

    private fun initializeLogging() {
        // Set up logging framework (Timber, etc.)
    }

    private fun initializeAnalytics() {
        // Set up analytics if needed
    }
}
