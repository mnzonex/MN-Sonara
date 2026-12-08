package com.mnzonex.sonara.ui

import android.Manifest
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
import org.junit.rules.RuleChain
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenSmokeTest {
    private val activityRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rule = RuleChain
        .outerRule(GrantPermissionRule.grant(Manifest.permission.READ_MEDIA_AUDIO))
        .around(activityRule)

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
        waitForTrackOrEmptyLibrary()
        val description = firstTrackOpenDescription()
        assumeTrue("The connected phone has no indexed local song to play.", description != null)
        activityRule.onNodeWithContentDescription(description!!, useUnmergedTree = true).performClick()
        activityRule.onNodeWithText("NOW PLAYING").assertIsDisplayed()
    }

    @Test
    fun appLaunchesAndShowsTheFourMainTabs() {
        activityRule.onNodeWithText("sonara").assertIsDisplayed()
        activityRule.onNodeWithText("YOUR WORLD. YOUR SOUND.").assertIsDisplayed()
        activityRule.onNodeWithText("Home").assertIsDisplayed()
        activityRule.onNodeWithText("Library").performClick()
        activityRule.onNodeWithText("YOUR LIBRARY").assertIsDisplayed()
        activityRule.onNodeWithText("Playlists").performClick()
        activityRule.onNodeWithText("Your playlists").assertIsDisplayed()
        activityRule.onNodeWithText("Settings").performClick()
        activityRule.onNodeWithText("APPEARANCE").assertIsDisplayed()
        activityRule.onNodeWithText("Dark").assertIsDisplayed()
        activityRule.onNodeWithText("ABOUT").assertIsDisplayed()
        activityRule.onNodeWithText("Open-source & licences").performClick()
        activityRule.onNodeWithText("THIRD-PARTY SOFTWARE").assertIsDisplayed()
    }

    @Test
    fun searchKeepsMainNavigationAndBackReturnsHome() {
        activityRule.onNodeWithContentDescription("Search music").performClick()
        activityRule.onNodeWithText("Songs, artists, albums and more").assertIsDisplayed()
        activityRule.onNodeWithText("FIND SOMETHING TO PLAY").assertIsDisplayed()
        activityRule.onNodeWithText("Library").assertIsDisplayed()
        activityRule.onNodeWithText("Playlists").assertIsDisplayed()

        activityRule.activity.onBackPressedDispatcher.onBackPressed()

        activityRule.waitUntil(5_000L) {
            activityRule.onAllNodesWithText("YOUR WORLD. YOUR SOUND.")
                .fetchSemanticsNodes().isNotEmpty()
        }
        activityRule.onNodeWithText("YOUR WORLD. YOUR SOUND.").assertIsDisplayed()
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
