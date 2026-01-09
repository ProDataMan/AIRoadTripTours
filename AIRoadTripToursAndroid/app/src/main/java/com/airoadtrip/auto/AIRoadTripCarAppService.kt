package com.airoadtrip.auto

import android.content.Intent
import androidx.car.app.CarAppService
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Android Auto Car App Service.
 *
 * Entry point for Android Auto integration. Provides the main session
 * and screens for in-car navigation and tour playback.
 */
@AndroidEntryPoint
class AIRoadTripCarAppService : CarAppService() {

    @Inject
    lateinit var carSessionFactory: CarSessionFactory

    override fun createHostValidator(): HostValidator {
        // Allow all hosts for development/testing
        // In production, specify allowed hosts using HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    }

    override fun onCreateSession(): Session {
        return carSessionFactory.create()
    }
}

/**
 * Session for Android Auto app lifecycle.
 */
class AIRoadTripCarSession(
    private val screenFactory: CarScreenFactory
) : Session() {

    override fun onCreateScreen(intent: Intent): Screen {
        return screenFactory.createMainScreen(carContext)
    }
}
