package com.usos.launcher.ui.settings

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.usos.launcher.R
import com.usos.launcher.UsosApp
import com.usos.launcher.ui.theme.LocalAccent
import com.usos.launcher.ui.theme.UsosColors
import com.usos.launcher.ui.theme.UsosPill
import com.usos.launcher.ui.theme.UsosRow
import com.usos.launcher.ui.theme.UsosSwitch
import com.usos.launcher.ui.theme.UsosText
import com.usos.launcher.ui.theme.UsosType
import kotlinx.coroutines.launch

/** Dispositivo emparejado tal como se lista en Ajustes. */
private data class PairedDevice(val address: String, val name: String, val connected: Boolean)

/** Perfiles que usan los equipos de coche (audio y manos libres) para saber cuáles están conectados ahora. */
private val CAR_PROFILES = listOf(BluetoothProfile.A2DP, BluetoothProfile.HEADSET)

/**
 * Elegir el Bluetooth del coche que abre solo el modo conducción: lista de dispositivos emparejados (los conectados
 * ahora, primero y marcados, para configurarlo estando en el coche) con un interruptor cada uno. Pide
 * BLUETOOTH_CONNECT la primera vez.
 */
@Composable
internal fun DriveBluetoothSettings() {
    val context = LocalContext.current
    val store = (context.applicationContext as UsosApp).container.settingsStore
    val chosen by store.driveBluetooth.collectAsStateWithLifecycle(emptySet())
    val scope = rememberCoroutineScope()
    var granted by remember { mutableStateOf(hasBluetoothPermission(context)) }
    // Se vuelve a leer al volver a la pantalla (por si se ha emparejado o conectado algo).
    var refresh by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) { granted = hasBluetoothPermission(context); refresh++ }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> granted = ok; refresh++ }
    val connected = rememberConnectedAddresses(granted, refresh)
    val devices = remember(granted, refresh, connected) { if (granted) pairedDevices(context, connected) else emptyList() }

    SubHeading(stringResource(R.string.drive_bt_title), top = 8.dp)
    UsosText(stringResource(R.string.drive_bt_hint), UsosType.Label, UsosColors.TextSecondary, maxLines = 6)
    Spacer(Modifier.height(8.dp))
    when {
        !granted -> UsosPill(stringResource(R.string.drive_bt_permission), filled = false, modifier = Modifier.fillMaxWidth(), onClick = {
            permission.launch(Manifest.permission.BLUETOOTH_CONNECT)
        })
        devices.isEmpty() -> UsosText(stringResource(R.string.drive_bt_none), UsosType.Label, UsosColors.TextSecondary, maxLines = 2)
        else -> Column {
            val connectedLabel = stringResource(R.string.drive_bt_connected)
            devices.forEach { device ->
                val label = if (device.connected) "${device.name} · $connectedLabel" else device.name
                UsosRow(label) {
                    UsosSwitch(device.address in chosen, onChange = { on ->
                        scope.launch { store.setDriveBluetooth(if (on) chosen + device.address else chosen - device.address) }
                    })
                }
            }
        }
    }
    if (granted && chosen.isNotEmpty()) {
        Spacer(Modifier.height(4.dp))
        UsosText(stringResource(R.string.drive_bt_active, chosen.size), UsosType.Label, LocalAccent.current)
    }
    Spacer(Modifier.height(16.dp))
}

private fun hasBluetoothPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

/** Emparejados, conectados primero y luego por nombre. Vacío si el Bluetooth está apagado. */
@SuppressLint("MissingPermission") // solo se llama con el permiso concedido
private fun pairedDevices(context: Context, connected: Set<String>): List<PairedDevice> = runCatching {
    val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return emptyList()
    adapter.bondedDevices.orEmpty().map { device ->
        PairedDevice(device.address, device.name?.takeIf { it.isNotBlank() } ?: device.address, device.address in connected)
    }.sortedWith(compareBy({ !it.connected }, { it.name.lowercase() }))
}.getOrDefault(emptyList())

/** Direcciones conectadas ahora por audio o manos libres (los proxies de perfil responden de forma asíncrona). */
@SuppressLint("MissingPermission")
@Composable
private fun rememberConnectedAddresses(granted: Boolean, refresh: Int): Set<String> {
    val context = LocalContext.current
    var connected by remember { mutableStateOf(emptySet<String>()) }
    DisposableEffect(granted, refresh) {
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        val proxies = mutableListOf<Pair<Int, BluetoothProfile>>()
        if (granted && adapter != null) {
            val listener = object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                    proxies += profile to proxy
                    val addresses = runCatching { proxy.connectedDevices.map { it.address } }.getOrDefault(emptyList())
                    connected = connected + addresses
                }
                override fun onServiceDisconnected(profile: Int) {}
            }
            CAR_PROFILES.forEach { profile -> runCatching { adapter.getProfileProxy(context, listener, profile) } }
        }
        onDispose { proxies.forEach { (profile, proxy) -> runCatching { adapter?.closeProfileProxy(profile, proxy) } } }
    }
    return connected
}
