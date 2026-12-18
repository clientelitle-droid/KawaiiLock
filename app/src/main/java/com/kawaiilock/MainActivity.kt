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
        buildScreen()
        handler.post(clockTick)
        if (prefs.contains("pin_hash")) showPinGate()
    }

    override fun onResume() {
        super.onResume()
        if (::statusView.isInitialized) refreshStatus()
    }

    override fun onDestroy() {
        handler.removeCallbacks(clockTick)
        super.onDestroy()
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

        content.addView(label("KAWAII LOCK", 13f, palette.accent, true).apply { letterSpacing = 0.18f })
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

        content.addView(actionButton("🔒  Bloquear teléfono ahora", palette) { lockForTest() })
        content.addView(actionButton("Activar permiso de bloqueo", palette) { requestAdmin() })
        content.addView(actionButton("Configurar PIN de KawaiiLock", palette) { configurePin() })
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

    private fun refreshStatus() {
        if (!::statusView.isInitialized) return
        statusView.text = if (policyManager.isAdminActive(adminComponent)) {
            "✓ Permiso de administrador activo. El botón de bloqueo usa la pantalla segura de Android."
        } else {
            "Permiso de administrador desactivado. Puedes activarlo para probar el bloqueo nativo."
        }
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
        policyManager.lockNow()
    }

    private fun cycleTheme() {
        themeIndex = (themeIndex + 1) % palettes.size
        prefs.edit().putInt("theme_index", themeIndex).apply()
        buildScreen()
    }

    private fun configurePin() {
        val input = EditText(this).apply {
            hint = "PIN de 4 a 8 dígitos"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        AlertDialog.Builder(this)
            .setTitle("PIN de KawaiiLock")
            .setMessage("Este PIN protege la entrada a KawaiiLock, no sustituye el PIN seguro de Android.")
            .setView(input)
            .setPositiveButton("Guardar") { _, _ ->
                val pin = input.text.toString()
                if (pin.length !in 4..8 || pin.any { !it.isDigit() }) {
                    Toast.makeText(this, "Usa entre 4 y 8 números.", Toast.LENGTH_LONG).show()
                } else {
                    val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
                    prefs.edit()
                        .putString("pin_salt", salt.joinToString("") { b -> "%02x".format(b) })
                        .putString("pin_hash", hashPin(pin, salt))
                        .apply()
                    Toast.makeText(this, "PIN de la aplicación guardado.", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun showPinGate() {
        val input = EditText(this).apply {
            hint = "Introduce tu PIN"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("🐻 KawaiiLock")
            .setMessage("Desbloquea la aplicación")
            .setView(input)
            .setCancelable(false)
            .setPositiveButton("Entrar", null)
            .setNegativeButton("Salir") { _, _ -> finish() }
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val saltHex = prefs.getString("pin_salt", "") ?: ""
                val salt = hexToBytes(saltHex)
                if (salt.isNotEmpty() && hashPin(input.text.toString(), salt) == prefs.getString("pin_hash", null)) {
                    dialog.dismiss()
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
