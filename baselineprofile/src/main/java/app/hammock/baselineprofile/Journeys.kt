package app.hammock.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.Until

/** The app under test. */
const val PACKAGE = "app.hammock"

private const val WAIT_MS = 10_000L
private const val SETTLE_MS = 1_500L

// Short: an empty shelf has no list, and the run shouldn't stall there.
private const val LIST_WAIT_MS = 2_000L

/** Waits until Home is on screen: the floating bar's Home tab is there. */
fun MacrobenchmarkScope.waitForHome() {
    device.wait(Until.hasObject(By.desc("Home")), WAIT_MS)
    device.waitForIdle()
}

/** Flings the main list down and back up, so its cards are drawn and scrolled. */
fun MacrobenchmarkScope.scrollMainList() {
    fling(Direction.DOWN)
    fling(Direction.UP)
}

/** Finds the list afresh for each gesture: it can be redrawn while the page settles. */
private fun MacrobenchmarkScope.fling(direction: Direction) {
    device.wait(Until.hasObject(By.scrollable(true)), LIST_WAIT_MS)
    try {
        val list = device.findObject(By.scrollable(true)) ?: return
        // Keep the gesture clear of the system gesture areas at the edges.
        list.setGestureMargin(device.displayWidth / 5)
        list.fling(direction)
    } catch (_: StaleObjectException) {
        // The page was redrawn mid-gesture; skip this fling rather than fail the run.
    }
    device.waitForIdle()
}

/** Taps a tab on the floating bar by its spoken name and lets the shelf settle. */
fun MacrobenchmarkScope.openTab(name: String) {
    device.findObject(By.desc(name))?.click() ?: return
    device.waitForIdle()
    Thread.sleep(SETTLE_MS)
}

/** Opens the first card whose spoken label starts with [prefix], then goes back. */
fun MacrobenchmarkScope.openAndBack(prefix: String) {
    val card = device.findObject(By.descStartsWith(prefix)) ?: return
    card.click()
    device.waitForIdle()
    Thread.sleep(SETTLE_MS)
    scrollMainList()
    device.pressBack()
    device.waitForIdle()
}

/** The everyday path: Home, every shelf, an item page, the calendar, History and Settings. */
fun MacrobenchmarkScope.everydayJourney() {
    waitForHome()
    scrollMainList()
    openAndBack("Continue")
    for (tab in listOf("Movies", "TV shows", "Games", "Books")) {
        openTab(tab)
        scrollMainList()
    }
    openTab("Home")
    openAndBack("Release calendar")
    openAndBack("History")
    openAndBack("Settings")
}
