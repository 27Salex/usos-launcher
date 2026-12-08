package com.usos.launcher.ui.theme

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal

/**
 * Confirmación con el bloqueo del dispositivo (huella, cara o PIN/patrón/contraseña) usando el BiometricPrompt del
 * sistema (API 30+ admite biometría + credencial juntas; sin AndroidX ni FragmentActivity). Sin bloqueo de pantalla
 * configurado no se puede confirmar nada: [available] es false y [confirm] llama a onError(NO_LOCK).
 */
object DeviceAuth {
    private const val AUTHENTICATORS = Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL

    enum class Failure { NO_LOCK, CANCELLED, FAILED }

    fun available(context: Context): Boolean =
        context.getSystemService(BiometricManager::class.java)?.canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS

    fun confirm(context: Context, title: String, subtitle: String, onSuccess: () -> Unit, onError: (Failure) -> Unit) {
        if (!available(context)) { onError(Failure.NO_LOCK); return }
        val prompt = runCatching {
            BiometricPrompt.Builder(context)
                .setTitle(title)
                .setSubtitle(subtitle)
                .setAllowedAuthenticators(AUTHENTICATORS)
                .setConfirmationRequired(true)
                .build()
        }.getOrElse { onError(Failure.FAILED); return }
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                onError(
                    when (errorCode) {
                        BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED, BiometricPrompt.BIOMETRIC_ERROR_CANCELED -> Failure.CANCELLED
                        BiometricPrompt.BIOMETRIC_ERROR_NO_DEVICE_CREDENTIAL -> Failure.NO_LOCK
                        else -> Failure.FAILED
                    },
                )
            }
        }
        runCatching { prompt.authenticate(CancellationSignal(), context.mainExecutor, callback) }
            .onFailure { onError(Failure.FAILED) }
    }
}
