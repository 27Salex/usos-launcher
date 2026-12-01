package com.usos.launcher.ui.home

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.usos.launcher.R
import com.usos.launcher.UsosApp
import com.usos.launcher.data.drive.DriveLogic
import com.usos.launcher.data.notify.NotifMode
import com.usos.launcher.data.sections.IconPrefs
import com.usos.launcher.domain.AppEntry
import com.usos.launcher.service.NotificationState
import com.usos.launcher.ui.theme.AppIconOrNull
import com.usos.launcher.ui.theme.CountBubble
import com.usos.launcher.ui.theme.LocalAccent
import com.usos.launcher.ui.theme.LocalIconPrefs
import com.usos.launcher.ui.theme.LocalIcons
import com.usos.launcher.ui.theme.LocalNotifBadges
import com.usos.launcher.ui.theme.LocalOnAccent
import com.usos.launcher.ui.theme.NotifBadges
import com.usos.launcher.ui.theme.SpaceGrotesk
import com.usos.launcher.ui.theme.UsosColors
import com.usos.launcher.ui.theme.UsosPill
import com.usos.launcher.ui.theme.UsosText
import com.usos.launcher.ui.theme.UsosTheme
import com.usos.launcher.ui.theme.UsosType
import com.usos.launcher.ui.theme.pressGestures
import com.usos.launcher.ui.theme.tap
import com.usos.launcher.ui.widgets.MediaUi
import com.usos.launcher.ui.widgets.openMediaApp
import com.usos.launcher.ui.widgets.rememberMediaUi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/**
 * Modo conducción: hora pequeña, lo que suena con controles grandes y cuatro apps grandes configurables (mantener
 * pulsada = cambiar). Pantalla siempre encendida y gira con el móvil aunque el giro esté bloqueado. Va en su propia
 * tarea (se puede poner en pantalla dividida con el navegador); mientras está activo, el botón de inicio vuelve
 * aquí (`AppContainer.driveActive`, solo en memoria). Se sale con SALIR.
 */
class DriveActivity : ComponentActivity() {
    private val container get() = (application as UsosApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container.driveActive.value = true
        // Se cierra solo si el modo se apaga desde fuera (el coche se ha desconectado).
        lifecycleScope.launch {
            container.driveActive.collect { active -> if (!active && !isFinishing) finish() }
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val settings = container.settingsStore
        setContent {
            val accentArgb by settings.accent.collectAsStateWithLifecycle(UsosColors.DefaultAccent.toArgb())
            val iconPrefs by container.displayStore.iconPrefs.collectAsStateWithLifecycle(IconPrefs(com.usos.launcher.data.sections.IconMode.MONO, true))
            val notifMode by settings.notifMode.collectAsStateWithLifecycle(NotifMode.DOT)
            val notifCounts by NotificationState.counts.collectAsStateWithLifecycle()
            val badges = remember(notifMode, notifCounts) { NotifBadges(notifMode, notifCounts) }
            UsosTheme(Color(accentArgb)) {
                CompositionLocalProvider(
                    LocalIconPrefs provides iconPrefs, LocalIcons provides container.iconRepository, LocalNotifBadges provides badges,
                ) { DriveScreen(onExit = ::exit) }
            }
        }
    }

    private fun exit() {
        finish()
    }

    override fun onDestroy() {
        // SALIR, cerrado desde Recientes o coche desconectado: deja de volver aquí con el botón de inicio y, si el
        // coche sigue conectado, no se vuelve a abrir solo hasta la próxima conexión. Un giro no cuenta.
        if (isFinishing && !isChangingConfigurations) {
            container.driveAutoStart.onUserExit(carConnected = container.connectedCars.isNotEmpty())
            container.driveActive.value = false
        }
        super.onDestroy()
    }

    companion object {
        fun open(context: Context) {
            context.startActivity(Intent(context, DriveActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

/** Radio de las tarjetas del modo conducción (más redondo que el inicio: se toca sin mirar). */
private val DriveRadius = 24.dp
private val DriveGap = 10.dp
private val DriveMargin = 14.dp
private val DriveIconSize = 44.dp
private val TransportBig = 64.dp
private val TransportSmall = 52.dp
private const val CLOCK_REFRESH_MS = 1000L
/** Parte del ancho que ocupa la columna de hora y música en horizontal. */
private const val LANDSCAPE_INFO_FRACTION = 0.42f

@Composable
private fun DriveScreen(onExit: () -> Unit) {
    val context = LocalContext.current
    val container = (context.applicationContext as UsosApp).container
    val scope = rememberCoroutineScope()
    val apps by container.appRepository.apps.collectAsStateWithLifecycle(emptyList())
    val saved by container.settingsStore.driveApps.collectAsStateWithLifecycle(null)
    val dialer = remember {
        context.packageManager.resolveActivity(Intent(Intent.ACTION_DIAL), 0)?.activityInfo?.packageName
    }
    val mainApps = remember(apps) { apps.filter { it.isMainProfile } }
    val slots = remember(saved, mainApps, dialer) { DriveLogic.resolve(saved, DriveLogic.defaultSlots(mainApps, dialer)) }
    val byKey = remember(apps) { apps.associateBy { it.key } }
    var picking by remember { mutableStateOf<Int?>(null) }
    // Atrás no saca del modo conducción (se sale con SALIR).
    BackHandler(enabled = picking == null) { }

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(CLOCK_REFRESH_MS - System.currentTimeMillis() % CLOCK_REFRESH_MS)
        }
    }
    val media by rememberMediaUi()
    val musicApp = slots.getOrNull(1)?.let { byKey[it] }

    fun launch(app: AppEntry) {
        if (!container.appRepository.launch(app)) {
            android.widget.Toast.makeText(context, context.getString(R.string.notice_open_failed), android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    Box(Modifier.fillMaxSize().background(UsosColors.Background).windowInsetsPadding(WindowInsets.safeDrawing)) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(DriveMargin)) {
            val landscape = maxWidth > maxHeight
            val grid: @Composable (Modifier) -> Unit = { modifier ->
                AppGrid(slots, byKey, modifier, onOpen = { launch(it) }, onPick = { picking = it })
            }
            if (landscape) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(DriveGap)) {
                    Column(Modifier.fillMaxHeight().weight(LANDSCAPE_INFO_FRACTION), verticalArrangement = Arrangement.spacedBy(DriveGap)) {
                        TopBar(now, onExit)
                        NowPlaying(media, musicApp, Modifier.fillMaxWidth().weight(1f), compact = false, onOpenMusic = { musicApp?.let(::launch) })
                    }
                    grid(Modifier.fillMaxHeight().weight(1f - LANDSCAPE_INFO_FRACTION))
                }
            } else {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(DriveGap)) {
                    TopBar(now, onExit)
                    NowPlaying(media, musicApp, Modifier.fillMaxWidth(), compact = true, onOpenMusic = { musicApp?.let(::launch) })
                    grid(Modifier.fillMaxWidth().weight(1f))
                }
            }
        }
        picking?.let { index ->
            DockPicker(
                apps = apps.sortedBy { it.label.lowercase() },
                current = slots.getOrNull(index),
                onPick = { app -> scope.launch { container.settingsStore.setDriveApps(DriveLogic.encode(DriveLogic.replace(slots, index, app.key))) }; picking = null },
                onClear = { scope.launch { container.settingsStore.setDriveApps(DriveLogic.encode(DriveLogic.replace(slots, index, ""))) }; picking = null },
                onClose = { picking = null },
            )
        }
    }
}

/** Hora y fecha en una línea, pequeñas, y SALIR. */
@Composable
private fun TopBar(now: LocalDateTime, onExit: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        UsosText(
            "%02d:%02d".format(now.hour, now.minute),
            TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, fontFeatureSettings = "tnum"),
            UsosColors.Text,
        )
        Spacer(Modifier.width(12.dp))
        UsosText(
            DateText.format(now.toLocalDate(), locale, stringResource(R.string.clock_date_format)),
            UsosType.Date, UsosColors.TextSecondary, Modifier.weight(1f), maxLines = 1,
        )
        UsosPill(stringResource(R.string.drive_exit), filled = false, onClick = onExit)
    }
}

/** Lo que suena: app, título, artista, barras y controles grandes. Toque en el texto = abrir la app de música. */
@Composable
private fun NowPlaying(media: MediaUi, musicApp: AppEntry?, modifier: Modifier, compact: Boolean, onOpenMusic: () -> Unit) {
    val context = LocalContext.current
    val accent = LocalAccent.current
    val shape = RoundedCornerShape(DriveRadius)
    Column(
        modifier.background(UsosColors.Surface, shape).border(1.dp, UsosColors.Border, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (media) {
            MediaUi.NoAccess -> {
                Box(Modifier.fillMaxWidth().then(if (compact) Modifier else Modifier.weight(1f)).tap {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }, contentAlignment = Alignment.CenterStart) {
                    UsosText(stringResource(R.string.widget_music_access), UsosType.Button, accent, maxLines = 2)
                }
            }
            MediaUi.Idle -> {
                Column(Modifier.fillMaxWidth().then(if (compact) Modifier else Modifier.weight(1f)).tap { onOpenMusic() }, verticalArrangement = Arrangement.Center) {
                    UsosText(stringResource(R.string.drive_nothing_playing), UsosType.Label, UsosColors.TextSecondary)
                    Spacer(Modifier.height(4.dp))
                    UsosText(
                        musicApp?.let { stringResource(R.string.search_open, it.label.uppercase()) } ?: stringResource(R.string.drive_choose),
                        UsosType.Button, accent, maxLines = 1,
                    )
                }
            }
            is MediaUi.Session -> {
                val appName = remember(media.packageName) {
                    runCatching {
                        context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(media.packageName, 0)).toString()
                    }.getOrDefault(media.packageName)
                }
                Column(Modifier.fillMaxWidth().then(if (compact) Modifier else Modifier.weight(1f)).tap { openMediaApp(context, media) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UsosText(appName.uppercase(), UsosType.Label, accent, Modifier.weight(1f), maxLines = 1)
                        SmartBars(media.playing, accent, Modifier.width(36.dp).height(16.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    UsosText(media.title, TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold, fontSize = 22.sp), UsosColors.Text, maxLines = 1)
                    if (media.artist.isNotEmpty()) UsosText(media.artist, UsosType.Pill, UsosColors.TextSecondary, maxLines = 1)
                }
                val controls = media.controller.transportControls
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    TransportButton(Transport.PREV, false, stringResource(R.string.stile_prev), diameter = TransportSmall) { controls.skipToPrevious() }
                    if (media.playing) TransportButton(Transport.PAUSE, true, stringResource(R.string.stile_play), diameter = TransportBig) { controls.pause() }
                    else TransportButton(Transport.PLAY, true, stringResource(R.string.stile_play), diameter = TransportBig) { controls.play() }
                    TransportButton(Transport.NEXT, false, stringResource(R.string.stile_next), diameter = TransportSmall) { controls.skipToNext() }
                }
            }
        }
    }
}

/** Rejilla 2 x 2 de apps grandes. */
@Composable
private fun AppGrid(slots: List<String>, byKey: Map<String, AppEntry>, modifier: Modifier, onOpen: (AppEntry) -> Unit, onPick: (Int) -> Unit) {
    val rows = slots.chunked(2)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(DriveGap)) {
        rows.forEachIndexed { rowIndex, row ->
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(DriveGap)) {
                row.forEachIndexed { columnIndex, key ->
                    val index = rowIndex * 2 + columnIndex
                    DriveButton(byKey[key], Modifier.weight(1f).fillMaxHeight(), onOpen = onOpen, onPick = { onPick(index) })
                }
            }
        }
    }
}

/** Botón grande: icono arriba, nombre abajo, contador de avisos. Vacío = elegir app. Mantener = cambiar. */
@Composable
private fun DriveButton(app: AppEntry?, modifier: Modifier, onOpen: (AppEntry) -> Unit, onPick: () -> Unit) {
    val shape = RoundedCornerShape(DriveRadius)
    val accent = LocalAccent.current
    Box(
        modifier.background(UsosColors.Surface, shape).border(1.dp, UsosColors.Border, shape)
            .pressGestures(onLongPress = onPick) { if (app != null) onOpen(app) else onPick() }
            .padding(16.dp),
    ) {
        if (app == null) {
            Column(Modifier.align(Alignment.BottomStart)) {
                UsosText("+", TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold, fontSize = 34.sp), UsosColors.TextSecondary)
                UsosText(stringResource(R.string.drive_choose), UsosType.Button, UsosColors.TextSecondary, maxLines = 1)
            }
            return@Box
        }
        AppIconOrNull(app, DriveIconSize, UsosColors.Text) {
            UsosText(app.defaultCode, UsosType.TileCode, UsosColors.Text)
        }
        val count = LocalNotifBadges.current.count(app.key)
        if (count > 0) CountBubble(count, accent, LocalOnAccent.current, Modifier.align(Alignment.TopEnd))
        UsosText(app.label.uppercase(), UsosType.Button, UsosColors.Text, Modifier.align(Alignment.BottomStart), maxLines = 1)
    }
}

