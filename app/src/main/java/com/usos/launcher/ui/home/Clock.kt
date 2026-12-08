package com.usos.launcher.ui.home

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import com.usos.launcher.data.sections.DateStyle
import com.usos.launcher.ui.theme.LocalOnAccent
import com.usos.launcher.ui.theme.themed
import androidx.compose.ui.res.stringResource
import com.usos.launcher.R
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.layout
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.usos.launcher.ui.theme.UsosColors
import com.usos.launcher.ui.theme.UsosText
import com.usos.launcher.ui.theme.UsosType
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.usos.launcher.data.sections.ClockPrefs
import com.usos.launcher.data.sections.ClockType
import com.usos.launcher.data.sections.WeatherPrefs
import com.usos.launcher.data.weather.Weather
import com.usos.launcher.data.weather.WeatherIconKind
import com.usos.launcher.data.weather.WeatherIcons
import com.usos.launcher.data.weather.WeatherNow
import com.usos.launcher.ui.theme.JetBrainsMono
import com.usos.launcher.ui.theme.LocalAccent
import com.usos.launcher.ui.theme.LocalAnimationsEnabled
import com.usos.launcher.ui.theme.SpaceGrotesk
import com.usos.launcher.ui.theme.tap
import com.usos.launcher.ui.theme.usosTween
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import java.time.LocalDate
import java.time.LocalDateTime

/** Hora actual, actualizada en cada cambio de minuto, de hora o de zona, y al volver a primer plano. */
@Composable
fun rememberNow(): State<LocalDateTime> {
    val context = LocalContext.current
    val now = remember { mutableStateOf(LocalDateTime.now()) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                now.value = LocalDateTime.now()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        now.value = LocalDateTime.now()
        onDispose { context.unregisterReceiver(receiver) }
    }
    LifecycleResumeEffect(Unit) {
        now.value = LocalDateTime.now()
        onPauseOrDispose { }
    }
    return now
}

/** Segundo actual, actualizado cada segundo solo mientras la pantalla está en primer plano y [enabled]. */
@Composable
private fun rememberSecondTick(enabled: Boolean): State<Long> {
    val tick = remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(enabled, lifecycle) {
        if (!enabled) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val ms = System.currentTimeMillis()
                tick.longValue = ms / 1000
                delay(1000 - ms % 1000 + 5)
            }
        }
    }
    return tick
}

/**
 * Reloj (según [ClockPrefs]), tiempo y fecha. Solo este bloque se recompone cada segundo, y solo si hace falta
 * (segundos visibles o animación del separador).
 */
@Composable
fun ClockBlock(
    now: LocalDateTime,
    clock: ClockPrefs,
    weatherPrefs: WeatherPrefs,
    weather: WeatherNow?,
    onWeather: () -> Unit,
    onClock: (() -> Unit)? = null,
    onLongClock: (() -> Unit)? = null,
    look: com.usos.launcher.data.sections.HomeLook = com.usos.launcher.data.sections.HomeLook(),
) {
    val animated = clock.animated && LocalAnimationsEnabled.current
    val breathes = animated && (clock.type == ClockType.DOTS || clock.type == ClockType.DIGITAL || clock.type == ClockType.DAYBAR)
    val needsTick = clock.seconds || breathes
    val tick = rememberSecondTick(needsTick)
    val time = if (needsTick) { tick.value; LocalDateTime.now() } else now
    val sep: State<Float>? = if (breathes) {
        animateFloatAsState(if (time.second % 2 == 0) 1f else 0.4f, usosTween(true), label = "sep")
    } else null

    val shown = weather?.takeIf { weatherPrefs.on && Weather.isVisible(it.fetchedAt, System.currentTimeMillis()) }
    val weatherColor = if (weatherPrefs.accentColor) LocalAccent.current else UsosColors.Text

    val align = when (look.clockAlign) {
        com.usos.launcher.data.sections.BlockAlign.CENTER -> Alignment.CenterHorizontally
        com.usos.launcher.data.sections.BlockAlign.START -> Alignment.Start
        com.usos.launcher.data.sections.BlockAlign.END -> Alignment.End
    }
    val rowArrangement = when (look.clockAlign) {
        com.usos.launcher.data.sections.BlockAlign.CENTER -> Arrangement.Center
        com.usos.launcher.data.sections.BlockAlign.START -> Arrangement.Start
        com.usos.launcher.data.sections.BlockAlign.END -> Arrangement.End
    }
    val clockModifier = if (onClock != null || onLongClock != null) Modifier.tap(onLongClick = onLongClock) { onClock?.invoke() } else Modifier
    if (look.showClock && clock.type == ClockType.MONO &&
        look.textClock == com.usos.launcher.data.sections.TextClockLayout.STACK &&
        look.clockAlign != com.usos.launcher.data.sections.BlockAlign.CENTER
    ) {
        SideStackClock(
            time, now.toLocalDate(), clock.seconds, look.showDate, look.dateStyle, look.clockOutline,
            mirrored = look.clockAlign == com.usos.launcher.data.sections.BlockAlign.END,
            clockModifier = clockModifier,
        ) { if (shown != null) WeatherLabel(shown, weatherPrefs, weatherColor, onWeather) }
        return
    }
    val outline = look.clockOutline
    val weatherBelow = shown != null && weatherPrefs.belowClock && look.showClock
    Column(Modifier.fillMaxWidth(), horizontalAlignment = align) {
        if (look.showClock) Column(clockModifier, horizontalAlignment = align) {
        when (clock.type) {
            ClockType.DOTS -> {
                DotText("%02d:%02d".format(time.hour, time.minute), 1f, animated, sep)
                if (clock.seconds) {
                    Spacer(Modifier.height(10.dp))
                    DotText("%02d".format(time.second), 0.5f, false, null)
                }
            }
            ClockType.DIGITAL -> DigitalClock(time, clock.seconds, sep, outline)
            ClockType.MONO -> if (look.textClock == com.usos.launcher.data.sections.TextClockLayout.STACK) {
                // Vertical: horas sobre minutos (y segundos, más pequeños), en mono grande.
                Column(horizontalAlignment = align) {
                    UsosText("%02d".format(time.hour), MonoStackStyle, UsosColors.Text)
                    ClockText(listOf("%02d".format(time.minute) to outline), MonoStackStyle, UsosColors.Text)
                    if (clock.seconds) UsosText("%02d".format(time.second), MonoClockStyle, UsosColors.TextSecondary)
                }
            } else ClockText(
                listOfNotNull(
                    "%02d:".format(time.hour) to false,
                    "%02d".format(time.minute) to outline,
                    if (clock.seconds) ":%02d".format(time.second) to false else null,
                ),
                MonoClockStyle, UsosColors.Text,
            )
            ClockType.ANALOG -> AnalogClock(time, clock.seconds)
            ClockType.POSTER -> PosterClock(time, clock.seconds, outline, rowArrangement)
            ClockType.DAYBAR -> DayBarClock(time, clock.seconds, align, animated, sep)
        }
        }
        if (weatherBelow) {
            Spacer(Modifier.height(8.dp))
            WeatherLabel(shown!!, weatherPrefs, weatherColor, onWeather)
        }
        val weatherInRow = shown != null && !weatherBelow
        if (look.showDate || weatherInRow) {
            if (look.showClock) Spacer(Modifier.height(if (weatherBelow) 7.dp else 15.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = rowArrangement) {
                if (look.showDate) DateBlock(now.toLocalDate(), look.dateStyle, align)
                if (weatherInRow) {
                    if (look.showDate) Spacer(Modifier.width(12.dp))
                    WeatherLabel(shown!!, weatherPrefs, weatherColor, onWeather, Modifier.weight(1f, fill = false))
                }
            }
        }
    }
}

private val DigitalStyle = TextStyle(
    fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold, fontSize = 72.sp, fontFeatureSettings = "tnum",
)
private val DigitalSecondsStyle = DigitalStyle.copy(fontSize = 28.sp)
private val MonoClockStyle = TextStyle(
    fontFamily = JetBrainsMono, fontWeight = FontWeight.Medium, fontSize = 18.sp, letterSpacing = 0.1.em,
)
private val MonoStackStyle = TextStyle(
    fontFamily = JetBrainsMono, fontWeight = FontWeight.Medium, fontSize = 56.sp, lineHeight = 58.sp, letterSpacing = 0.04.em,
)

/**
 * Cifras del reloj vertical a un lado: horas y minutos en un solo texto de dos líneas con el interlineado
 * apretado a la altura de las cifras (las dos líneas se leen como un bloque).
 */
private val SideDigitsStyle = TextStyle(
    fontFamily = JetBrainsMono, fontWeight = FontWeight.Medium, fontSize = 80.sp, lineHeight = 70.sp,
    letterSpacing = (-0.02).em, fontFeatureSettings = "tnum",
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
)
/** Día de la semana de la fecha TÍTULO: un escalón por encima de la fecha clásica, sin competir con el reloj. */
private val TitleWeekdayStyle = TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 26.sp)
private val SideSecondsStyle = TextStyle(
    fontFamily = JetBrainsMono, fontWeight = FontWeight.Medium, fontSize = 20.sp, fontFeatureSettings = "tnum",
)

/**
 * Reloj de texto vertical alineado a un lado: horas sobre minutos (a la altura del reloj de puntos por línea) y,
 * en el otro lado, la fecha y el tiempo centrados en vertical respecto al reloj.
 * La fecha va como título (CLASSIC y TITLE) o como hoja de calendario (SHEET). [mirrored] = reloj a la derecha.
 */
@Composable
private fun SideStackClock(
    time: LocalDateTime,
    date: LocalDate,
    seconds: Boolean,
    showDate: Boolean,
    dateStyle: DateStyle,
    outline: Boolean,
    mirrored: Boolean,
    clockModifier: Modifier,
    weather: @Composable () -> Unit,
) {
    val infoAlign = if (mirrored) Alignment.Start else Alignment.End
    val digits: @Composable (Modifier) -> Unit = { m ->
        ClockText(
            listOf("%02d\n".format(time.hour) to false, "%02d".format(time.minute) to outline),
            SideDigitsStyle.copy(textAlign = if (mirrored) TextAlign.End else TextAlign.Start),
            UsosColors.Text, m.then(clockModifier), maxLines = 2,
        )
    }
    val info: @Composable (Modifier) -> Unit = { m ->
        Column(m, horizontalAlignment = infoAlign) {
            if (seconds) UsosText("%02d".format(time.second), SideSecondsStyle, UsosColors.TextSecondary)
            if (showDate) {
                if (dateStyle == DateStyle.SHEET) DateSheet(date) else TitleDate(date, infoAlign)
            }
            weather()
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (mirrored) {
            info(Modifier.weight(1f))
            Spacer(Modifier.width(16.dp))
            digits(Modifier)
        } else {
            digits(Modifier)
            Spacer(Modifier.width(16.dp))
            info(Modifier.weight(1f))
        }
    }
}

/**
 * Texto del reloj por trozos: los marcados con `true` se dibujan solo con el contorno (minutos en contorno).
 * El grosor del trazo es proporcional al tamaño de la letra.
 */
@Composable
private fun ClockText(
    parts: List<Pair<String, Boolean>>,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
) {
    val stroke = with(LocalDensity.current) { maxOf(style.fontSize.toPx() * 0.03f, 1.5.dp.toPx()) }
    val text = buildAnnotatedString {
        parts.forEach { (t, outlined) ->
            if (outlined) withStyle(SpanStyle(drawStyle = Stroke(width = stroke))) { append(t) } else append(t)
        }
    }
    BasicText(text, modifier, style.themed().copy(color = color), maxLines = maxLines, overflow = TextOverflow.Visible)
}

/** Digital grande en Space Grotesk; el separador "respira" si hay [sep]. */
@Composable
private fun DigitalClock(time: LocalDateTime, seconds: Boolean, sep: State<Float>?, outline: Boolean = false) {
    Row(verticalAlignment = Alignment.Top) {
        UsosText("%02d".format(time.hour), DigitalStyle, UsosColors.Text, Modifier.alignByBaseline())
        UsosText(
            ":", DigitalStyle, UsosColors.Text,
            Modifier.alignByBaseline().graphicsLayer { alpha = sep?.value ?: 1f },
        )
        ClockText(listOf("%02d".format(time.minute) to outline), DigitalStyle, UsosColors.Text, Modifier.alignByBaseline())
        if (seconds) {
            UsosText(
                ":%02d".format(time.second), DigitalSecondsStyle, UsosColors.TextSecondary,
                Modifier.alignByBaseline().padding(start = 6.dp),
            )
        }
    }
}

/**
 * Póster: «HH:MM» en una línea, todo al mismo tamaño, calculado para ocupar casi todo el ancho; los dos puntos en
 * gris. Con segundos, la hora se reduce un poco y los segundos van al lado, pequeños.
 */
@Composable
private fun PosterClock(time: LocalDateTime, seconds: Boolean, outline: Boolean, arrangement: Arrangement.Horizontal) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        // toSp divide por la escala de fuente: el póster ocupa lo mismo con cualquier tamaño de letra del sistema.
        val size = with(density) { (maxWidth * if (seconds) 0.21f else 0.24f).toSp() }
        val style = PosterStyle.copy(fontSize = size, lineHeight = size * 0.9f)
        // Las cifras no bajan de la línea base: se descuenta el descendente para que la fecha quede a la misma
        // distancia que en los demás relojes (se dibuja igual; solo cambia el alto que ocupa).
        val cut = with(density) { (size * 0.16f).toPx() }.toInt()
        Row(
            Modifier.fillMaxWidth().layout { m, c ->
                val pl = m.measure(c)
                layout(pl.width, (pl.height - cut).coerceAtLeast(0)) { pl.place(0, 0) }
            },
            horizontalArrangement = arrangement,
        ) {
            UsosText("%02d".format(time.hour), style, UsosColors.Text, Modifier.alignByBaseline())
            UsosText(":", style, UsosColors.TextSecondary, Modifier.alignByBaseline())
            ClockText(listOf("%02d".format(time.minute) to outline), style, UsosColors.Text, Modifier.alignByBaseline())
            if (seconds) UsosText(
                "%02d".format(time.second), DigitalSecondsStyle, UsosColors.TextSecondary,
                Modifier.alignByBaseline().padding(start = 8.dp),
            )
        }
    }
}

/**
 * Barra del día: el reloj de puntos y, debajo, una fila de 24 puntos del mismo tamaño (uno por hora) a todo el
 * ancho, como la semana. Horas pasadas en blanco, la actual en acento, las que faltan en gris; marcas cada 6 h.
 */
@Composable
private fun DayBarClock(time: LocalDateTime, seconds: Boolean, align: Alignment.Horizontal, animated: Boolean, sep: State<Float>?) {
    val accent = LocalAccent.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = align) {
        DotText("%02d:%02d".format(time.hour, time.minute), 1f, animated, sep)
        if (seconds) {
            Spacer(Modifier.height(10.dp))
            DotText("%02d".format(time.second), 0.5f, false, null)
        }
        Spacer(Modifier.height(22.dp))
        Row(Modifier.fillMaxWidth()) {
            for (h in 0 until 24) {
                val c = when {
                    h < time.hour -> UsosColors.Text
                    h == time.hour -> accent
                    else -> UsosColors.BorderStrong
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(DotMatrix.DOT_DP.dp).background(c, CircleShape))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            for (h in 0 until 24) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (h % 6 == 0) UsosText(h.toString(), DayBarTickStyle, UsosColors.TextSecondary)
                }
            }
        }
    }
}

/** Fecha del inicio en la forma elegida ([DateStyle]). */
@Composable
private fun DateBlock(date: LocalDate, style: DateStyle, align: Alignment.Horizontal) {
    when (style) {
        DateStyle.CLASSIC -> DateLabel(date)
        DateStyle.TITLE -> TitleDate(date, align)
        DateStyle.SHEET -> DateSheet(date)
    }
}

/** Día de la semana un poco mayor y, debajo, la fecha en el estilo clásico («Martes / 8 DE DICIEMBRE»). */
@Composable
private fun TitleDate(date: LocalDate, align: Alignment.Horizontal) {
    val locale = LocalConfiguration.current.locales[0]
    val weekday = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, locale)
        .replaceFirstChar { it.titlecase(locale) }
    val month = date.month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, locale)
    Column(horizontalAlignment = align) {
        UsosText(weekday, TitleWeekdayStyle, UsosColors.Text)
        Spacer(Modifier.height(4.dp))
        UsosText(stringResource(R.string.clock_side_date, date.dayOfMonth, month).uppercase(locale), UsosType.Date, UsosColors.TextSecondary)
    }
}

/** Hoja de calendario compacta: franja del mes en acento, el día y el día de la semana abreviado. */
@Composable
private fun DateSheet(date: LocalDate) {
    val locale = LocalConfiguration.current.locales[0]
    val month = date.month.getDisplayName(java.time.format.TextStyle.SHORT_STANDALONE, locale).trimEnd('.').uppercase(locale)
    val weekday = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT_STANDALONE, locale).trimEnd('.').uppercase(locale)
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier.width(60.dp).clip(shape).border(1.dp, UsosColors.BorderStrong, shape),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().background(LocalAccent.current).padding(vertical = 3.dp), contentAlignment = Alignment.Center) {
            UsosText(month, SheetMonthStyle, LocalOnAccent.current)
        }
        UsosText(date.dayOfMonth.toString(), SheetDayStyle, UsosColors.Text, Modifier.padding(top = 7.dp))
        UsosText(weekday, SheetWeekdayStyle, UsosColors.TextSecondary, Modifier.padding(top = 3.dp, bottom = 7.dp))
    }
}

private val PosterStyle = TextStyle(
    fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.03).em, fontFeatureSettings = "tnum",
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
)
private val DayBarTickStyle = TextStyle(fontFamily = JetBrainsMono, fontWeight = FontWeight.Medium, fontSize = 10.sp)
private val SheetMonthStyle = TextStyle(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 0.14.em)
private val SheetDayStyle = TextStyle(
    fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 28.sp,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
)
private val SheetWeekdayStyle = TextStyle(fontFamily = JetBrainsMono, fontWeight = FontWeight.Medium, fontSize = 10.sp, letterSpacing = 0.14.em)

/** Analógico minimal: 12 puntos de hora y agujas finas (la de segundos, en acento). */
@Composable
private fun AnalogClock(time: LocalDateTime, seconds: Boolean) {
    val accent = LocalAccent.current
    val fg = UsosColors.Text
    val dim = UsosColors.TextSecondary
    val hour = (time.hour % 12 + time.minute / 60.0) * 30.0
    val minute = (time.minute + if (seconds) time.second / 60.0 else 0.0) * 6.0
    val second = time.second * 6.0
    Canvas(Modifier.size(160.dp)) {
        val c = center
        val r = size.minDimension / 2f
        for (i in 0 until 12) {
            val a = Math.toRadians(i * 30.0 - 90.0)
            val major = i % 3 == 0
            val at = r - 6.dp.toPx()
            drawCircle(
                if (major) fg else dim, if (major) 3.dp.toPx() else 1.8.dp.toPx(),
                Offset(c.x + (cos(a) * at).toFloat(), c.y + (sin(a) * at).toFloat()),
            )
        }
        fun hand(deg: Double, len: Float, width: Float, color: Color) {
            val a = Math.toRadians(deg - 90.0)
            drawLine(
                color, c, Offset(c.x + (cos(a) * len).toFloat(), c.y + (sin(a) * len).toFloat()),
                strokeWidth = width, cap = StrokeCap.Round,
            )
        }
        hand(hour, r * 0.45f, 2.5.dp.toPx(), fg)
        hand(minute, r * 0.7f, 1.5.dp.toPx(), fg)
        if (seconds) hand(second, r * 0.8f, 1.dp.toPx(), accent)
        drawCircle(fg, 2.5.dp.toPx(), c)
    }
}

/**
 * Texto en matriz de puntos. [scale] reduce el tamaño (segundos). Con [fade], los dígitos que cambian
 * hacen un fundido de 250 ms; el separador usa [sepAlpha] si se da. Todo se lee en la fase de dibujo.
 */
@Composable
internal fun DotText(text: String, scale: Float, fade: Boolean, sepAlpha: State<Float>?) {
    val chars = remember(text) { DotMatrix.layoutByChar(text) }
    val color = UsosColors.Text
    val prev = remember { arrayOf(text) }
    val progress = remember { mutableFloatStateOf(1f) }
    val mask = remember(text) {
        val old = prev[0]
        prev[0] = text
        val m = if (!fade || old.length != text.length) 0L
        else text.indices.fold(0L) { acc, i -> if (old[i] != text[i]) acc or (1L shl i) else acc }
        if (m != 0L) progress.floatValue = 0f
        m
    }
    LaunchedEffect(text) {
        if (mask != 0L) animate(0f, 1f, animationSpec = usosTween<Float>(true)) { v, _ -> progress.floatValue = v }
    }
    Canvas(Modifier.size((DotMatrix.widthDp(text) * scale).dp, (DotMatrix.HEIGHT_DP * scale).dp)) {
        val dot = DotMatrix.DOT_DP.dp.toPx() * scale
        chars.forEachIndexed { i, positions ->
            val alpha = when {
                text[i] == ':' -> sepAlpha?.value ?: 1f
                (mask shr i) and 1L != 0L -> progress.floatValue
                else -> 1f
            }
            val c = color.copy(alpha = alpha)
            positions.forEach { p ->
                drawCircle(c, dot / 2f, Offset(p.x.dp.toPx() * scale + dot / 2f, p.y.dp.toPx() * scale + dot / 2f))
            }
        }
    }
}

@Composable
fun DateLabel(date: LocalDate) {
    val locale = LocalConfiguration.current.locales[0]
    UsosText(
        text = DateText.format(date, locale, stringResource(R.string.clock_date_format)),
        style = UsosType.Date.copy(textAlign = TextAlign.Center),
        color = UsosColors.TextSecondary,
    )
}

/** «14° · NUBES» con icono de puntos opcional; al tocarlo se abre la app del tiempo. */
@Composable
private fun WeatherLabel(
    w: WeatherNow,
    prefs: WeatherPrefs,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.tap { onClick() }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (prefs.icon) {
            WeatherIcon(Weather.icon(w.code, w.isDay), color)
            Spacer(Modifier.width(6.dp))
        }
        val status = if (prefs.text) stringResource(Weather.textRes(w.code)) else null
        UsosText(Weather.label(w, prefs.fahrenheit, status, prefs.minMax), UsosType.Label, color, Modifier.weight(1f, fill = false))
    }
}

/** Icono de 9x9 puntos, mismo lenguaje que el reloj. */
@Composable
private fun WeatherIcon(kind: WeatherIconKind, color: Color) {
    val pattern = remember(kind) { WeatherIcons.pattern(kind) }
    val step = 2.2f
    val dotDp = 1.6f
    Canvas(Modifier.size(((WeatherIcons.SIZE - 1) * step + dotDp).dp)) {
        val d = dotDp.dp.toPx()
        pattern.forEachIndexed { r, row ->
            row.forEachIndexed { c, ch ->
                if (ch == '#') drawCircle(color, d / 2f, Offset((c * step).dp.toPx() + d / 2f, (r * step).dp.toPx() + d / 2f))
            }
        }
    }
}

/** Tira semanal (L M X J V S D en español) con hoy resaltado. */
@Composable
fun WeekStrip(today: LocalDate, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val week = DateText.week(today, DateText.firstDayOfWeek(locale))
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        week.forEachIndexed { i, day ->
            val isToday = day == today
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                UsosText(DateText.weekLetter(day, locale), UsosType.WeekLetter, UsosColors.TextSecondary)
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier.size(30.dp).then(if (isToday) Modifier.background(UsosColors.Text, CircleShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    UsosText(
                        text = day.dayOfMonth.toString(),
                        style = if (isToday) UsosType.WeekNumber.copy(fontWeight = FontWeight.Bold) else UsosType.WeekNumber,
                        color = if (isToday) UsosColors.OnAccent else UsosColors.TextTertiary,
                    )
                }
            }
        }
    }
}
