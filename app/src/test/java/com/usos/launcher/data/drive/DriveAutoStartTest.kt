package com.usos.launcher.data.drive

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveAutoStartTest {
    private val grace = 1000L
    private val start = 10_000L
    private val brief = grace / 2
    private val long = grace * 3

    @Test fun everyConnectionOpensTheMode() {
        val autoStart = DriveAutoStart(grace)
        assertTrue(autoStart.onConnected(start))
        autoStart.onDisconnected(start + long)
        assertTrue(autoStart.onConnected(start + 2 * long))
    }

    @Test fun exitWhileConnectedIsRespectedUntilTheNextRealConnection() {
        val autoStart = DriveAutoStart(grace)
        assertTrue(autoStart.onConnected(start))
        autoStart.onUserExit(carConnected = true)
        assertFalse(autoStart.onConnected(start + brief)) // aviso repetido, sin desconexión
        autoStart.onDisconnected(start + long)
        assertFalse(autoStart.onConnected(start + long + brief)) // corte breve
        autoStart.onDisconnected(start + 2 * long)
        assertTrue(autoStart.onConnected(start + 2 * long + long)) // conexión nueva de verdad
    }

    @Test fun exitAfterDisconnectingDoesNotBlockTheNextConnection() {
        val autoStart = DriveAutoStart(grace)
        assertTrue(autoStart.onConnected(start))
        autoStart.onDisconnected(start + long)
        autoStart.onUserExit(carConnected = false)
        assertTrue(autoStart.onConnected(start + long + brief))
    }
}
