package com.nexus.expo.benchmark

import android.os.Build
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

internal const val APP = "com.nexus.expo"

private fun labels(vararg text: String) = By.text(Pattern.compile(text.joinToString("|") { Pattern.quote(it) }))

private fun tab(vararg text: String) = By.pkg(APP).focusable(true).hasChild(labels(*text))

private fun title(vararg text: String) = labels(*text).hasParent(By.focusable(false))

/** The journeys use the same visible labels in either supported locale. */
internal object ExpoJourney {
    private val skip = labels("Skip", "Đóng")
    private val guest = labels("Continue as guest", "Dùng chế độ khách")
    private val agenda = tab("Agenda", "Lịch")
    private val exhibitors = tab("Exhibitors", "Nhà triển lãm")
    private val you = tab("You", "Bạn")
    private val explore = tab("Explore", "Khám phá")
    private val map = By.desc(Pattern.compile("(Venue map,|Bản đồ,).*"))
    private val mapHint = labels("Search booths, exhibitors, talks…", "Tìm gian hàng, nhà triển lãm, sự kiện…")
    private val mapInput = By.pkg(APP).clazz("android.widget.EditText")
    private val agendaHeader = title("Agenda", "Lịch sự kiện")
    private val directoryHeader = title("Exhibitors", "Nhà triển lãm")
    private val badge = labels("Your entry badge", "Thẻ vào cửa của bạn")
    private val scrollables = By.pkg(APP).scrollable(true)
    private const val TIMEOUT = 15_000L

    private fun UiDevice.required(selector: BySelector): UiObject2 =
        checkNotNull(wait(Until.findObject(selector), TIMEOUT)) { "Missing $selector" }

    fun launch(scope: MacrobenchmarkScope) = with(scope) {
        if (Build.VERSION.SDK_INT >= 33) device.executeShellCommand("pm grant $APP android.permission.POST_NOTIFICATIONS")
        startActivityAndWait()
        check(device.wait({ d -> d.hasObject(skip) || d.hasObject(guest) || d.hasObject(agenda) }, TIMEOUT) == true)
        device.findObject(skip)?.let {
            it.click()
            device.required(guest)
        }
        device.findObject(guest)?.click()
        device.required(agenda)
    }

    fun mapAndTabs(device: UiDevice) = with(device) {
        required(explore).click()
        val canvas = required(map)
        // Some Compose versions expose only the editable field above its painted placeholder.
        check(wait({ d -> d.hasObject(mapHint) || d.hasObject(mapInput) }, TIMEOUT) == true)
        val bounds = canvas.visibleBounds
        // The bottom sheet covers the lower map. Start both gestures in its exposed upper half.
        val y = bounds.top + bounds.height() / 3
        swipe(bounds.centerX(), y, bounds.centerX() + bounds.width() / 5, y, 18)
        click(bounds.centerX(), y)
        click(bounds.centerX(), y)
        openAgenda(device)
        scrollList(device)
        required(exhibitors).click()
        required(directoryHeader)
        scrollList(device)
        required(you).click()
        required(badge)
    }

    fun openAgenda(device: UiDevice) {
        device.required(agenda).click()
        device.required(agendaHeader)
        verticalList(device)
    }

    private fun verticalList(device: UiDevice): UiObject2 {
        // Filter rows also scroll. The content list occupies the tallest scrollable viewport.
        device.required(scrollables)
        return checkNotNull(device.findObjects(scrollables).maxByOrNull { it.visibleBounds.height() })
    }

    fun scrollList(device: UiDevice) {
        val list = verticalList(device)
        val bounds = list.visibleBounds
        val margin = bounds.width() / 8
        val chrome = device.required(explore).visibleBounds
        // On phones the floating tabs overlap the bottom of the list. Start the fling above them.
        val bottomMargin = if (chrome.right > bounds.left && chrome.top in (bounds.top + 1) until bounds.bottom) {
            bounds.bottom - chrome.top + margin
        } else margin
        list.setGestureMargins(margin, margin, margin, bottomMargin)
        list.fling(Direction.DOWN)
        device.waitForIdle()
        list.fling(Direction.UP)
        device.waitForIdle()
    }
}
