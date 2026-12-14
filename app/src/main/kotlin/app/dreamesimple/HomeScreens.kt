package app.dreamesimple

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/**
 * The main screen: a dark band on top says in big words what the robot is doing, and a sheet below it
 * holds the one thing to do right now (a list of shortcuts, or the pause / resume / dock buttons).
 */
@Composable
fun RobotScreen(
    state: UiState,
    onStart: (Shortcut) -> Unit,
    onInfo: (Shortcut) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDock: () -> Unit,
    onOpenChecks: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetryConnection: () -> Unit,
) {
    val status = state.status
    val mode = RobotText.mode(status)
    val showMeasures = mode == RobotText.Mode.CLEANING || mode == RobotText.Mode.PAUSED
    val resources = LocalContext.current.resources
    val title = if (mode == RobotText.Mode.STOPPED_AWAY) {
        stringResource(R.string.st_away)
    } else {
        RobotText.state(resources, status?.state, null)
    }
    val subtitle = when {
        showMeasures -> state.runningShortcut?.name
        mode == RobotText.Mode.HOME && RobotText.isReady(status) -> stringResource(R.string.hero_ready)
        else -> null
    }

    Column(Modifier.fillMaxSize().background(heroColor())) {
        Hero(state.robotName, status?.battery, title, subtitle, if (showMeasures) status else null)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                .background(MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (state.connectionProblem) {
                    Banner(stringResource(R.string.connection_problem), warnColor())
                }
                state.commandMessage?.let { Banner(stringResource(it), MaterialTheme.colorScheme.error) }
                if (state.accountNotSaved) {
                    Banner(stringResource(R.string.account_not_saved), warnColor())
                }

                when (mode) {
                    RobotText.Mode.HOME -> ShortcutList(state, onStart, onInfo)
                    RobotText.Mode.CLEANING -> {
                        Text(stringResource(R.string.cleaning_hint), style = MaterialTheme.typography.bodyLarge)
                        BigButton(stringResource(R.string.btn_stop), onPause, enabled = !state.commandBusy, danger = true)
                    }
                    RobotText.Mode.PAUSED -> {
                        Text(stringResource(R.string.paused_hint), style = MaterialTheme.typography.bodyLarge)
                        BigButton(stringResource(R.string.btn_resume), onResume, enabled = !state.commandBusy)
                        BigOutlinedButton(stringResource(R.string.btn_dock), onDock, Modifier.fillMaxWidth(), enabled = !state.commandBusy)
                    }
                    RobotText.Mode.RETURNING -> Text(
                        stringResource(R.string.returning_hint),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    RobotText.Mode.STOPPED_AWAY -> {
                        Text(stringResource(R.string.stopped_hint), style = MaterialTheme.typography.bodyLarge)
                        BigButton(stringResource(R.string.btn_dock), onDock, enabled = !state.commandBusy)
                    }
                }

                if (state.connectionProblem) {
                    BigOutlinedButton(stringResource(R.string.btn_retry_now), onRetryConnection, Modifier.fillMaxWidth())
                }
            }

            FooterBar(onOpenChecks, onOpenSettings)
        }
    }
}

/** The dark band: robot name and battery, then what it is doing in big words, then time and area when cleaning. */
@Composable
private fun Hero(name: String, battery: Int?, title: String, subtitle: String?, measures: RobotStatus?) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FitText(
                name.ifBlank { "Robot" },
                MaterialTheme.typography.titleMedium,
                color = HeroText,
                minSize = 16.sp,
                modifier = Modifier.weight(1f),
            )
            BatteryPill(battery)
        }
        Spacer(Modifier.height(20.dp))
        Text(
            stringResource(R.string.hero_label),
            style = MaterialTheme.typography.bodySmall,
            color = HeroTextSoft,
        )
        Text(title, style = MaterialTheme.typography.displaySmall, color = HeroText)
        subtitle?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = HeroTextSoft) }
        if (measures != null) {
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                val minutes = measures.cleaningMinutes
                HeroMeasure(
                    minutes?.toString() ?: "-",
                    pluralStringResource(R.plurals.minutes_unit, minutes ?: 0),
                )
                HeroMeasure(measures.cleanedArea?.toString() ?: "-", stringResource(R.string.square_metres))
            }
        }
    }
}

@Composable
private fun HeroMeasure(value: String, unit: String) {
    Column {
        Text(value, style = MaterialTheme.typography.displaySmall, color = HeroText)
        Text(unit, style = MaterialTheme.typography.bodyMedium, color = HeroTextSoft)
    }
}

@Composable
private fun FooterBar(onOpenChecks: () -> Unit, onOpenSettings: () -> Unit) {
    val line = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(line))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            FooterButton(stringResource(R.string.checks), onOpenChecks, Modifier.weight(1f))
            Box(Modifier.width(1.dp).height(32.dp).background(line))
            FooterButton(stringResource(R.string.settings), onOpenSettings, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ShortcutList(state: UiState, onStart: (Shortcut) -> Unit, onInfo: (Shortcut) -> Unit) {
    val ready = RobotText.isReady(state.status) && !state.commandBusy

    Text(stringResource(R.string.choose_clean), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))

    if (state.status != null && !RobotText.isReady(state.status)) {
        Text(
            stringResource(R.string.cannot_start),
            style = MaterialTheme.typography.bodyLarge,
        )
    }

    if (state.shortcuts.isEmpty()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(Modifier.size(32.dp))
            Text(stringResource(R.string.looking_shortcuts), style = MaterialTheme.typography.bodyLarge)
        }
        return
    }

    state.shortcuts.forEachIndexed { index, shortcut ->
        ShortcutRow(
            name = shortcut.name,
            enabled = ready,
            showDivider = index < state.shortcuts.lastIndex,
            onStart = { onStart(shortcut) },
            onInfo = { onInfo(shortcut) },
        )
    }
}

/** Shows what a shortcut does, in the words the original app uses. */
@Composable
fun ShortcutDetailsDialog(details: DetailsState, onClose: () -> Unit) {
    val resources = LocalContext.current.resources
    Dialog(onDismissRequest = onClose) {
        Card(
            shape = RoundedCornerShape(32.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                Modifier
                    .padding(26.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(details.shortcut.name, style = MaterialTheme.typography.titleLarge)
                when {
                    details.failed -> Text(
                        stringResource(R.string.details_failed),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    details.steps == null -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(Modifier.size(28.dp))
                        Text(stringResource(R.string.one_moment), style = MaterialTheme.typography.bodyLarge)
                    }
                    else -> ShortcutText.describe(resources, details.steps).forEach { (label, value) ->
                        Column {
                            Text(
                                label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                            )
                            Text(value, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                BigButton(stringResource(R.string.btn_close), onClose)
            }
        }
    }
}
