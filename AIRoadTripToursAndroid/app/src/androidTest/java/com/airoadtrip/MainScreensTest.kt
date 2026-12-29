package com.airoadtrip

import android.Manifest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.airoadtrip.core.models.UserProfile
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Opens the real app and walks through its main screens.
 *
 * Runs without API keys and without a network connection, so nothing here can spend money. The
 * emulator needs a location (see `android-ci.yml`). Each test starts with cleared app data.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MainScreensTest {

    @get:Rule(order = 0)
    val location: GrantPermissionRule = GrantPermissionRule.grant(
        Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION
    )

    @get:Rule(order = 1)
    val app = createAndroidComposeRule<MainActivity>()

    // region Steps

    private fun waitForText(text: String) =
        app.waitUntilAtLeastOneExists(hasText(text), TIMEOUT_MS)

    private fun waitForButton(description: String) =
        app.waitUntilAtLeastOneExists(hasContentDescription(description), TIMEOUT_MS)

    private fun tapText(text: String) {
        waitForText(text)
        app.onNodeWithText(text).performClick()
    }

    private fun tapButton(description: String) {
        waitForButton(description)
        app.onNodeWithContentDescription(description).performClick()
    }

    private fun field(label: String): SemanticsNodeInteraction =
        app.onNode(hasSetTextAction() and hasText(label))

    private fun skipOnboarding() {
        tapText("Skip")
        waitForButton("Profile")
    }

    private fun openProfile() {
        tapButton("Profile")
        waitForText("My Vehicles")
    }

    private fun openFromProfile(item: String) {
        app.onNodeWithText(item).performScrollTo().performClick()
        app.waitUntilDoesNotExist(hasText("Token Balance", substring = true), TIMEOUT_MS)
    }

    // endregion

    @Test
    fun onboardingLeadsToDiscoverAndSavesInterests() {
        waitForText("Welcome to\nAI Road Trip Tours")
        tapText("Next")
        waitForText("What You'll Experience")
        tapText("Next")
        tapText("History")
        tapText("Nature")
        tapText("Next")
        waitForText("Location Access")
        tapText("Get Started")

        openProfile()
        waitForText("History, Nature")
        app.onNodeWithText("2 selected").assertIsDisplayed()
    }

    @Test
    fun onboardingIsShownOnlyOnce() {
        skipOnboarding()
        app.activityRule.scenario.close()

        ActivityScenario.launch(MainActivity::class.java).use {
            waitForButton("Create Route Tour")
            assertEquals(0, app.onAllNodesWithText("Skip").fetchSemanticsNodes().size)
        }
    }

    @Test
    fun everyProfileScreenOpensAndGoesBack() {
        skipOnboarding()
        openProfile()
        for ((item, landmark) in listOf(
            "My Tours" to "No Saved Tours",
            "My Vehicles" to "No vehicles yet",
            "Offline Downloads" to "No Tours Available",
            "Settings" to "Audio & Narration",
        )) {
            openFromProfile(item)
            waitForText(landmark)
            tapButton("Back")
            waitForText("Guest")
        }
    }

    @Test
    fun interestsCanBeChangedFromTheProfile() {
        skipOnboarding()
        openProfile()
        openFromProfile("Interests")
        waitForText("Edit Interests")
        app.onNodeWithText("Save").assertIsNotEnabled()
        tapText("Architecture")
        tapText("Save")
        waitForText("1 selected")
    }

    @Test
    fun aVehicleCanBeAddedAndDeleted() {
        skipOnboarding()
        openProfile()
        openFromProfile("My Vehicles")
        tapButton("Add vehicle")
        waitForText("Add Vehicle")
        app.onNodeWithText("Save").assertIsNotEnabled()
        field("Make").performTextInput("Rivian")
        field("Model").performTextInput("R1S")
        field("Year").performTextInput("2025")
        field("Battery (kWh)").performTextInput("135")
        field("EPA range (miles)").performTextInput("321")
        app.onNodeWithText("Save").assertIsNotEnabled()
        app.onNodeWithText("CCS").performClick()
        app.onNodeWithText("Save").assertIsEnabled().performClick()

        val delete = hasContentDescription("Delete", substring = true) and hasContentDescription("Rivian", substring = true)
        app.waitUntilAtLeastOneExists(delete, TIMEOUT_MS)
        app.onNode(delete).performClick()
        waitForText("Delete vehicle?")
        app.onNodeWithText("Delete").performClick()
        waitForText("No vehicles yet")
    }

    @Test
    fun aNameSetInSettingsShowsOnTheProfile() {
        skipOnboarding()
        openProfile()
        openFromProfile("Settings")
        waitForText("Account")
        field("Name").performTextInput("Maria")
        tapButton("Back")
        waitForText("Maria")
    }

    @Test
    fun discoverWithoutANetworkShowsAMessageInsteadOfCrashing() {
        skipOnboarding()
        waitForText("Select categories to search")
        app.onNodeWithText("Search 0 Categories").assertIsNotEnabled()
        app.onNodeWithText("Restaurant").performClick()
        tapText("Search 1 Category")
        waitForText("Retry")
        tapText("Retry")
        waitForText("Select categories to search")
    }

    @Test
    fun theRouteTourScreenOpens() {
        skipOnboarding()
        tapButton("Create Route Tour")
        waitForText("Where are you going?")
        app.onNode(hasText("Create Route Tour") and hasClick()).assertIsNotEnabled()
    }

    @Test
    fun costAnalyticsIsOnlyForAdmins() {
        skipOnboarding()
        openProfile()
        assertEquals(0, app.onAllNodesWithText("Cost Analytics (Admin)").fetchSemanticsNodes().size)

        val repository = EntryPointAccessors.fromApplication(
            ApplicationProvider.getApplicationContext(), TestEntryPoint::class.java
        ).userProfileRepository()
        runBlocking { repository.saveProfile(UserProfile(id = "owner", name = "Owner", isAdmin = true)) }
        waitForText("Cost Analytics (Admin)")
        openFromProfile("Cost Analytics (Admin)")
        waitForText("Grand Total (All Services)")
    }

    private fun hasClick() = androidx.compose.ui.test.hasClickAction()

    private companion object {
        const val TIMEOUT_MS = 20_000L
    }
}
