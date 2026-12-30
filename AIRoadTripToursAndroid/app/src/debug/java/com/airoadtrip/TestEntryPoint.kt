package com.airoadtrip

import com.airoadtrip.domain.repository.UserProfileRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Lets the screen tests set up a profile, which the app can't do yet. Debug builds only. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface TestEntryPoint {
    fun userProfileRepository(): UserProfileRepository
}
