package com.kawaiilock

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Handler
import android.app.KeyguardManager
import android.os.Looper
import android.os.PowerManager
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.view.animation.DecelerateInterpolator
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Displays KawaiiLock as a lightweight screen-on overlay when the user has
 * intentionally disabled Android's native screen lock. It is not a secure
 * replacement for Keyguard and must not be presented as device-grade security.
 */
class KawaiiLockAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var windowManager: WindowManager
    private lateinit var powerManager: PowerManager
    private lateinit var keyguardManager: KeyguardManager
    private var overlay: View? = null
    private var dismissing = false
    private var dismissAnimator: AnimatorSet? = null
    private var startY = 0f
    private var receiverRegistered = false
    private val showOverlayRunnable = Runnable {
        if (::powerManager.isInitialized && ::keyguardManager.isInitialized &&
            OverlayPolicy.shouldShowOverlay(powerManager.isInteractive, keyguardManager.isKeyguardLocked)
        ) showOverlay()
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> {
                    handler.removeCallbacks(showOverlayRunnable)
                    handler.postDelayed(showOverlayRunnable, 280)
                }
                Intent.ACTION_SCREEN_OFF -> {
                    handler.removeCallbacks(showOverlayRunnable)
                    hideOverlay(animated = false)
                }
                Intent.ACTION_USER_PRESENT -> {
                    handler.removeCallbacks(showOverlayRunnable)
                    hideOverlay(animated = false)
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        powerManager = getSystemService(POWER_SERVICE) as PowerManager
        keyguardManager = getSystemService(KEYGUARD_SERVICE) as KeyguardManager

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(screenReceiver, filter)
        }
        receiverRegistered = true

        if (OverlayPolicy.shouldShowOverlay(powerManager.isInteractive, keyguardManager.isKeyguardLocked)) {
            handler.postDelayed(showOverlayRunnable, 350)
        }
    }

    private fun showOverlay() {
        if (overlay != null || !::powerManager.isInitialized) return
        if (!OverlayPolicy.shouldShowOverlay(powerManager.isInteractive, keyguardManager.isKeyguardLocked)) return

        val prefs = getSharedPreferences("kawaii_lock_settings", Context.MODE_PRIVATE)
        val theme = prefs.getInt("theme_index", 0)
        val background: Int
        val accent: Int
        val text: Int
        when (theme) {
            1 -> { background = Color.rgb(239, 232, 255); accent = Color.rgb(151, 119, 218); text = Color.rgb(67, 55, 91) }
            2 -> { background = Color.rgb(226, 247, 239); accent = Color.rgb(83, 174, 139); text = Color.rgb(48, 82, 70) }
            3 -> { background = Color.rgb(38, 37, 58); accent = Color.rgb(224, 147, 190); text = Color.rgb(250, 242, 250) }
            else -> { background = Color.rgb(255, 232, 240); accent = Color.rgb(232, 112, 157); text = Color.rgb(91, 55, 73) }
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(26), dp(32), dp(26), dp(30))
            setBackgroundColor(background)
            isClickable = true
            isFocusable = false
        }
        root.addView(textView("KAWAII LOCK", 13f, accent, true))
        root.addView(textView("🐻", 92f, text, false).apply {
            setPadding(0, dp(28), 0, dp(12))
        })
        root.addView(textView("Hola, qué bueno verte ♡", 21f, text, true))
        val clock = textView("--:--", 62f, text, true).apply {
            setPadding(0, dp(28), 0, dp(2))
        }
        val date = textView("", 16f, text, false).apply {
            setPadding(0, 0, 0, dp(42))
        }
        root.addView(clock)
        root.addView(date)
        root.addView(textView("Toca o desliza hacia arriba", 15f, text, true))
        root.addView(textView("━━━━━━  ↑  ━━━━━━", 20f, accent, true).apply {
            setPadding(0, dp(16), 0, dp(8))
        })
        root.addView(textView("Tu pantalla Kawaii está activa", 12f, text, false).apply {
            setPadding(0, dp(18), 0, 0)
        })

        val tick = object : Runnable {
            override fun run() {
                if (overlay !== root) return
                clock.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                date.text = SimpleDateFormat("EEEE, d 'de' MMMM", Locale("es", "CL")).format(Date())
                    .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("es", "CL")) else it.toString() }
                handler.postDelayed(this, 30_000)
            }
        }
        root.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { startY = event.y; true }
                MotionEvent.ACTION_UP -> {
                    val swipeDistance = startY - event.y
                    val swipeUp = swipeDistance > dp(65)
                    val swipeDown = swipeDistance < -dp(65)
                    if (swipeUp || swipeDown || event.eventTime - event.downTime < 700) hideOverlay(animated = true)
                    true
                }
                else -> true
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE
        ).apply {
            gravity = Gravity.CENTER
            title = "Kawaii Lock display"
        }

        try {
            windowManager.addView(root, params)
            overlay = root
            tick.run()
            root.tag = tick
        } catch (_: RuntimeException) {
            overlay = null
        }
    }

    private fun hideOverlay(animated: Boolean = false) {
        val current = overlay ?: return
        if (dismissing) {
            if (animated) return
            dismissAnimator?.cancel()
            return
        }
        (current.tag as? Runnable)?.let { handler.removeCallbacks(it) }

        fun removeCurrent() {
            if (overlay !== current) return
            try {
                windowManager.removeView(current)
            } catch (_: IllegalArgumentException) {
            } catch (_: IllegalStateException) {
            }
            overlay = null
            dismissing = false
            dismissAnimator = null
        }

        if (!animated) {
            removeCurrent()
            return
        }

        // Short, lightweight transition before revealing the home screen.
        dismissing = true
        val fade = ObjectAnimator.ofFloat(current, View.ALPHA, 1f, 0f)
        val shrinkX = ObjectAnimator.ofFloat(current, View.SCALE_X, 1f, 0.94f)
        val shrinkY = ObjectAnimator.ofFloat(current, View.SCALE_Y, 1f, 0.94f)
        val lift = ObjectAnimator.ofFloat(current, View.TRANSLATION_Y, 0f, -dp(22).toFloat())
        AnimatorSet().apply {
            dismissAnimator = this
            playTogether(fade, shrinkX, shrinkY, lift)
            duration = 230L
            interpolator = DecelerateInterpolator()
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    removeCurrent()
                }

                override fun onAnimationCancel(animation: Animator) {
                    removeCurrent()
                }
            })
            start()
        }
    }

    private fun textView(value: String, size: Float, color: Int, bold: Boolean) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Window changes are expected while the screen is on; do not dismiss
        // the locker just because Android reports an unlocked Keyguard.
    }

    override fun onInterrupt() {
        hideOverlay(animated = false)
    }

    override fun onDestroy() {
        hideOverlay(animated = false)
        handler.removeCallbacksAndMessages(null)
        if (receiverRegistered) {
            try { unregisterReceiver(screenReceiver) } catch (_: IllegalArgumentException) {}
        }
        super.onDestroy()
    }
}
