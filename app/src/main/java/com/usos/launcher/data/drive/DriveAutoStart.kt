package com.usos.launcher.data.drive

/**
 * Cuándo abrir solo el modo conducción al conectarse al Bluetooth del coche. Puro (el reloj lo pasa quien llama) y
 * solo en memoria.
 *
 * Regla: cada conexión abre el modo. Si el usuario lo cierra con SALIR mientras sigue conectado, no se vuelve a
 * abrir hasta la PRÓXIMA conexión de verdad: los cortes breves del Bluetooth (desconectar y reconectar en menos de
 * [reconnectGraceMs]) y los avisos de conexión repetidos sin desconexión en medio no cuentan como conexión nueva.
 */
class DriveAutoStart(private val reconnectGraceMs: Long = RECONNECT_GRACE_MS) {
    /** El usuario cerró el modo con el coche aún conectado. */
    private var dismissedWhileConnected = false
    /** Última desconexión desde que se abrió el modo; null = no ha habido ninguna. */
    private var lastDisconnectAt: Long? = null

    /** Se ha conectado el coche en [nowMs]. Devuelve true si hay que abrir el modo conducción. */
    fun onConnected(nowMs: Long): Boolean {
        val disconnectedAt = lastDisconnectAt
        if (dismissedWhileConnected) {
            // Aviso repetido sin desconexión, o corte breve: sigue siendo la misma conexión que el usuario cerró.
            if (disconnectedAt == null || nowMs - disconnectedAt < reconnectGraceMs) return false
        }
        dismissedWhileConnected = false
        lastDisconnectAt = null
        return true
    }

    /** Se ha desconectado el coche en [nowMs]. */
    fun onDisconnected(nowMs: Long) {
        lastDisconnectAt = nowMs
    }

    /** El usuario ha salido del modo; [carConnected] = el coche seguía conectado. */
    fun onUserExit(carConnected: Boolean) {
        dismissedWhileConnected = carConnected
    }

    companion object {
        /** Un corte más corto que esto (2 minutos) es la misma conexión. */
        const val RECONNECT_GRACE_MS = 2 * 60 * 1000L
    }
}
