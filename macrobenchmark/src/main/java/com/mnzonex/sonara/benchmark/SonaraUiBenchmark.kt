package com.mnzonex.sonara.macrobenchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Release-like UI benchmarks for the separately installed minified :app:benchmark variant.
 *
 * The target package is isolated from the everyday Perf install. The target app bundles
 * ProfileInstaller so Macrobenchmark can manage profile and shader-cache state safely.
 *
 * Run on a physical device with:
 *   .\gradlew.bat :macrobenchmark:connectedBenchmarkAndroidTest --no-daemon --no-parallel --max-workers=1
 *
 * FrameTimingMetric reports frame duration and frame overrun percentiles; it is more useful
 * than cumulative gfxinfo counters for comparing individual UI journeys.
 */
@RunWith(AndroidJUnit4::class)
class SonaraUiBenchmark {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    private val targetPackage = "com.mnzonex.sonara.benchmark"

    @Test
    fun coldStartup() = benchmarkRule.measureRepeated(
        packageName = targetPackage,
        metrics = listOf(StartupTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.COLD,
        compilationMode = CompilationMode.Partial(
            baselineProfileMode = BaselineProfileMode.Disable,
            warmupIterations = 3
        ),
        // Complete first-run onboarding outside the measured cold-start window.
        setupBlock = {
            launchSonaraHome()
            pressHome()
        }
    ) {
        startActivityAndWait()
        waitForTextContains("What do you want")
    }

    @Test
    fun homeFeedScroll() = benchmarkRule.measureRepeated(
        packageName = targetPackage,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        compilationMode = CompilationMode.Partial(
            baselineProfileMode = BaselineProfileMode.Disable,
            warmupIterations = 3
        ),
        setupBlock = { launchSonaraHome() }
    ) {
        scrollCurrentVerticalList()
    }

    @Test
    fun libraryScroll() = benchmarkRule.measureRepeated(
        packageName = targetPackage,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        compilationMode = CompilationMode.Partial(
            baselineProfileMode = BaselineProfileMode.Disable,
            warmupIterations = 3
        ),
        setupBlock = {
            launchSonaraHome()
            selectTab("Library", "Your library")
        }
    ) {
        scrollCurrentVerticalList()
    }

    @Test
    fun playlistsScroll() = benchmarkRule.measureRepeated(
        packageName = targetPackage,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        compilationMode = CompilationMode.Partial(
            baselineProfileMode = BaselineProfileMode.Disable,
            warmupIterations = 3
        ),
        setupBlock = {
            launchSonaraHome()
            selectTab("Playlists", "COLLECTIONS")
            ensureBenchmarkPlaylists()
        }
    ) {
        scrollCurrentVerticalList()
    }

    @Test
    fun settingsScroll() = benchmarkRule.measureRepeated(
        packageName = targetPackage,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        compilationMode = CompilationMode.Partial(
            baselineProfileMode = BaselineProfileMode.Disable,
            warmupIterations = 3
        ),
        setupBlock = {
            launchSonaraHome()
            selectTab("Settings", "PREFERENCES")
        }
    ) {
        scrollCurrentVerticalList()
    }

    @Test
    fun localPlayerControls() = benchmarkRule.measureRepeated(
        packageName = targetPackage,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        compilationMode = CompilationMode.Partial(
            baselineProfileMode = BaselineProfileMode.Disable,
            warmupIterations = 3
        ),
        setupBlock = {
            launchSonaraHome()
            selectTab("Library", "Your library")
            clickVisibleDescription("Open track 04-Sonara-WAV-Format-Probe", 10_000L)
            waitForContentDescription("Seek position")
        }
    ) {
        repeat(3) {
            val pause = waitForContentDescription("Pause song")
            pause.click()
            val play = waitForContentDescription("Play song")
            play.click()
            waitForContentDescription("Pause song")
        }
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.launchSonaraHome() {
        // Grant media access only to the isolated benchmark package before first launch.
        device.executeShellCommand("pm grant $targetPackage android.permission.READ_MEDIA_AUDIO")
        device.executeShellCommand("pm grant $targetPackage android.permission.POST_NOTIFICATIONS")
        pressHome()
        startActivityAndWait()

        // A newly installed benchmark target starts in the welcome flow. Complete it once
        // before measuring tabs; all onboarding taps remain in setupBlock, never in metrics.
        val getStarted = device.wait(Until.findObject(By.text("Get started")), 2_000L)
        if (getStarted != null) {
            clickVisibleText("Get started", 2_000L)
            clickVisibleText("Not now", 5_000L)
            clickVisibleText("Finish for now", 5_000L)
        }

        ensureHomeTabSelected()
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.ensureHomeTabSelected() {
        if (device.wait(Until.hasObject(By.textContains("What do you want")), 1_000L)) {
            return
        }

        // MainActivity restores the last selected tab after each iteration. Return to Home
        // before the next setup so the next test's tab selection always starts from a known state.
        val homeTab = device.wait(Until.findObject(By.text("Home")), 2_000L)
        if (homeTab != null) {
            clickVisibleObject(homeTab, "Home tab")
        } else {
            // A full-screen player can hide the bottom navigation; close it before selecting Home.
            device.pressBack()
            val recoveredHomeTab = device.wait(Until.findObject(By.text("Home")), 5_000L)
                ?: error("Could not recover the Home tab after returning from the player")
            clickVisibleObject(recoveredHomeTab, "Home tab")
        }

        waitForTextContains("What do you want")
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.selectTab(
        tab: String,
        destinationMarker: String
    ) {
        clickVisibleText(tab, 8_000L)
        waitForTextContains(destinationMarker)
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.ensureBenchmarkPlaylists() {
        // Macrobenchmark runs setupBlock before every measured iteration. Read the persisted
        // collection count first so we seed only once; checking item descriptions only sees
        // currently composed grid cells and used to create duplicate playlists on every pass.
        val collectionCountLabel = device.wait(
            Until.findObject(By.textContains(" collections")),
            5_000L
        ) ?: error("Could not read the playlist collection count")
        val existingCount = collectionCountLabel.text.substringBefore(' ').toIntOrNull()
            ?: error("Playlist collection count was not numeric: ${collectionCountLabel.text}")
        if (existingCount >= 10) return

        // A fresh install needs enough real cards for a repeatable grid-scroll measurement.
        repeat(10 - existingCount) { offset ->
            val index = existingCount + offset
            val name = "Sonara Bench ${index + 1}"
            val artworkDescription = "Cover art for $name"
            if (device.hasObject(By.desc(artworkDescription))) return@repeat

            val addButton = device.wait(Until.findObject(By.desc("Create playlist")), 5_000L)
                ?: error("Could not find the create-playlist control")
            clickVisibleObject(addButton, "create playlist")

            waitForTextContains("Create playlist")
            // The Playlists screen also contains a search EditText behind the dialog.
            // Pick the dialog field by its position so UiAutomator never types into search.
            val editor = device.findObjects(By.clazz("android.widget.EditText"))
                .filter { it.visibleBounds.top > device.displayHeight / 4 }
                .maxByOrNull { it.visibleBounds.top }
                ?: error("Could not find the playlist-name editor inside the dialog")
            editor.click()
            editor.text = name
            // Compose exposes the enabled state of the confirmation action as the source of truth.
            device.waitForIdle(1_000L)
            val confirm = device.wait(
                Until.findObject(By.desc("Confirm create playlist")),
                5_000L
            ) ?: error("Could not find the confirm-create-playlist action")
            check(device.wait(Until.findObject(By.desc("Confirm create playlist")), 5_000L)?.isEnabled == true) {
                "Create playlist remained disabled after entering a name"
            }
            clickVisibleObject(confirm, "confirm create playlist")
            // Room persists the playlist asynchronously; wait for the dialog to close before
            // checking the playlist card using its stable artwork content description.
            check(device.wait(Until.gone(By.desc("Confirm create playlist")), 10_000L)) {
                "Create-playlist dialog did not close after tapping Create: $name"
            }
            check(device.wait(Until.hasObject(By.desc(artworkDescription)), 15_000L)) {
                "Playlist artwork was not visible after creation: $name"
            }
        }
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.clickVisibleText(
        text: String,
        timeoutMs: Long
    ) {
        val target = device.wait(Until.findObject(By.text(text)), timeoutMs)
            ?: error("Could not find text to tap: $text")
        clickVisibleObject(target, "text '$text'")
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.clickVisibleDescription(
        description: String,
        timeoutMs: Long
    ) {
        val target = device.wait(Until.findObject(By.desc(description)), timeoutMs)
            ?: error("Could not find content description to tap: $description")
        clickVisibleObject(target, "content description '$description'")
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.clickVisibleObject(
        target: UiObject2,
        label: String
    ) {
        val bounds = target.visibleBounds
        check(bounds.width() > 0 && bounds.height() > 0) {
            "Target is not visible for tap: $label"
        }
        check(device.click(bounds.centerX(), bounds.centerY())) {
            "Could not tap the center of $label"
        }
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.waitForTextContains(
        text: String
    ) {
        check(device.wait(Until.hasObject(By.textContains(text)), 15_000L)) {
            "Timed out waiting for text: $text"
        }
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.waitForContentDescription(
        description: String
    ): UiObject2 {
        return device.wait(Until.findObject(By.desc(description)), 10_000L)
            ?: error("Timed out waiting for content description: $description")
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.scrollCurrentVerticalList() {
        // Use deterministic touch gestures instead of UiObject2.fling(). Some Compose
        // screens (for example compact Settings) do not emit an accessibility scroll event,
        // which makes fling() wait for its 5-second timeout even when the app stays healthy.
        val width = device.displayWidth
        val height = device.displayHeight
        val x = width / 2
        val startY = (height * 0.82f).toInt()
        val endY = (height * 0.28f).toInt()
        check(startY > endY) { "Device display is too small for a vertical swipe" }

        repeat(2) {
            // Shell input sends a real touch gesture through Android's input dispatcher.
            // UiDevice.swipe can return false on some OEM builds even when the gesture path
            // is available, which falsely fails the benchmark before any frame is measured.
            device.executeShellCommand("input swipe $x $startY $x $endY 350")
            device.waitForIdle(500L)
            device.executeShellCommand("input swipe $x $endY $x $startY 350")
            device.waitForIdle(500L)
        }
    }
}
