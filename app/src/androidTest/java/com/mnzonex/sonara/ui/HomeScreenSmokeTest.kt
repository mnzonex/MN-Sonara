package com.mnzonex.sonara.ui

import android.Manifest
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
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
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenSmokeTest {
    private val activityRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rule = RuleChain
        .outerRule(GrantPermissionRule.grant(Manifest.permission.READ_MEDIA_AUDIO))
        .around(activityRule)

    private val trackPlaybackAction = SemanticsMatcher("a local track play or pause button") { node ->
        val descriptions = runCatching {
            node.config[SemanticsProperties.ContentDescription]
        }.getOrDefault(emptyList())
        descriptions.any { it.startsWith("Play ") || it.startsWith("Pause ") }
    }

    private fun firstTrackActionDescription(): String? =
        activityRule.onAllNodes(trackPlaybackAction, useUnmergedTree = true)
            .fetchSemanticsNodes()
            .firstOrNull()
            ?.let { node ->
                runCatching {
                    node.config[SemanticsProperties.ContentDescription].firstOrNull()
                }.getOrNull()
            }

    private fun waitForTrackOrEmptyLibrary() {
        activityRule.waitUntil(20_000L) {
            firstTrackActionDescription() != null ||
                activityRule.onAllNodesWithText("Your library is ready")
                    .fetchSemanticsNodes().isNotEmpty() ||
                activityRule.onAllNodesWithText("Your music is almost home")
                    .fetchSemanticsNodes().isNotEmpty() ||
                activityRule.onAllNodesWithText("Allow music access")
                    .fetchSemanticsNodes().isNotEmpty() ||
                activityRule.onAllNodesWithText("Finding your music")
                    .fetchSemanticsNodes().isNotEmpty() ||
                activityRule.onAllNodesWithText("No music found yet", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun appLaunchesAndShowsTheFourMainTabs() {
        activityRule.onNodeWithText("sonara").assertIsDisplayed()
        activityRule.onNodeWithText("Discover").assertIsDisplayed()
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
            activityRule.onAllNodesWithText("Discover")
                .fetchSemanticsNodes().isNotEmpty()
        }
        activityRule.onNodeWithText("Discover").assertIsDisplayed()
    }

    @Test
    fun inAppPlaybackButtonChangesBetweenPlayAndPause() {
        activityRule.onNodeWithText("Library").performClick()
        waitForTrackOrEmptyLibrary()
        val initialAction = firstTrackActionDescription()
        assumeTrue("The connected phone has no indexed local song to play.", initialAction != null)

        val trackTitle = initialAction!!.removePrefix("Play ").removePrefix("Pause ")
        val playDescription = "Play $trackTitle"
        val pauseDescription = "Pause $trackTitle"

        if (initialAction.startsWith("Pause ")) {
            activityRule.onNodeWithContentDescription(
                pauseDescription,
                useUnmergedTree = true
            ).assertIsDisplayed().performClick()
            activityRule.waitUntil(10_000L) {
                activityRule.onAllNodesWithContentDescription(
                    playDescription,
                    useUnmergedTree = true
                ).fetchSemanticsNodes().isNotEmpty()
            }
        }

        activityRule.onNodeWithContentDescription(
            playDescription,
            useUnmergedTree = true
        ).assertIsDisplayed().performClick()

        activityRule.waitUntil(15_000L) {
            activityRule.onAllNodesWithContentDescription(
                pauseDescription,
                useUnmergedTree = true
            ).fetchSemanticsNodes().isNotEmpty()
        }
        activityRule.onNodeWithContentDescription(
            pauseDescription,
            useUnmergedTree = true
        ).assertIsDisplayed().performClick()

        activityRule.waitUntil(10_000L) {
            activityRule.onAllNodesWithContentDescription(
                playDescription,
                useUnmergedTree = true
            ).fetchSemanticsNodes().isNotEmpty()
        }
        activityRule.onNodeWithContentDescription(
            playDescription,
            useUnmergedTree = true
        ).assertIsDisplayed()
    }

    @Test
    fun nowPlayingShowsMetadataTimelineAndQueueControls() {
        activityRule.onNodeWithText("Library").performClick()
        waitForTrackOrEmptyLibrary()
        val action = firstTrackActionDescription()
        assumeTrue("The connected phone has no indexed local song to open.", action != null)
        val trackTitle = action!!.removePrefix("Play ").removePrefix("Pause ")

        activityRule.onNodeWithText(trackTitle).performClick()

        activityRule.onNodeWithText("NOW PLAYING").assertIsDisplayed()
        activityRule.onNodeWithContentDescription("Seek position").assertIsDisplayed()
        activityRule.onNodeWithContentDescription("Previous track").assertIsDisplayed()
        activityRule.onNodeWithContentDescription("Next track").assertIsDisplayed()

        activityRule.waitUntil(10_000L) {
            activityRule.onAllNodesWithContentDescription("Pause")
                .fetchSemanticsNodes().isNotEmpty()
        }
        activityRule.onNodeWithContentDescription("Pause").assertIsDisplayed()
        activityRule.activity.runOnUiThread {
            activityRule.activity.onBackPressedDispatcher.onBackPressed()
        }
    }
}
