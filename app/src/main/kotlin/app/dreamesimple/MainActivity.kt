package app.dreamesimple

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform

class DreameApp : Application() {
    val credentials by lazy { KeystoreCredentialStore(this) }
    val settings by lazy { SettingsStore(this) }
    val api: RobotApi by lazy { PythonRobotApi() }

    override fun onCreate() {
        super.onCreate()
        if (!Python.isStarted()) Python.start(AndroidPlatform(this))
    }
}

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels {
        val app = application as DreameApp
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = AppViewModel(app.api, app.credentials) as T
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settingsStore = (application as DreameApp).settings
        setContent {
            val settings by settingsStore.settings.collectAsState()
            DreameTheme(settings) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Root(viewModel, settings, settingsStore)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.setVisible(true)
    }

    override fun onStop() {
        super.onStop()
        viewModel.setVisible(false)
    }
}

private enum class Screen { MAIN, CHECKS, SETTINGS }

@Composable
private fun Root(viewModel: AppViewModel, settings: AppSettings, settingsStore: SettingsStore) {
    val state by viewModel.state.collectAsState()
    var screen by rememberSaveable { mutableStateOf(Screen.MAIN) }
    var shortcutToStart by remember { mutableStateOf<Shortcut?>(null) }

    BackHandler(enabled = screen != Screen.MAIN) { screen = Screen.MAIN }

    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        when (state.phase) {
            Phase.STARTING -> StartingScreen(state.loginMessage, viewModel::retryStart)
            Phase.LOGGED_OUT -> LoginScreen(state.loginMessage, state.loginBusy, state.savedRegion, state.savedEmail, viewModel::signIn)
            Phase.READY -> when (screen) {
                Screen.MAIN -> RobotScreen(
                    state = state,
                    onStart = { shortcutToStart = it },
                    onInfo = viewModel::showDetails,
                    onPause = viewModel::pause,
                    onResume = viewModel::resume,
                    onDock = viewModel::returnToDock,
                    onOpenChecks = { screen = Screen.CHECKS },
                    onOpenSettings = { screen = Screen.SETTINGS },
                    onRetryConnection = { viewModel.setVisible(false); viewModel.setVisible(true) },
                )
                Screen.CHECKS -> ChecksScreen(state, viewModel::loadLevels, viewModel::locate) { screen = Screen.MAIN }
                Screen.SETTINGS -> SettingsScreen(
                    settings = settings,
                    onChange = settingsStore::update,
                    onReset = settingsStore::reset,
                    onSignOut = { screen = Screen.MAIN; viewModel.signOut() },
                    onBack = { screen = Screen.MAIN },
                )
            }
        }
    }

    shortcutToStart?.let { shortcut ->
        ConfirmDialog(
            title = stringResource(R.string.start_title),
            message = stringResource(R.string.start_message, shortcut.name),
            confirmText = stringResource(R.string.start_yes),
            onConfirm = { shortcutToStart = null; viewModel.startShortcut(shortcut) },
            onCancel = { shortcutToStart = null },
        )
    }
    state.details?.let { ShortcutDetailsDialog(it, viewModel::closeDetails) }
}
