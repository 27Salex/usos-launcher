package com.usos.launcher.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.usos.launcher.R
import com.usos.launcher.UsosApp
import com.usos.launcher.data.sections.BlockAlign
import com.usos.launcher.data.sections.ClockType
import com.usos.launcher.data.sections.DateStyle
import com.usos.launcher.data.sections.HomeLook
import com.usos.launcher.data.sections.MosaicPrefs
import com.usos.launcher.data.sections.TextClockLayout
import com.usos.launcher.data.sections.TileLabel
import com.usos.launcher.ui.theme.UsosColors
import com.usos.launcher.ui.theme.UsosRow
import com.usos.launcher.ui.theme.UsosSwitch
import com.usos.launcher.ui.theme.UsosText
import com.usos.launcher.ui.theme.UsosType
import kotlinx.coroutines.launch

/** Ajustes > Inicio > Diseño: bloques visibles, reloj, nombres de las piezas y cabeceras de sección. */
@Composable
internal fun HomeLookSettings() {
    val container = (LocalContext.current.applicationContext as UsosApp).container
    val store = container.displayStore
    val look by store.homeLook.collectAsStateWithLifecycle(HomeLook())
    val clockType by container.settingsStore.clockPrefs.collectAsStateWithLifecycle(com.usos.launcher.data.sections.ClockPrefs())
    val scope = rememberCoroutineScope()
    val set: ((HomeLook) -> HomeLook) -> Unit = { f -> scope.launch { store.updateHomeLook(f) } }

    SubHeading(stringResource(R.string.look_title), top = 8.dp)
    UsosRow(stringResource(R.string.look_show_clock)) { UsosSwitch(look.showClock, { v -> set { it.copy(showClock = v) } }) }
    UsosRow(stringResource(R.string.look_show_date)) { UsosSwitch(look.showDate, { v -> set { it.copy(showDate = v) } }) }
    UsosRow(stringResource(R.string.look_show_week)) { UsosSwitch(look.showWeek, { v -> set { it.copy(showWeek = v) } }) }
    if (look.showDate) {
        SubHeading(stringResource(R.string.look_date_style), top = 4.dp)
        Choice(DateStyle.entries.map { stringResource(it.labelRes) }, look.dateStyle.ordinal, 3) { i -> set { it.copy(dateStyle = DateStyle.entries[i]) } }
    }
    SubHeading(stringResource(R.string.look_clock_align), top = 4.dp)
    Choice(BlockAlign.entries.map { stringResource(it.labelRes) }, look.clockAlign.ordinal, 3) { i -> set { it.copy(clockAlign = BlockAlign.entries[i]) } }
    if (clockType.type == ClockType.MONO) {
        SubHeading(stringResource(R.string.look_text_clock), top = 4.dp)
        Choice(TextClockLayout.entries.map { stringResource(it.labelRes) }, look.textClock.ordinal, 2) { i -> set { it.copy(textClock = TextClockLayout.entries[i]) } }
    }
    if (clockType.type in OUTLINE_CLOCKS) {
        UsosRow(stringResource(R.string.look_clock_outline)) { UsosSwitch(look.clockOutline, { v -> set { it.copy(clockOutline = v) } }) }
    }
    SubHeading(stringResource(R.string.look_tile_label), top = 4.dp)
    Choice(TileLabel.entries.map { stringResource(it.labelRes) }, look.tileLabel.ordinal, 3) { i -> set { it.copy(tileLabel = TileLabel.entries[i]) } }
    UsosRow(stringResource(R.string.look_lowercase)) { UsosSwitch(look.lowercase, { v -> set { it.copy(lowercase = v) } }) }
    UsosRow(stringResource(R.string.look_minimal_headers)) { UsosSwitch(look.minimalHeaders, { v -> set { it.copy(minimalHeaders = v) } }) }
    UsosRow(stringResource(R.string.look_accent_open)) { UsosSwitch(look.accentOpen, { v -> set { it.copy(accentOpen = v) } }) }
    Spacer(Modifier.height(8.dp))
}

/** Relojes con cifras de texto, en los que se pueden dibujar los minutos solo con el contorno. */
private val OUTLINE_CLOCKS = setOf(ClockType.DIGITAL, ClockType.MONO, ClockType.POSTER)

/** Ajustes > Inicio > Trabajo: pausa propia y ocultar toda la sección mientras está en pausa. */
@Composable
internal fun WorkPauseSettings(prefs: MosaicPrefs) {
    val store = (LocalContext.current.applicationContext as UsosApp).container.displayStore
    val scope = rememberCoroutineScope()
    SubHeading(stringResource(R.string.settings_work), top = 4.dp)
    UsosRow(stringResource(R.string.settings_work_paused)) { UsosSwitch(prefs.workPaused, { v -> scope.launch { store.setWorkPaused(v) } }) }
    UsosRow(stringResource(R.string.settings_work_hide_all)) { UsosSwitch(prefs.workHideAll, { v -> scope.launch { store.setWorkHideAll(v) } }) }
    UsosText(stringResource(R.string.settings_work_hint), UsosType.Label, UsosColors.TextSecondary, maxLines = 4)
    Spacer(Modifier.height(8.dp))
}
