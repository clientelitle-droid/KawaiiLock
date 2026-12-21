package com.kawaiilock

/**
 * KawaiiLock is a visual overlay, not a replacement for Android Keyguard.
 * Never place it over the system lock screen.
 */
object OverlayPolicy {
    fun shouldShowOverlay(isInteractive: Boolean, isKeyguardLocked: Boolean): Boolean =
        isInteractive && !isKeyguardLocked
}
