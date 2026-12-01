package com.usos.launcher.data.drive

import com.usos.launcher.data.tiles.MusicApps
import com.usos.launcher.domain.AppEntry

/**
 * Lógica pura del modo conducción: qué apps van en los botones grandes. Se guardan como claves de configuración
 * (`paquete/serial`) separadas por saltos de línea; "" = botón vacío. Sin nada guardado se usan las de por defecto.
 */
object DriveLogic {
    /** Número de botones grandes (rejilla 2 x 2). */
    const val SLOT_COUNT = 4

    /** Apps de navegación por preferencia: la primera instalada va en el primer botón. */
    val navigationPackages = listOf("com.waze", "com.google.android.apps.maps", "net.osmand", "com.here.app.maps")

    /** Apps de mensajería por preferencia (último botón). */
    val messagingPackages = listOf("com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "org.thoughtcrime.securesms")

    private const val SEPARATOR = "\n"

    /**
     * Botones por defecto: navegación, música, teléfono ([dialerPackage], la app que abre ACTION_DIAL) y mensajería,
     * cada uno la primera app instalada del perfil principal de su lista; "" si no hay ninguna.
     */
    fun defaultSlots(mainProfileApps: List<AppEntry>, dialerPackage: String?): List<String> {
        val byPackage = mainProfileApps.associateBy { it.packageName }
        fun firstInstalled(packages: Iterable<String>): String =
            packages.firstNotNullOfOrNull { byPackage[it] }?.key.orEmpty()
        return listOf(
            firstInstalled(navigationPackages),
            firstInstalled(MusicApps.packages),
            firstInstalled(listOfNotNull(dialerPackage)),
            firstInstalled(messagingPackages),
        )
    }

    fun encode(slots: List<String>): String = slots.joinToString(SEPARATOR)

    /** Botones guardados, siempre [SLOT_COUNT] (rellena con vacíos o recorta). */
    fun decode(raw: String): List<String> =
        raw.split(SEPARATOR).let { saved -> List(SLOT_COUNT) { index -> saved.getOrNull(index).orEmpty() } }

    /** Botones a mostrar: los guardados ([saved] null = nunca se han cambiado) o los de por defecto. */
    fun resolve(saved: String?, defaults: List<String>): List<String> =
        if (saved == null) decode(encode(defaults)) else decode(saved)

    /** Cambia el botón [index] por [key] ("" = vaciar) partiendo de lo que se ve ahora. */
    fun replace(current: List<String>, index: Int, key: String): List<String> =
        current.mapIndexed { slotIndex, slotKey -> if (slotIndex == index) key else slotKey }
}
