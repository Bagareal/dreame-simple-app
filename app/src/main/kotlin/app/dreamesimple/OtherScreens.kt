package app.dreamesimple

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

private val regions = listOf(
    R.string.region_eu to "eu",
    R.string.region_us to "us",
    R.string.region_cn to "cn",
    R.string.region_ru to "ru",
    R.string.region_sg to "sg",
    R.string.region_kr to "kr",
)

@Composable
fun StartingScreen(@androidx.annotation.StringRes message: Int?, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (message == null) {
            CircularProgressIndicator()
            Text(stringResource(R.string.connecting), style = MaterialTheme.typography.titleLarge)
        } else {
            Text(stringResource(message), style = MaterialTheme.typography.titleLarge)
            BigButton(stringResource(R.string.btn_retry), onRetry)
        }
    }
}

@Composable
fun LoginScreen(
    @androidx.annotation.StringRes message: Int?,
    busy: Boolean,
    savedRegion: String?,
    savedEmail: String?,
    onSignIn: (region: String, email: String, password: String) -> Unit,
) {
    var region by rememberSaveable { mutableStateOf(savedRegion ?: "eu") }
    var email by rememberSaveable { mutableStateOf(savedEmail ?: "") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.sign_in), style = MaterialTheme.typography.headlineMedium)
        Text(
            stringResource(R.string.login_intro),
            style = MaterialTheme.typography.bodyLarge,
        )

        Text(stringResource(R.string.where_are_you), style = MaterialTheme.typography.titleMedium)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            regions.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { (label, code) ->
                        Choice(stringResource(label), selected = region == code, onClick = { region = code }, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text(stringResource(R.string.email)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyLarge,
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text(stringResource(R.string.password)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyLarge,
        )
        TextButton(onClick = { showPassword = !showPassword }) {
            Text(stringResource(if (showPassword) R.string.hide_password else R.string.show_password), style = MaterialTheme.typography.bodyLarge)
        }

        message?.let { Banner(stringResource(it), MaterialTheme.colorScheme.error) }

        BigButton(
            stringResource(if (busy) R.string.one_moment else R.string.sign_in),
            onClick = { onSignIn(region, email, password) },
            enabled = !busy && email.isNotBlank() && password.isNotEmpty(),
        )
        Text(
            stringResource(R.string.password_note),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** A selectable choice shown as a large pill. The selected one is filled. */
@Composable
fun Choice(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (selected) color else MaterialTheme.colorScheme.primaryContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        FitText(
            label,
            MaterialTheme.typography.titleMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else color,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
fun ChecksScreen(state: UiState, onLoad: () -> Unit, onLocate: () -> Unit, onBack: () -> Unit) {
    LaunchedEffect(Unit) { onLoad() }
    val resources = LocalContext.current.resources

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        RobotHeader(state.robotName, state.status?.battery)
        Text(stringResource(R.string.checks), style = MaterialTheme.typography.titleLarge)

        val levels = state.levels
        when {
            levels == null && state.levelsFailed -> {
                Banner(stringResource(R.string.checks_failed), warnColor())
                BigOutlinedButton(stringResource(R.string.btn_retry), onLoad, Modifier.fillMaxWidth())
            }
            levels == null -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(Modifier.size(32.dp))
                Text(stringResource(R.string.one_moment), style = MaterialTheme.typography.bodyLarge)
            }
            else -> {
                Text(stringResource(R.string.water_and_base), style = MaterialTheme.typography.titleMedium)
                LevelText.lines(resources, levels).forEach { LevelRow(it) }
                Text(stringResource(R.string.wear_parts), style = MaterialTheme.typography.titleMedium)
                LevelText.parts(resources, levels).forEach { LevelRow(it) }
            }
        }

        state.commandMessage?.let { Banner(stringResource(it), MaterialTheme.colorScheme.error) }
        BigOutlinedButton(stringResource(R.string.locate_robot), onLocate, Modifier.fillMaxWidth(), enabled = !state.commandBusy)
        BigButton(stringResource(R.string.btn_back), onBack)
    }
}

@Composable
private fun LevelRow(line: LevelText.Line) {
    val color = if (line.tone == LevelText.Tone.GOOD) goodColor() else warnColor()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    ) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = 8.dp, height = 44.dp).clip(RoundedCornerShape(4.dp)).background(color))
            Column(Modifier.padding(start = 16.dp)) {
                Text(line.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
                Text(line.value, style = MaterialTheme.typography.titleMedium, color = color)
            }
        }
    }
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
    onReset: () -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit,
) {
    var askSignOut by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineMedium)

        InfoCard(stringResource(R.string.sample), stringResource(R.string.sample_text))

        Text(stringResource(R.string.text_size), style = MaterialTheme.typography.titleMedium)
        SettingsOptions.textSizes.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { (label, scale) ->
                    Choice(stringResource(label), settings.textScale == scale, { onChange { it.copy(textScale = scale) } }, Modifier.weight(1f))
                }
            }
        }

        Text(stringResource(R.string.appearance), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ThemeMode.entries.forEach { mode ->
                Choice(stringResource(mode.label), settings.theme == mode, { onChange { it.copy(theme = mode) } }, Modifier.weight(1f))
            }
        }

        Text(stringResource(R.string.button_color), style = MaterialTheme.typography.titleMedium)
        SettingsOptions.accents.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { option ->
                    Swatch(stringResource(option.label), Color(option.argb), settings.accent == option.argb, { onChange { it.copy(accent = option.argb) } }, Modifier.weight(1f))
                }
            }
        }

        Text(stringResource(R.string.text_color), style = MaterialTheme.typography.titleMedium)
        SettingsOptions.textColors.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { (argb, label) ->
                    Choice(stringResource(label), settings.textColor == argb, { onChange { it.copy(textColor = argb) } }, Modifier.weight(1f))
                }
            }
        }

        Text(stringResource(R.string.language), style = MaterialTheme.typography.titleMedium)
        AppLanguage.entries.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { language ->
                    val label = language.nativeName ?: stringResource(language.label!!)
                    Choice(label, settings.language == language, { onChange { it.copy(language = language) } }, Modifier.weight(1f))
                }
            }
        }

        BigOutlinedButton(stringResource(R.string.reset_settings), onReset, Modifier.fillMaxWidth())
        BigOutlinedButton(stringResource(R.string.sign_out), { askSignOut = true }, Modifier.fillMaxWidth())
        BigButton(stringResource(R.string.btn_back), onBack)
        Text(
            stringResource(R.string.version_credits, BuildConfigText.VERSION),
            style = MaterialTheme.typography.bodyMedium,
        )
    }

    if (askSignOut) {
        ConfirmDialog(
            title = stringResource(R.string.signout_title),
            message = stringResource(R.string.signout_message),
            confirmText = stringResource(R.string.signout_yes),
            onConfirm = { askSignOut = false; onSignOut() },
            onCancel = { askSignOut = false },
        )
    }
}

@Composable
private fun Swatch(label: String, color: Color, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier
                .size(56.dp)
                .background(color, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Text("✓", color = readableOn(color), style = MaterialTheme.typography.titleLarge)
            }
        }
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

object BuildConfigText {
    const val VERSION = "0.2.0"
}
