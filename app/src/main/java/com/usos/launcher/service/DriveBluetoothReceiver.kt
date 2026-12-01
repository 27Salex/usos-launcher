package com.usos.launcher.service

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.usos.launcher.UsosApp
import com.usos.launcher.ui.home.DriveActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Conexión y desconexión Bluetooth (ACL; exentas de la restricción de broadcasts implícitos, necesitan
 * BLUETOOTH_CONNECT). Si el dispositivo es uno de los elegidos en Ajustes (`drive_bt_devices`): al conectarse abre el
 * modo conducción según `DriveAutoStart`; al desconectarse el último, lo cierra. El launcher predeterminado puede
 * abrir actividades desde segundo plano.
 */
class DriveBluetoothReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java) ?: return
        val container = (context.applicationContext as UsosApp).container
        val pending = goAsync()
        scope.launch {
            try {
                val chosen = container.settingsStore.driveBluetooth.first()
                if (device.address !in chosen) return@launch
                val now = System.currentTimeMillis()
                when (intent.action) {
                    BluetoothDevice.ACTION_ACL_CONNECTED -> {
                        container.connectedCars += device.address
                        if (container.driveAutoStart.onConnected(now)) {
                            // Si el sistema no deja abrirlo desde segundo plano, el próximo inicio lo abre igualmente.
                            container.driveActive.value = true
                            DriveActivity.open(context.applicationContext)
                        }
                    }
                    BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                        container.connectedCars -= device.address
                        if (container.connectedCars.isEmpty()) {
                            container.driveAutoStart.onDisconnected(now)
                            // Fuera del coche: se cierra el modo (DriveActivity observa este valor).
                            container.driveActive.value = false
                        }
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
