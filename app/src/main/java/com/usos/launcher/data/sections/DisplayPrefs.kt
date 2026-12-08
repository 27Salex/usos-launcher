package com.usos.launcher.data.sections

import androidx.annotation.StringRes
import com.usos.launcher.R

enum class ClockType(@StringRes val labelRes: Int) {
    DOTS(R.string.clock_type_dots), DIGITAL(R.string.clock_type_digital), MONO(R.string.clock_type_mono), ANALOG(R.string.clock_type_analog),
    /** Hora enorme a todo el ancho y minutos pequeños al lado (1.1.10). */
    POSTER(R.string.clock_type_poster),
    /** Hora sobre una fila de 24 puntos con las horas ya pasadas del día (1.1.10). */
    DAYBAR(R.string.clock_type_daybar);

    companion object {
        fun fromName(name: String?): ClockType = entries.firstOrNull { it.name == name } ?: DOTS
    }
}

data class ClockPrefs(
    val type: ClockType = ClockType.DOTS,
    val seconds: Boolean = false,
    val animated: Boolean = true,
)

data class WeatherPrefs(
    val on: Boolean = false,
    val fahrenheit: Boolean = false,
    val icon: Boolean = true,
    val text: Boolean = true,
    val minMax: Boolean = false,
    /** true = ubicacion aproximada del dispositivo; false = ciudad elegida. */
    val auto: Boolean = true,
    val cityName: String = "",
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val belowClock: Boolean = false,
    val accentColor: Boolean = false,
) {
    val hasCity: Boolean get() = cityName.isNotEmpty()
}

enum class IconMode(@StringRes val labelRes: Int) {
    NONE(R.string.icon_mode_none), MONO(R.string.icon_mode_mono), COLOR(R.string.icon_mode_color);

    companion object {
        fun fromName(name: String?): IconMode = entries.firstOrNull { it.name == name } ?: NONE
    }
}

/** Iconos de app en las piezas: modo global y si el código se muestra junto al icono. */
data class IconPrefs(val mode: IconMode = IconMode.NONE, val showCode: Boolean = true)

/** Mosaico: columnas globales, filas por sección y piezas de información (tamaño y ocultas). */
data class MosaicPrefs(
    val columns: Int = 3,
    val rows: Map<com.usos.launcher.domain.Section, Int> = emptyMap(),
    val infoSize: Map<com.usos.launcher.data.info.InfoKind, TileSize> = emptyMap(),
    val infoHidden: Set<com.usos.launcher.data.info.InfoKind> = emptySet(),
    /** Orden de las pestañas del inicio y secciones ocultas (Ajustes > Inicio > Secciones). */
    val sectionOrder: List<com.usos.launcher.domain.Section> = com.usos.launcher.domain.Section.home,
    val hiddenSections: Set<com.usos.launcher.domain.Section> = emptySet(),
    /** Inicio por pestañas (opcional, apagado: por defecto el acordeón de siempre). */
    val tabs: Boolean = false,
    /** Mini reproductor en piezas de apps de música de 2x1 o más (opcional, apagado). */
    val musicPlayer: Boolean = false,
    /** Pestañas por sección en el cajón de apps (búsqueda sin texto). */
    val drawerTabs: Boolean = false,
    /** Con Trabajo en pausa se ocultan todas sus apps, no solo las del perfil de trabajo (apagado). */
    val workHideAll: Boolean = false,
    /** Pausa de Trabajo propia del launcher (sin perfil de trabajo). */
    val workPaused: Boolean = false,
) {
    /** Pestañas visibles en orden; nunca vacía (si se ocultan todas se ve la primera). */
    val visibleSections: List<com.usos.launcher.domain.Section>
        get() = sectionOrder.filter { it !in hiddenSections }.ifEmpty { sectionOrder.take(1) }

    fun rowsFor(s: com.usos.launcher.domain.Section): Int = rows[s] ?: MosaicPacker.DEFAULT_ROWS
    fun infoSizeFor(k: com.usos.launcher.data.info.InfoKind): TileSize =
        infoSize[k] ?: com.usos.launcher.data.info.InfoPieces.defaultSize(k)
}

/**
 * Dock de apps fijas encima de BUSCAR. [apps] guarda la clave de cada hueco ("" = vacío); se conservan las que
 * quedan fuera al reducir [slots], así subir el número de huecos las recupera.
 */
data class DockPrefs(val on: Boolean = false, val slots: Int = DEFAULT_SLOTS, val apps: List<String> = emptyList()) {
    fun at(i: Int): String? = apps.getOrNull(i)?.takeIf { it.isNotEmpty() }

    /** Pone [key] en el hueco [i] (null = vaciarlo); la misma app no se repite en otro hueco. */
    fun with(i: Int, key: String?): List<String> {
        val l = MutableList(maxOf(apps.size, i + 1)) { apps.getOrNull(it).orEmpty() }
        if (key != null) l.indices.forEach { if (l[it] == key) l[it] = "" }
        l[i] = key.orEmpty()
        return l.dropLastWhile { it.isEmpty() }
    }

    companion object {
        const val MIN_SLOTS = 3
        const val MAX_SLOTS = 5
        const val DEFAULT_SLOTS = 4
        fun decode(raw: String?): List<String> = raw?.takeIf { it.isNotEmpty() }?.split('\n') ?: emptyList()
        fun encode(l: List<String>): String = l.joinToString("\n")
    }
}

/** Modo mesita (reloj horizontal a pantalla completa). Se abre solo a mano. */
enum class NightClock(@StringRes val labelRes: Int) {
    FLIP(R.string.night_clock_flip), DIGITAL(R.string.clock_type_digital), DOTS(R.string.clock_type_dots);

    companion object {
        fun fromName(name: String?): NightClock = entries.firstOrNull { it.name == name } ?: FLIP
    }
}

data class NightstandPrefs(
    val clock: NightClock = NightClock.FLIP,
    val calendar: Boolean = true,
    val seconds: Boolean = false,
    val dim: Boolean = true,
)

/** Codificación del orden y la ocultación de secciones (nombres del enum separados por comas). Pura. */
object SectionTabs {
    private val home = com.usos.launcher.domain.Section.home

    /** Orden guardado: nombres válidos sin repetir y, al final, las que falten en su orden por defecto. */
    fun decodeOrder(raw: String?): List<com.usos.launcher.domain.Section> {
        val saved = raw.orEmpty().split(',').mapNotNull { n -> home.firstOrNull { it.name == n.trim() } }.distinct()
        return saved + home.filter { it !in saved }
    }

    fun decodeHidden(raw: String?): Set<com.usos.launcher.domain.Section> =
        raw.orEmpty().split(',').mapNotNull { n -> home.firstOrNull { it.name == n.trim() } }.toSet()

    fun encode(list: Collection<com.usos.launcher.domain.Section>): String = list.joinToString(",") { it.name }

    /** Mueve [s] [delta] posiciones. */
    fun move(order: List<com.usos.launcher.domain.Section>, s: com.usos.launcher.domain.Section, delta: Int): List<com.usos.launcher.domain.Section> {
        val from = order.indexOf(s)
        if (from < 0) return order
        val to = (from + delta).coerceIn(0, order.lastIndex)
        return order.toMutableList().apply { removeAt(from); add(to, s) }
    }
}

/** Alineación horizontal del bloque del reloj (reloj, tiempo y fecha). */
enum class BlockAlign(@StringRes val labelRes: Int) {
    CENTER(R.string.look_align_center), START(R.string.look_align_start), END(R.string.look_align_end);

    companion object {
        fun fromName(name: String?): BlockAlign = entries.firstOrNull { it.name == name } ?: CENTER
    }
}

/** Reloj de texto: en una línea (como siempre) o en vertical (horas sobre minutos, más grande). */
enum class TextClockLayout(@StringRes val labelRes: Int) {
    ROW(R.string.look_text_clock_row), STACK(R.string.look_text_clock_stack);

    companion object {
        fun fromName(name: String?): TextClockLayout = entries.firstOrNull { it.name == name } ?: ROW
    }
}

/** Forma de la fecha del inicio: la de siempre, título (día grande + fecha) u hoja de calendario. */
enum class DateStyle(@StringRes val labelRes: Int) {
    CLASSIC(R.string.look_date_classic), TITLE(R.string.look_date_title), SHEET(R.string.look_date_sheet);

    companion object {
        fun fromName(name: String?): DateStyle = entries.firstOrNull { it.name == name } ?: CLASSIC
    }
}

/** Nombre de la app en las piezas: abajo a la izquierda (como siempre), centrado o sin nombre. */
enum class TileLabel(@StringRes val labelRes: Int) {
    BOTTOM(R.string.look_label_bottom), CENTER(R.string.look_label_center), NONE(R.string.look_label_none);

    companion object {
        fun fromName(name: String?): TileLabel = entries.firstOrNull { it.name == name } ?: BOTTOM
    }
}

/**
 * Opciones de diseño del inicio (Ajustes > Inicio > Diseño). Los valores por defecto son el inicio de siempre:
 * ninguna cambia lo que ya se ve hasta que se activa.
 */
data class HomeLook(
    val showClock: Boolean = true,
    val showDate: Boolean = true,
    val showWeek: Boolean = true,
    val clockAlign: BlockAlign = BlockAlign.CENTER,
    val textClock: TextClockLayout = TextClockLayout.ROW,
    val tileLabel: TileLabel = TileLabel.BOTTOM,
    /** Nombres de app tal cual (sin pasarlos a mayúsculas) en piezas y cajón. */
    val lowercase: Boolean = false,
    /** Cabecera de sección pequeña y sin contador. */
    val minimalHeaders: Boolean = false,
    /** Nombre de la sección abierta en el color de acento. */
    val accentOpen: Boolean = false,
    val dateStyle: DateStyle = DateStyle.CLASSIC,
    /** Minutos solo con el contorno (relojes Texto, Digital y Póster). */
    val clockOutline: Boolean = false,
) {
    fun appName(label: String): String = if (lowercase) label else label.uppercase()
}

/**
 * Pausa de Trabajo: el perfil de trabajo de Android en pausa o la pausa propia del launcher ([manual], para quien
 * no tiene perfil). Con la pausa propia, o con [hideAll] activo, se ocultan TODAS las apps de la sección Trabajo
 * (asignadas a mano o automáticamente); si no, solo las del perfil en pausa. Pura.
 */
object WorkPause {
    fun paused(profilePaused: Boolean, manual: Boolean): Boolean = profilePaused || manual

    /** La app no se muestra en inicio, cajón ni dock. */
    fun hides(isQuiet: Boolean, section: com.usos.launcher.domain.Section?, profilePaused: Boolean, manual: Boolean, hideAll: Boolean): Boolean {
        if (isQuiet) return true
        if (section != com.usos.launcher.domain.Section.WORK) return false
        return manual || (profilePaused && hideAll)
    }
}
