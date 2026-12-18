package com.kawaiilock

import android.app.Activity
import android.app.AlertDialog
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var policyManager: DevicePolicyManager
    private lateinit var adminComponent: ComponentName
    private lateinit var clockView: TextView
    private lateinit var dateView: TextView
    private lateinit var statusView: TextView
    private val prefs by lazy { getSharedPreferences("kawaii_lock_settings", Context.MODE_PRIVATE) }
    private val handler = Handler(Looper.getMainLooper())
    private var themeIndex = 0

    private data class Palette(val name: String, val background: Int, val surface: Int, val accent: Int, val text: Int)
    private val palettes = listOf(
        Palette("Rosa", Color.rgb(255, 232, 240), Color.WHITE, Color.rgb(232, 112, 157), Color.rgb(91, 55, 73)),
        Palette("Lavanda", Color.rgb(239, 232, 255), Color.WHITE, Color.rgb(151, 119, 218), Color.rgb(67, 55, 91)),
        Palette("Menta", Color.rgb(226, 247, 239), Color.WHITE, Color.rgb(83, 174, 139), Color.rgb(48, 82, 70)),
        Palette("Noche", Color.rgb(38, 37, 58), Color.rgb(57, 54, 80), Color.rgb(224, 147, 190), Color.rgb(250, 242, 250))
    )

    private val clockTick = object : Runnable {
        override fun run() {
            if (::clockView.isInitialized) {
                clockView.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                dateView.text = SimpleDateFormat("EEEE, d 'de' MMMM", Locale("es", "CL")).format(Date())
                    .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("es", "CL")) else it.toString() }
            }
            handler.postDelayed(this, 30_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        policyManager = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        adminComponent = ComponentName(this, KawaiiDeviceAdminReceiver::class.java)
        themeIndex = prefs.getInt("theme_index", 0).coerceIn(palettes.indices)
        if (prefs.getBoolean("setup_completed", false)) buildLockScreen() else buildSetupScreen()
        handler.post(clockTick)
    }

    override fun onResume() {
        super.onResume()
        if (::statusView.isInitialized) refreshStatus()
    }

    override fun onDestroy() {
        handler.removeCallbacks(clockTick)
        super.onDestroy()
    }

    private var touchStartY = 0f

    private fun buildSetupScreen() {
        val p = palettes[themeIndex]
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(28), dp(24), dp(28))
            setBackgroundColor(p.background)
        }
        page.addView(label("KAWAII LOCK", 14f, p.accent, true))
        page.addView(label("🐻", 76f, p.text, false).apply { setPadding(0, dp(18), 0, dp(8)) })
        page.addView(label("¡Vamos a configurarlo!", 24f, p.text, true))
        page.addView(label("Elige cómo quieres entrar a KawaiiLock.", 15f, p.text, false).apply {
            setPadding(dp(8), dp(8), dp(8), dp(18))
        })
        page.addView(actionButton("↑  Deslizar para desbloquear", p) {
            prefs.edit().putBoolean("setup_completed", true).putString("unlock_mode", "swipe")
                .remove("pin_hash").remove("pin_salt").apply()
            buildLockScreen()
        })
        page.addView(actionButton("🔢  Usar PIN de KawaiiLock", p) { configurePin() })
        page.addView(actionButton("🌸  Activar pantalla al encender", p) { openAccessibilitySettings() })
        page.addView(label(
            "Importante: estos métodos protegen la entrada dentro de KawaiiLock. La pantalla de bloqueo segura del teléfono sigue siendo administrada por Android.",
            12f, p.text, false
        ).apply { setPadding(dp(8), dp(20), dp(8), 0) })
        setContentView(page)
    }

    private fun buildLockScreen() {
        val palette = palettes[themeIndex]
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(26), dp(32), dp(26), dp(30))
            setBackgroundColor(palette.background)
            isClickable = true
            isFocusable = true
        }
        root.addView(label("KAWAII LOCK", 13f, palette.accent, true).apply {
            letterSpacing = 0.22f
        })
        root.addView(label("🐻", 92f, palette.text, false).apply {
            setPadding(0, dp(28), 0, dp(12))
        })
        root.addView(label("Hola, qué bueno verte ♡", 21f, palette.text, true))
        clockView = label("--:--", 62f, palette.text, true).apply {
            setPadding(0, dp(28), 0, dp(2))
        }
        dateView = label("", 16f, palette.text, false).apply {
            setPadding(0, 0, 0, dp(42))
        }
        root.addView(clockView)
        root.addView(dateView)
        root.addView(label("Desliza hacia arriba para desbloquear", 15f, palette.text, true))
        root.addView(label("━━━━━━  ↑  ━━━━━━", 20f, palette.accent, true).apply {
            setPadding(0, dp(16), 0, dp(8))
        })
        root.addView(label("Tu espacio seguro y bonito", 12f, palette.text, false).apply {
            setPadding(0, dp(18), 0, 0)
        })
        setContentView(root)
        handler.removeCallbacks(clockTick)
        clockTick.run()
        root.setOnTouchListener { _, event ->
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    touchStartY = event.y
                    true
                }
                android.view.MotionEvent.ACTION_UP -> {
                    val distance = touchStartY - event.y
                    if (distance > dp(70)) unlockToDashboard()
                    true
                }
                else -> true
            }
        }
    }

    private fun unlockToDashboard() {
        if (prefs.getString("unlock_mode", "swipe") == "pin") {
            showPinGate { buildScreen() }
        } else {
            buildScreen()
        }
    }

    private fun returnToLocker() {
        buildLockScreen()
    }

    override fun onBackPressed() {
        returnToLocker()
    }

    private fun buildScreen() {
        val palette = palettes[themeIndex]
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(palette.background)
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(26), dp(22), dp(24))
        }

        content.addView(label("KAWAII LOCK · PANEL", 13f, palette.accent, true).apply { letterSpacing = 0.18f })
        content.addView(label("🐻", 66f, palette.text, false).apply { setPadding(0, dp(8), 0, 0) })
        content.addView(label("Tu espacio seguro y bonito", 19f, palette.text, true))
        clockView = label("--:--", 54f, palette.text, true).apply { setPadding(0, dp(18), 0, 0) }
        content.addView(clockView)
        dateView = label("", 15f, palette.text, false).apply { setPadding(0, 0, 0, dp(18)) }
        content.addView(dateView)

        val statusCard = card(palette)
        statusCard.addView(label("ESTADO DEL BLOQUEO", 12f, palette.accent, true))
        statusView = label("", 14f, palette.text, false).apply { setPadding(0, dp(7), 0, 0) }
        statusCard.addView(statusView)
        content.addView(statusCard)

        content.addView(actionButton("♡  Volver a pantalla Kawaii", palette) { returnToLocker() })
        content.addView(actionButton("🔒  Bloquear teléfono ahora", palette) { lockForTest() })
        content.addView(actionButton("Activar permiso de bloqueo", palette) { requestAdmin() })
        content.addView(actionButton("🌸  Configurar pantalla al encender", palette) { openAccessibilitySettings() })
        content.addView(actionButton("Tipo de desbloqueo: ${if (prefs.getString("unlock_mode", "swipe") == "pin") "PIN" else "Deslizar"}", palette) { showUnlockTypeSettings() })
        content.addView(actionButton(if (prefs.contains("pin_hash")) "Cambiar PIN de KawaiiLock" else "Configurar PIN de KawaiiLock", palette) { configurePin() })
        if (prefs.contains("pin_hash")) {
            content.addView(actionButton("Quitar PIN de la aplicación", palette) { removePin() })
        }
        content.addView(actionButton("Vista de bloqueo Kawaii", palette) { showLockPreview() })
        content.addView(actionButton("Cambiar tema: ${palette.name}", palette) { cycleTheme() })
        content.addView(actionButton("Seguridad de Android", palette) {
            startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
        })
        content.addView(label(
            "El bloqueo seguro del teléfono sigue siendo el de Android. KawaiiLock no lo reemplaza ni modifica tu PIN del sistema.",
            12f, palette.text, false
        ).apply {
            setPadding(dp(8), dp(16), dp(8), dp(4))
            gravity = Gravity.CENTER
        })
        scroll.addView(content)
        setContentView(scroll)
        handler.removeCallbacks(clockTick)
        clockTick.run()
        refreshStatus()
    }

    private fun card(p: Palette) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(16), dp(18), dp(16))
        background = rounded(p.surface, 22, p.accent, 1)
        elevation = dp(2).toFloat()
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(10)
            bottomMargin = dp(10)
        }
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        gravity = Gravity.CENTER
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun actionButton(value: String, p: Palette, action: () -> Unit) = Button(this).apply {
        text = value
        textSize = 14f
        isAllCaps = false
        setTextColor(p.text)
        background = rounded(p.surface, 18, p.accent, 2)
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(-1, dp(54)).apply {
            topMargin = dp(6)
            bottomMargin = dp(6)
        }
    }

    private fun rounded(color: Int, radius: Int, stroke: Int, width: Int) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(width), stroke)
        }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun isKawaiiAccessibilityEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val expected = ComponentName(this, KawaiiLockAccessibilityService::class.java).flattenToString()
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    private fun openAccessibilitySettings() {
        Toast.makeText(
            this,
            "Activa Kawaii Lock en Servicios instalados. Luego vuelve aquí.",
            Toast.LENGTH_LONG
        ).show()
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun refreshStatus() {
        if (!::statusView.isInitialized) return
        val adminStatus = if (policyManager.isAdminActive(adminComponent)) {
            "✓ Administrador activo: puede solicitar el bloqueo nativo."
        } else {
            "Administrador desactivado: el bloqueo manual no está habilitado."
        }
        val overlayStatus = if (isKawaiiAccessibilityEnabled()) {
            "✓ Pantalla Kawaii al encender: servicio de accesibilidad activo."
        } else {
            "⚠ Pantalla Kawaii al encender: falta activar el servicio de accesibilidad."
        }
        statusView.text = "$adminStatus\n\n$overlayStatus"
    }

    private fun requestAdmin() {
        if (policyManager.isAdminActive(adminComponent)) {
            refreshStatus()
            return
        }
        startActivity(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Permite a KawaiiLock solicitar el bloqueo inmediato del dispositivo. Es opcional y puedes revocarlo desde Ajustes."
            )
        })
    }

    private fun lockForTest() {
        if (!policyManager.isAdminActive(adminComponent)) {
            Toast.makeText(this, "Primero activa el permiso de administrador.", Toast.LENGTH_LONG).show()
            requestAdmin()
            return
        }
        try {
            policyManager.lockNow()
        } catch (_: SecurityException) {
            Toast.makeText(this, "Android no autorizó el bloqueo. Revisa el permiso de administrador.", Toast.LENGTH_LONG).show()
            refreshStatus()
        } catch (_: Exception) {
            Toast.makeText(this, "No se pudo solicitar el bloqueo del dispositivo.", Toast.LENGTH_LONG).show()
        }
    }

    private fun cycleTheme() {
        themeIndex = (themeIndex + 1) % palettes.size
        prefs.edit().putInt("theme_index", themeIndex).apply()
        buildScreen()
    }

    private fun showUnlockTypeSettings() {
        AlertDialog.Builder(this)
            .setTitle("Tipo de desbloqueo")
            .setItems(arrayOf("Deslizar", "PIN de KawaiiLock")) { _, which ->
                if (which == 0) {
                    prefs.edit().putString("unlock_mode", "swipe").remove("pin_hash").remove("pin_salt").apply()
                    Toast.makeText(this, "Desbloqueo por deslizamiento aplicado.", Toast.LENGTH_SHORT).show()
                    buildScreen()
                } else {
                    configurePin()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun configurePin() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val input = EditText(this).apply {
            hint = "Nuevo PIN (4 a 8 dígitos)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        val confirmation = EditText(this).apply {
            hint = "Repite el PIN"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        panel.addView(input)
        panel.addView(confirmation)
        AlertDialog.Builder(this)
            .setTitle("PIN de KawaiiLock")
            .setMessage("Protege la entrada a esta aplicación. No sustituye ni cambia el PIN seguro de Android.")
            .setView(panel)
            .setPositiveButton("Guardar", null)
            .setNegativeButton("Cancelar", null)
            .create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val pin = input.text.toString()
                        if (pin.length !in 4..8 || pin.any { !it.isDigit() }) {
                            input.error = "Usa entre 4 y 8 números."
                            return@setOnClickListener
                        }
                        if (pin != confirmation.text.toString()) {
                            confirmation.error = "Los PIN no coinciden."
                            return@setOnClickListener
                        }
                        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
                        prefs.edit()
                            .putString("pin_salt", salt.joinToString("") { b -> "%02x".format(b) })
                            .putString("pin_hash", hashPin(pin, salt))
                            .putString("unlock_mode", "pin")
                            .putBoolean("setup_completed", true)
                            .apply()
                        Toast.makeText(this, "PIN guardado y aplicado como método de entrada.", Toast.LENGTH_SHORT).show()
                        dialog.dismiss()
                        buildLockScreen()
                    }
                }
                dialog.show()
            }
    }

    private fun removePin() {
        AlertDialog.Builder(this)
            .setTitle("Quitar PIN")
            .setMessage("La aplicación dejará de pedir su PIN al abrirse. El bloqueo seguro de Android no se modifica.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Quitar") { _, _ ->
                prefs.edit().remove("pin_hash").remove("pin_salt").putString("unlock_mode", "swipe").apply()
                Toast.makeText(this, "PIN de KawaiiLock eliminado.", Toast.LENGTH_SHORT).show()
                buildScreen()
            }
            .show()
    }

    private fun showLockPreview() {
        val p = palettes[themeIndex]
        val preview = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(30), dp(24), dp(30))
            setBackgroundColor(p.background)
        }
        preview.addView(label("🐻", 72f, p.text, false))
        preview.addView(label("Kawaii Lock", 25f, p.text, true))
        preview.addView(label(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()), 58f, p.text, true))
        preview.addView(label(
            SimpleDateFormat("EEEE, d 'de' MMMM", Locale("es", "CL")).format(Date()),
            16f, p.text, false
        ))
        preview.addView(label("Tu día, a tu ritmo ✨", 15f, p.accent, true).apply {
            setPadding(0, dp(18), 0, dp(12))
        })
        preview.addView(actionButton("Volver a KawaiiLock", p) { })
        AlertDialog.Builder(this)
            .setView(preview)
            .setPositiveButton("Cerrar", null)
            .show()
    }

    private fun showPinGate(onUnlocked: () -> Unit) {
        val input = EditText(this).apply {
            hint = "Introduce tu PIN"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("🐻 KawaiiLock")
            .setMessage("Desliza completado. Introduce tu PIN para continuar.")
            .setView(input)
            .setCancelable(false)
            .setPositiveButton("Desbloquear", null)
            .setNegativeButton("Cancelar") { _, _ -> buildLockScreen() }
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val saltHex = prefs.getString("pin_salt", "") ?: ""
                val salt = hexToBytes(saltHex)
                if (salt.isNotEmpty() && hashPin(input.text.toString(), salt) == prefs.getString("pin_hash", null)) {
                    dialog.dismiss()
                    onUnlocked()
                } else {
                    input.error = "PIN incorrecto"
                }
            }
        }
        dialog.show()
    }

    private fun hashPin(pin: String, salt: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        return digest.digest(pin.toByteArray(Charsets.UTF_8)).joinToString("") { b -> "%02x".format(b) }
    }

    private fun hexToBytes(hex: String): ByteArray = try {
        if (hex.length % 2 != 0) ByteArray(0) else
            hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    } catch (_: Exception) {
        ByteArray(0)
    }
}
