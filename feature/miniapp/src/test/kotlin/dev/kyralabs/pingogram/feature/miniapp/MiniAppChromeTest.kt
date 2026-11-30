package dev.kyralabs.pingogram.feature.miniapp

import dev.kyralabs.pingogram.feature.miniapp.bridge.ColorArea
import dev.kyralabs.pingogram.feature.miniapp.bridge.HapticFeedback
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppButton
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppEvent
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppPopup
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppRefusals
import dev.kyralabs.pingogram.feature.miniapp.bridge.PageAnswers
import dev.kyralabs.pingogram.feature.miniapp.bridge.PageButton
import dev.kyralabs.pingogram.feature.miniapp.bridge.PageColor
import dev.kyralabs.pingogram.feature.miniapp.bridge.PopupButton
import dev.kyralabs.pingogram.feature.miniapp.bridge.PopupButtonType
import dev.kyralabs.pingogram.feature.miniapp.bridge.RequestAnswers
import dev.kyralabs.pingogram.feature.miniapp.bridge.Requested
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What the page's events and the user's presses do to the screen around it (Robolectric for `org.json`). */
@RunWith(RobolectricTestRunner::class)
class MiniAppChromeTest {
    private val chrome = MiniAppChrome()

    private fun PageUpdate.answers() = effects.filterIsInstance<MiniAppEffect.Answer>().map { it.answer }

    @Test
    fun `buttons show while visible with text, and only active ones reach the page`() {
        val pay = button(text = "Pay")
        val shown = chrome.after(MiniAppEvent.SetupMainButton(pay)).chrome
        val inactive = shown.after(MiniAppEvent.SetupMainButton(pay.copy(isActive = false))).chrome

        assertEquals(pay, shown.mainButton)
        assertNull(chrome.after(MiniAppEvent.SetupMainButton(pay.copy(text = " "))).chrome.mainButton)
        assertEquals(listOf(PageAnswers.buttonPressed(PageButton.Main)), shown.afterPress(PageButton.Main).answers())
        assertTrue(inactive.afterPress(PageButton.Main).answers().isEmpty())
        assertTrue(chrome.afterPress(PageButton.Settings).answers().isEmpty())
    }

    @Test
    fun `back goes to the page while it shows its back button, else closes`() {
        val withBack = chrome.after(MiniAppEvent.SetupBackButton(isVisible = true)).chrome

        assertEquals(listOf(PageAnswers.buttonPressed(PageButton.Back)), withBack.afterBack().answers())
        assertTrue(chrome.afterBack().closes)
    }

    @Test
    fun `closing asks first where the page asked, and back dismisses the question`() {
        val confirming = chrome.after(MiniAppEvent.SetupClosingBehavior(needsConfirmation = true)).chrome

        val asking = confirming.afterBack()
        assertTrue(asking.chrome.asksToClose)
        assertEquals(false, asking.closes)
        assertEquals(
            false,
            asking.chrome
                .afterBack()
                .chrome.asksToClose,
        )
        assertTrue(asking.chrome.afterCloseRequest().closes)
    }

    @Test
    fun `one popup at a time, answered with the button that closed it or none`() {
        val popup = MiniAppPopup(null, "Sure?", persistentListOf(PopupButton("ok", PopupButtonType.Ok, null)))
        val other = popup.copy(message = "Other")
        val open = chrome.after(MiniAppEvent.OpenPopup(popup)).chrome

        assertEquals(popup, open.after(MiniAppEvent.OpenPopup(other)).chrome.popup)
        assertEquals(listOf(PageAnswers.popupClosed("ok")), open.afterPopupClosed("ok").answers())
        val dismissed = open.afterBack()
        assertNull(dismissed.chrome.popup)
        assertEquals(listOf(PageAnswers.popupClosed(null)), dismissed.answers())
    }

    @Test
    fun `colors, readiness and full screen follow the page`() {
        val red = PageColor.Rgb(0xFF0000)
        val colored = chrome.after(MiniAppEvent.SetColor(ColorArea.BottomBar, red)).chrome
        val full = chrome.after(MiniAppEvent.Fullscreen(isFullscreen = true))

        assertEquals(red, colored.bottomBarColor)
        assertTrue(chrome.after(MiniAppEvent.Ready).chrome.isReady)
        assertTrue(full.chrome.isFullscreen)
        assertEquals(listOf(PageAnswers.fullscreenChanged(true)), full.answers())
        val again = full.chrome.after(MiniAppEvent.Fullscreen(isFullscreen = true)).answers()
        assertEquals(listOf(PageAnswers.fullscreenFailed(alreadyFullscreen = true)), again)
    }

    @Test
    fun `what the page waits for is answered, payments refused with a snackbar`() {
        val invoice = chrome.after(MiniAppEvent.OpenInvoice("abc")).effects

        assertEquals(
            listOf(MiniAppEffect.Answer(MiniAppRefusals.invoiceCancelled("abc")), MiniAppEffect.NoPayments),
            invoice,
        )
        val location = chrome.after(MiniAppEvent.Location(request = true)).answers()
        assertEquals(listOf(MiniAppRefusals.locationUnavailable(request = true)), location)
        val phone = chrome.after(MiniAppEvent.RequestPhone).answers()
        assertEquals(listOf(RequestAnswers.phoneRequested(sent = false)), phone)
        assertTrue(chrome.after(MiniAppEvent.Unsupported(answer = null)).effects.isEmpty())
    }

    @Test
    fun `sizes, haptics and close go to the screen`() {
        val measure = chrome.after(MiniAppEvent.Request(Requested.Viewport)).effects
        val haptic = chrome.after(MiniAppEvent.Haptic(HapticFeedback.SelectionChange)).effects

        assertEquals(listOf(MiniAppEffect.Measure(Requested.Viewport)), measure)
        assertEquals(listOf(MiniAppEffect.Haptic(HapticFeedback.SelectionChange)), haptic)
        assertTrue(chrome.after(MiniAppEvent.Close).closes)
    }

    @Test
    fun `a web link goes to the screen, any other scheme nowhere`() {
        val web = chrome.after(MiniAppEvent.OpenLink("https://example.org/menu")).effects

        assertEquals(listOf(MiniAppEffect.OpenLink("https://example.org/menu")), web)
        assertTrue(chrome.after(MiniAppEvent.OpenLink("javascript:alert(1)")).effects.isEmpty())
        assertTrue(chrome.after(MiniAppEvent.OpenLink("intent://scan#Intent;end")).effects.isEmpty())
    }

    private fun button(text: String) = MiniAppButton(true, true, text, null, null, false, false)
}
