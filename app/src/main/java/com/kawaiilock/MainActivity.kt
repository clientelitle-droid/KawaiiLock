package com.kawaiilock

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var policyManager: DevicePolicyManager
    private lateinit var adminComponent: ComponentName
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        policyManager = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        adminComponent = ComponentName(this, KawaiiDeviceAdminReceiver::class.java)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 48, 32, 32)
        }
        status = TextView(this).apply {
            textSize = 18f
            text = "🐻 Kawaii Lock\n\nBloqueo de prueba mediante el permiso opcional de administrador del dispositivo."
        }
        layout.addView(status)
        layout.addView(actionButton("Activar permiso de bloqueo") { requestAdmin() })
        layout.addView(actionButton("Probar bloqueo del teléfono") { lockForTest() })
        layout.addView(actionButton("Configurar bloqueo seguro de Android") {
            startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
        })
        setContentView(layout)
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) refreshStatus()
    }

    private fun actionButton(label: String, action: () -> Unit) =
        Button(this).apply { text = label; setOnClickListener { action() } }

    private fun requestAdmin() {
        if (policyManager.isAdminActive(adminComponent)) {
            refreshStatus()
            return
        }
        startActivity(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Permite probar el bloqueo inmediato. La activación es opcional y se confirma en Android."
            )
        })
    }

    private fun lockForTest() {
        if (!policyManager.isAdminActive(adminComponent)) {
            status.text = "Primero activa el permiso opcional de administrador."
            return
        }
        policyManager.lockNow()
    }

    private fun refreshStatus() {
        status.text = if (policyManager.isAdminActive(adminComponent)) {
            "🐻 Kawaii Lock\n\nPermiso de bloqueo activado. Puedes probar el bloqueo del sistema."
        } else {
            "🐻 Kawaii Lock\n\nPermiso de bloqueo no activado. Actívalo solo si quieres probar esta función."
        }
    }
}
