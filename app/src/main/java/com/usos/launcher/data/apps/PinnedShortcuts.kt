package com.usos.launcher.data.apps

import java.util.Base64

/**
 * Accesos directos fijados en el launcher (web apps que el navegador no instala como WebAPK, «Añadir a pantalla de
 * inicio»...). Cada uno se trata como una app más con un paquete virtual que guarda, codificados, el paquete real y
 * el id del acceso directo. Puro: se puede probar sin Android.
 */
object PinnedShortcuts {
    /** Prefijo de los paquetes virtuales; no choca con paquetes reales ni con `usos.tile.` de las piezas propias. */
    const val PACKAGE_PREFIX = "usos.pin."

    /** Separador entre paquete e id dentro de la parte codificada (no puede aparecer en un nombre de paquete). */
    private const val SEPARATOR = '\n'

    // Base64 URL sin relleno: solo letras, dígitos, «-» y «_», así la clave no lleva «/» ni saltos de línea
    // (las claves de configuración usan «/» y el dock separa por líneas).
    private val encoder = Base64.getUrlEncoder().withoutPadding()
    private val decoder = Base64.getUrlDecoder()

    /** Paquete virtual del acceso directo [shortcutId] publicado por [sourcePackage]. */
    fun virtualPackage(sourcePackage: String, shortcutId: String): String =
        PACKAGE_PREFIX + encoder.encodeToString("$sourcePackage$SEPARATOR$shortcutId".toByteArray(Charsets.UTF_8))

    fun isPinned(packageName: String): Boolean = packageName.startsWith(PACKAGE_PREFIX)

    /** (paquete real, id del acceso directo) o null si [packageName] no es un paquete virtual válido. */
    fun decode(packageName: String): Pair<String, String>? {
        if (!isPinned(packageName)) return null
        val decoded = runCatching { String(decoder.decode(packageName.removePrefix(PACKAGE_PREFIX)), Charsets.UTF_8) }.getOrNull()
            ?: return null
        val separatorIndex = decoded.indexOf(SEPARATOR)
        if (separatorIndex <= 0 || separatorIndex == decoded.lastIndex) return null
        return decoded.substring(0, separatorIndex) to decoded.substring(separatorIndex + 1)
    }
}
