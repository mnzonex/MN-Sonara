package com.mnzonex.sonara.ui

import android.Manifest
import org.junit.Assert.assertTrue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.mnzonex.sonara.MainActivity
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenSmokeTest {
    private val activityRule = createAndroidComposeRule<MainActivity>()

    // Keep the first-run Android permission dialog from covering the Compose UI during smoke tests.
    @get:Rule(order = 0)
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(
        Manifest.permission.READ_MEDIA_AUDIO,
        Manifest.permission.POST_NOTIFICATIONS
    )

    @get:Rule(order = 1)
    val rule = activityRule

    private fun firstTrackOpenDescription(): String? =
        activityRule.onAllNodesWithContentDescription(
            "Open track ",
            substring = true,
            useUnmergedTree = true
        ).fetchSemanticsNodes()
            .firstOrNull()
            ?.let { node ->
                runCatching {
                    node.config[SemanticsProperties.ContentDescription].firstOrNull()
                }.getOrNull()
            }

    private fun waitForTrackOrEmptyLibrary() {
        activityRule.waitUntil(20_000L) {
            firstTrackOpenDescription() != null ||
                activityRule.onAllNodesWithText("Your library is ready")
                    .fetchSemanticsNodes().isNotEmpty() ||
                activityRule.onAllNodesWithText("Your music is almost home")
                    .fetchSemanticsNodes().isNotEmpty() ||
                activityRule.onAllNodesWithText("Allow music access")
                    .fetchSemanticsNodes().isNotEmpty() ||
                activityRule.onAllNodesWithText("Finding your music")
                    .fetchSemanticsNodes().isNotEmpty() ||
                activityRule.onAllNodesWithText("No songs found.")
                    .fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun openFirstLocalTrackOrSkip() {
        activityRule.waitUntil(10_000L) {
            activityRule.onAllNodesWithText("Your library")
                .fetchSemanticsNodes().isNotEmpty()
        }
        waitForTrackOrEmptyLibrary()
        val description = firstTrackOpenDescription()
        assumeTrue("The connected phone has no indexed local song to play.", description != null)
        activityRule.onNodeWithContentDescription(description!!, useUnmergedTree = true).performClick()
        activityRule.waitUntil(10_000L) {
            activityRule.onAllNodesWithText("NOW PLAYING")
                .fetchSemanticsNodes().isNotEmpty()
        }
        activityRule.onNodeWithText("NOW PLAYING").assertIsDisplayed()
    }

    @Test
    fun appLaunchesAndShowsTheFourMainTabs() {
        activityRule.onNodeWithContentDescription("Sonara").assertIsDisplayed()
        activityRule.onNodeWithText("What do you want", substring = true).assertIsDisplayed()
        activityRule.onNodeWithText("Home").assertIsDisplayed()

        activityRule.onNodeWithText("Library").performClick()
        activityRule.onNodeWithText("Your library").assertIsDisplayed()
        activityRule.onNodeWithText("ON THIS DEVICE").assertIsDisplayed()

        activityRule.onNodeWithText("Playlists").performClick()
        activityRule.onNodeWithText("Your playlists start here").assertIsDisplayed()
        activityRule.onNodeWithContentDescription("Create playlist").assertIsDisplayed()

        activityRule.onNodeWithText("Settings").performClick()
        activityRule.onNodeWithText("PREFERENCES").assertIsDisplayed()
        activityRule.onNodeWithText("APPEARANCE").assertIsDisplayed()
        assertTrue(activityRule.onAllNodesWithText("MN Sonara").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun searchInputIsMinimalAndCloseReturnsHome() {
        activityRule.onNodeWithText("Search songs, artists, albums").performClick()
        activityRule.onNodeWithText("Find music").assertIsDisplayed()
        activityRule.onNodeWithText("SONGS, ARTISTS AND ALBUMS").assertIsDisplayed()
        activityRule.onNodeWithText("Songs, artists, albums and more").assertIsDisplayed()
        activityRule.onNodeWithText("Close").performClick()

        activityRule.waitUntil(5_000L) {
            activityRule.onAllNodesWithText("Search songs, artists, albums")
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun inAppPlaybackButtonChangesBetweenPlayAndPause() {
        activityRule.onNodeWithText("Library").performClick()
        openFirstLocalTrackOrSkip()

        activityRule.waitUntil(10_000L) {
            activityRule.onAllNodesWithContentDescription("Pause song")
                .fetchSemanticsNodes().isNotEmpty()
        }
        activityRule.onNodeWithContentDescription("Pause song").assertIsDisplayed().performClick()

        activityRule.waitUntil(10_000L) {
            activityRule.onAllNodesWithContentDescription("Play song")
                .fetchSemanticsNodes().isNotEmpty()
        }
        activityRule.onNodeWithContentDescription("Play song").assertIsDisplayed().performClick()

        activityRule.waitUntil(15_000L) {
            activityRule.onAllNodesWithContentDescription("Pause song")
                .fetchSemanticsNodes().isNotEmpty()
        }
        activityRule.onNodeWithContentDescription("Pause song").assertIsDisplayed()
    }

    @Test
    fun nowPlayingShowsMetadataTimelineAndQueueControls() {
        activityRule.onNodeWithText("Library").performClick()
        openFirstLocalTrackOrSkip()

        activityRule.onNodeWithContentDescription("Seek position").assertIsDisplayed()
        activityRule.onNodeWithContentDescription("Previous track").assertIsDisplayed()
        activityRule.onNodeWithContentDescription("Next track").assertIsDisplayed()
        activityRule.onNodeWithContentDescription("Pause song").assertIsDisplayed()

        activityRule.activity.runOnUiThread {
            activityRule.activity.onBackPressedDispatcher.onBackPressed()
        }
    }
}
