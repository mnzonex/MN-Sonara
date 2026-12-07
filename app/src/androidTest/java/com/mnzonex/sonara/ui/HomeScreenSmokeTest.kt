package com.mnzonex.sonara.ui

import android.Manifest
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

    @Test
    fun appLaunchesAndShowsTheMusicLibrary() {
        activityRule.onNodeWithText("sonara").assertIsDisplayed()
        activityRule.onNodeWithText("YOUR LIBRARY").assertIsDisplayed()
    }

    @Test
    fun inAppPlaybackButtonChangesBetweenPlayAndPause() {
        val playDescription = "Play Sonara Test Melody"
        val pauseDescription = "Pause Sonara Test Melody"

        // The row itself is clickable, so inspect the unmerged semantics tree
        // to reach its nested play/pause button without activating the row.
        fun hasRowAction(description: String): Boolean =
            activityRule.onAllNodesWithContentDescription(
                description,
                useUnmergedTree = true
            ).fetchSemanticsNodes().isNotEmpty()

        activityRule.waitUntil(15_000L) {
            hasRowAction(playDescription) || hasRowAction(pauseDescription)
        }

        if (hasRowAction(pauseDescription)) {
            activityRule.onNodeWithContentDescription(
                pauseDescription,
                useUnmergedTree = true
            ).assertIsDisplayed().performClick()
            activityRule.waitUntil(10_000L) { hasRowAction(playDescription) }
        }

        activityRule.onNodeWithContentDescription(
            playDescription,
            useUnmergedTree = true
        ).assertIsDisplayed().performClick()

        activityRule.waitUntil(15_000L) { hasRowAction(pauseDescription) }
        activityRule.onNodeWithContentDescription(
            pauseDescription,
            useUnmergedTree = true
        ).assertIsDisplayed().performClick()

        activityRule.waitUntil(10_000L) { hasRowAction(playDescription) }
        activityRule.onNodeWithContentDescription(
            playDescription,
            useUnmergedTree = true
        ).assertIsDisplayed()
    }

    @Test
    fun nowPlayingShowsMetadataTimelineAndQueueControls() {
        activityRule.waitUntil(15_000L) {
            activityRule.onAllNodesWithText("Sonara Test Melody")
                .fetchSemanticsNodes().isNotEmpty()
        }
        activityRule.onNodeWithText("Sonara Test Melody").performClick()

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
