package com.mimiduku.mobile.overlay

import com.mimiduku.mobile.detect.AdScreenState
import com.mimiduku.mobile.mode.UsageMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShieldTimerTest {
    private val timer = ShieldTimer(maxMillis = 60_000, graceMillis = 3_000)
    private val childFullScreen = AdScreenState(countdownSeconds = 5, mode = UsageMode.CHILD, fullScreen = true)

    @Test
    fun `a full screen ad in child mode is shielded`() {
        assertTrue(timer.shouldShield(childFullScreen, 0))
    }

    @Test
    fun `adult mode and in app ads are not shielded`() {
        assertFalse(timer.shouldShield(childFullScreen.copy(mode = UsageMode.ADULT), 0))
        assertFalse(timer.shouldShield(childFullScreen.copy(fullScreen = false), 0))
        assertFalse(timer.shouldShield(null, 0))
    }

    @Test
    fun `the shield is released after the limit and not raised again for the same ad`() {
        timer.shouldShield(childFullScreen, 0)

        assertTrue(timer.shouldShield(childFullScreen, 59_999))
        assertFalse(timer.shouldShield(childFullScreen, 60_000))
        assertFalse(timer.shouldShield(childFullScreen, 90_000))
    }

    @Test
    fun `a new ad after the previous one ended is shielded again`() {
        timer.shouldShield(childFullScreen, 0)
        timer.shouldShield(childFullScreen, 70_000)

        timer.shouldShield(null, 71_000)

        assertTrue(timer.shouldShield(childFullScreen, 74_000))
    }

    @Test
    fun `the shield is released when the countdown ends and not raised again for the same ad`() {
        assertTrue(timer.shouldShield(childFullScreen, 0))
        assertTrue(timer.shouldShield(childFullScreen.copy(countdownSeconds = 1), 4_000))

        assertFalse(timer.shouldShield(childFullScreen.copy(countdownSeconds = null), 5_000))
        assertFalse(timer.shouldShield(childFullScreen, 6_000))
    }

    @Test
    fun `an ad that never showed a countdown stays shielded until the limit`() {
        val noCountdown = childFullScreen.copy(countdownSeconds = null)

        assertTrue(timer.shouldShield(noCountdown, 0))
        assertTrue(timer.shouldShield(noCountdown, 30_000))
        assertFalse(timer.shouldShield(noCountdown, 60_000))
    }

    @Test
    fun `the shield released by the user is not raised again for the same ad`() {
        assertTrue(timer.shouldShield(childFullScreen, 0))

        timer.release()

        assertFalse(timer.shouldShield(childFullScreen, 1_000))
        timer.shouldShield(null, 2_000)
        assertFalse(timer.shouldShield(childFullScreen, 4_999))
    }

    @Test
    fun `a gap shorter than the grace does not raise the shield again after release`() {
        timer.shouldShield(childFullScreen, 0)
        timer.release()

        timer.shouldShield(null, 1_000)
        timer.shouldShield(null, 3_999)

        assertFalse(timer.shouldShield(childFullScreen, 3_999))
    }

    @Test
    fun `a gap shorter than the grace does not raise the shield again after the countdown ended`() {
        timer.shouldShield(childFullScreen, 0)
        timer.shouldShield(childFullScreen.copy(countdownSeconds = null), 5_000)

        timer.shouldShield(null, 6_000)

        assertFalse(timer.shouldShield(childFullScreen.copy(countdownSeconds = null), 8_000))
    }

    @Test
    fun `a gap of the grace or longer ends the ad and resets the countdown memory`() {
        timer.shouldShield(childFullScreen, 0)
        timer.shouldShield(childFullScreen.copy(countdownSeconds = null), 5_000)
        timer.shouldShield(null, 6_000)

        val noCountdown = childFullScreen.copy(countdownSeconds = null)
        assertTrue(timer.shouldShield(noCountdown, 9_000))
        // 新しい広告として数え直すので、秒数が読めていなかった広告はカウントダウン終了では外れない。
        assertTrue(timer.shouldShield(noCountdown, 20_000))
    }

    @Test
    fun `the gap is measured from its first moment even with repeated nulls`() {
        timer.shouldShield(childFullScreen, 0)
        timer.release()

        timer.shouldShield(null, 1_000)
        timer.shouldShield(null, 2_000)
        timer.shouldShield(null, 4_000)

        assertTrue(timer.shouldShield(childFullScreen, 4_500))
    }
}
