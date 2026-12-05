package dev.azagra.forkyhome

import dev.azagra.forkyhome.ui.PopupRect
import dev.azagra.forkyhome.ui.computeTrebuchetPopupPlacement
import dev.azagra.forkyhome.ui.shouldCollapseSystemShortcuts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrebuchetAppPopupLayoutTest {

    private fun place(
        anchor: PopupRect,
        popupWidthPx: Int = 648,
        popupHeightPx: Int = 600,
        screenWidthPx: Int = 1080,
        screenHeightPx: Int = 2400,
        isRtl: Boolean = false,
    ) = computeTrebuchetPopupPlacement(
        anchor = anchor,
        popupWidthPx = popupWidthPx,
        popupHeightPx = popupHeightPx,
        screenWidthPx = screenWidthPx,
        screenHeightPx = screenHeightPx,
        insetsLeftPx = 0,
        insetsTopPx = 100,
        insetsRightPx = 0,
        insetsBottomPx = 120,
        arrowWidthPx = 36,
        arrowHeightPx = 30,
        arrowOffsetVerticalPx = -3,
        arrowOffsetHorizontalPx = 60,
        extraVerticalPaddingPx = 12,
        isRtl = isRtl,
    )

    @Test
    fun `opens above and left-aligned in LTR with arrow aligned to icon center`() {
        val anchor = PopupRect(left = 200, top = 1000, right = 380, bottom = 1180)
        val result = place(anchor = anchor, isRtl = false)

        assertTrue(result.isAboveIcon)
        assertTrue(result.isLeftAligned)
        assertTrue(result.showArrow)
        assertFalse(result.arrowPointingUp)
        assertEquals(212, result.popupX)
        assertEquals(361, result.popupY)
        assertEquals(272, result.arrowX)
        assertEquals(958, result.arrowY)
        assertEquals(1f, result.pivotFractionY)
    }

    @Test
    fun `opens above and right-aligned in RTL when space allows`() {
        val anchor = PopupRect(left = 600, top = 1000, right = 780, bottom = 1180)
        val result = place(anchor = anchor, isRtl = true)

        assertTrue(result.isAboveIcon)
        assertFalse(result.isLeftAligned)
        assertTrue(result.showArrow)
        assertFalse(result.arrowPointingUp)
        assertEquals(120, result.popupX)
        assertEquals(672, result.arrowX)
    }

    @Test
    fun `flips to right alignment in LTR when icon is near right screen edge`() {
        val anchor = PopupRect(left = 850, top = 1000, right = 1030, bottom = 1180)
        val result = place(anchor = anchor, isRtl = false)

        assertTrue(result.isAboveIcon)
        assertFalse(result.isLeftAligned)
        assertTrue(result.showArrow)
        assertEquals(370, result.popupX)
        assertTrue(result.popupX + 648 <= 1080)
    }

    @Test
    fun `opens below icon with upward arrow when near top status bar inset`() {
        val anchor = PopupRect(left = 200, top = 150, right = 380, bottom = 330)
        val result = place(anchor = anchor, isRtl = false)

        assertFalse(result.isAboveIcon)
        assertTrue(result.arrowPointingUp)
        assertTrue(result.showArrow)
        assertEquals(369, result.popupY)
        assertEquals(342, result.arrowY)
        assertEquals(0f, result.pivotFractionY)
    }

    @Test
    fun `centers horizontally and hides arrow when neither horizontal side fits`() {
        val anchor = PopupRect(left = 260, top = 1000, right = 440, bottom = 1180)
        val result = place(anchor = anchor, screenWidthPx = 700, popupWidthPx = 648)

        assertFalse(result.showArrow)
        assertEquals(26, result.popupX)
        assertEquals(0.5f, result.pivotFractionX)
    }

    @Test
    fun `centers vertically and hides arrow when neither top nor bottom fits`() {
        val anchor = PopupRect(left = 400, top = 300, right = 580, bottom = 480)
        val result = place(anchor = anchor, screenHeightPx = 1000, popupHeightPx = 700)

        assertFalse(result.showArrow)
        assertEquals(150, result.popupY)
        assertEquals(0.5f, result.pivotFractionY)
    }

    @Test
    fun `system shortcut collapse follows Trebuchet threshold of 6`() {
        assertFalse(shouldCollapseSystemShortcuts(deepShortcutCount = 0, systemShortcutCount = 7))
        assertFalse(shouldCollapseSystemShortcuts(deepShortcutCount = 2, systemShortcutCount = 4))
        assertTrue(shouldCollapseSystemShortcuts(deepShortcutCount = 1, systemShortcutCount = 6))
        assertTrue(shouldCollapseSystemShortcuts(deepShortcutCount = 4, systemShortcutCount = 3))
    }
}
