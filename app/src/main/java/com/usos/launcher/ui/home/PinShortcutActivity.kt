package com.usos.launcher.ui.home

import android.app.Activity
import android.content.pm.LauncherApps
import android.os.Bundle
import android.widget.Toast
import com.usos.launcher.R

/**
 * Recibe «Añadir a pantalla de inicio» de los navegadores y otras apps (CONFIRM_PIN_SHORTCUT): acepta el acceso
 * directo, que queda fijado en Usos y aparece como una app más (búsqueda, inicio, dock). Sin interfaz propia.
 */
class PinShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val request = runCatching { getSystemService(LauncherApps::class.java).getPinItemRequest(intent) }.getOrNull()
        val shortcut = request?.shortcutInfo
        if (request != null && request.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT &&
            request.isValid && shortcut != null && runCatching { request.accept() }.getOrDefault(false)
        ) {
            val label = (shortcut.shortLabel ?: shortcut.longLabel ?: "").toString()
            Toast.makeText(this, getString(R.string.notice_shortcut_added, label.uppercase()), Toast.LENGTH_SHORT).show()
        }
        finish()
    }
}
