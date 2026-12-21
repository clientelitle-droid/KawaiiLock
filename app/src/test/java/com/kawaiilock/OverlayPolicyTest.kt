package com.kawaiilock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayPolicyTest {
    @Test
    fun doesNotShowWhenScreenIsOff() {
        assertFalse(OverlayPolicy.shouldShowOverlay(false, false))
    }

    @Test
    fun doesNotCoverAndroidKeyguard() {
        assertFalse(OverlayPolicy.shouldShowOverlay(true, true))
    }

    @Test
    fun showsOnlyWhenScreenIsOnAndNativeKeyguardIsNotLocked() {
        assertTrue(OverlayPolicy.shouldShowOverlay(true, false))
    }
}
