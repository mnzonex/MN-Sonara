package com.mnzonex.sonara.ui

import android.Manifest
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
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
        activityRule.onNodeWithText("YOUR LIBRARY").assertExists()
    }
}
