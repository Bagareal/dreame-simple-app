package app.dreamesimple

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class Phase { STARTING, LOGGED_OUT, READY }

/** What the "what does this shortcut do" window shows. */
data class DetailsState(
    val shortcut: Shortcut,
    /** The steps of the shortcut; the screen turns them into words in the language it is showing. */
    val steps: List<ShortcutStep>? = null,
    val failed: Boolean = false,
)

data class UiState(
    val phase: Phase = Phase.STARTING,
    /** Why the app could not sign in by itself at start-up, or why a manual sign-in failed. */
    @StringRes val loginMessage: Int? = null,
    val loginBusy: Boolean = false,
    /** Region and email to fill in on the login screen when the saved password stopped working. */
    val savedRegion: String? = null,
    val savedEmail: String? = null,
    /** True when the phone could not store the account, so it will have to be typed again next time. */
    val accountNotSaved: Boolean = false,
    val robotName: String = "",
    val status: RobotStatus? = null,
    val shortcuts: List<Shortcut> = emptyList(),
    val connectionProblem: Boolean = false,
    val commandBusy: Boolean = false,
    /** A short sentence when the last command did not work. */
    @StringRes val commandMessage: Int? = null,
    val levels: Levels? = null,
    val levelsFailed: Boolean = false,
    val details: DetailsState? = null,
) {
    val runningShortcut: Shortcut? get() = shortcuts.firstOrNull { it.running }
}

class AppViewModel(
    private val api: RobotApi,
    private val credentials: CredentialStore,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var pollJob: Job? = null
    private var visible = false
    private var failures = 0
    private var fastUntil = 0L
    private var shortcutsFetchedAt = 0L

    init {
        viewModelScope.launch { signInWithSavedAccount() }
    }

    // -- signing in and out ---------------------------------------------------------------

    fun retryStart() {
        _state.update { it.copy(loginMessage = null) }
        viewModelScope.launch { signInWithSavedAccount() }
    }

    private suspend fun signInWithSavedAccount() {
        val saved = credentials.load()
        if (saved == null) {
            _state.update { it.copy(phase = Phase.LOGGED_OUT) }
            return
        }
        when (val result = api.login(saved.region, saved.email, saved.password)) {
            is ApiResult.Ok -> enter(result.value)
            is ApiResult.Failed -> when (result.reason) {
                Failure.WRONG_CREDENTIALS -> {
                    // The saved account is kept: it is only replaced when a new sign-in works, so a refusal
                    // that was only a hiccup of the cloud cannot make the app forget it.
                    _state.update {
                        it.copy(
                            phase = Phase.LOGGED_OUT,
                            loginMessage = R.string.login_saved_wrong,
                            savedRegion = saved.region,
                            savedEmail = saved.email,
                        )
                    }
                }
                else -> _state.update { it.copy(phase = Phase.STARTING, loginMessage = loginText(result.reason)) }
            }
        }
    }

    fun signIn(region: String, email: String, password: String) {
        if (_state.value.loginBusy) return
        _state.update { it.copy(loginBusy = true, loginMessage = null) }
        viewModelScope.launch {
            when (val result = api.login(region, email.trim(), password)) {
                is ApiResult.Ok -> {
                    val saved = credentials.save(Credentials(region, email.trim(), password))
                    enter(result.value, accountNotSaved = !saved)
                }
                is ApiResult.Failed -> _state.update {
                    it.copy(loginBusy = false, loginMessage = loginText(result.reason))
                }
            }
        }
    }

    @StringRes
    private fun loginText(reason: Failure) = when (reason) {
        Failure.WRONG_CREDENTIALS -> R.string.login_wrong
        Failure.UNREACHABLE -> R.string.login_unreachable
        Failure.NO_ROBOT -> R.string.login_no_robot
        else -> R.string.login_other
    }

    private fun enter(info: RobotInfo, accountNotSaved: Boolean = false) {
        failures = 0
        shortcutsFetchedAt = 0
        _state.update {
            UiState(phase = Phase.READY, robotName = info.name, accountNotSaved = accountNotSaved)
        }
        if (visible) startPolling()
    }

    fun signOut() {
        pollJob?.cancel()
        viewModelScope.launch {
            api.logout()
            credentials.clear()
            _state.value = UiState(phase = Phase.LOGGED_OUT)
        }
    }

    // -- keeping the screen up to date ---------------------------------------------------

    /** The app only asks the robot while it is on screen. */
    fun setVisible(isVisible: Boolean) {
        visible = isVisible
        if (isVisible && _state.value.phase == Phase.READY) startPolling() else pollJob?.cancel()
    }

    private fun startPolling() {
        if (pollJob?.isActive == true) return
        pollJob = viewModelScope.launch {
            while (isActive) {
                refresh()
                delay(nextDelay())
            }
        }
    }

    private fun nextDelay(): Long {
        val now = clock()
        return when {
            now < fastUntil -> 2_000
            RobotText.mode(_state.value.status) != RobotText.Mode.HOME -> 5_000
            else -> 10_000
        }
    }

    suspend fun refresh() {
        when (val result = api.status()) {
            is ApiResult.Ok -> {
                failures = 0
                _state.update { it.copy(status = result.value, connectionProblem = false) }
            }
            is ApiResult.Failed -> {
                failures++
                // One failed read is normal on a mobile connection; three in a row is worth telling.
                if (failures >= 3) _state.update { it.copy(connectionProblem = true) }
                return
            }
        }
        val current = _state.value
        val needsShortcuts = current.shortcuts.isEmpty() ||
            current.status?.state == 97 ||
            clock() - shortcutsFetchedAt > 60_000
        if (needsShortcuts) refreshShortcuts()
    }

    private suspend fun refreshShortcuts() {
        val result = api.shortcuts()
        if (result is ApiResult.Ok) {
            shortcutsFetchedAt = clock()
            _state.update { it.copy(shortcuts = result.value) }
        }
    }

    // -- commands -------------------------------------------------------------------------

    fun startShortcut(shortcut: Shortcut) =
        command(R.string.msg_start_failed) {
            api.startShortcut(shortcut.id)
        }

    fun pause() = command(R.string.msg_pause_failed) { api.pause() }

    fun resume() =
        command(R.string.msg_resume_failed) { api.resume() }

    fun returnToDock() =
        command(R.string.msg_dock_failed) {
            api.returnToDock()
        }

    fun locate() = command(R.string.msg_locate_failed) { api.locate() }

    private fun command(@StringRes failureText: Int, block: suspend () -> ApiResult<Unit>) {
        if (_state.value.commandBusy) return
        _state.update { it.copy(commandBusy = true, commandMessage = null) }
        viewModelScope.launch {
            val result = block()
            fastUntil = clock() + 30_000
            _state.update {
                it.copy(commandBusy = false, commandMessage = if (result is ApiResult.Ok) null else failureText)
            }
            if (result is ApiResult.Ok) refresh()
        }
    }

    fun dismissCommandMessage() = _state.update { it.copy(commandMessage = null) }

    // -- information windows ------------------------------------------------------------

    fun showDetails(shortcut: Shortcut) {
        _state.update { it.copy(details = DetailsState(shortcut)) }
        viewModelScope.launch {
            val result = api.shortcutDetails(shortcut.id)
            _state.update { state ->
                if (state.details?.shortcut?.id != shortcut.id) state
                else when (result) {
                    is ApiResult.Ok -> state.copy(details = DetailsState(shortcut, result.value))
                    is ApiResult.Failed -> state.copy(details = DetailsState(shortcut, failed = true))
                }
            }
        }
    }

    fun closeDetails() = _state.update { it.copy(details = null) }

    fun loadLevels() {
        viewModelScope.launch {
            when (val result = api.levels()) {
                is ApiResult.Ok -> _state.update { it.copy(levels = result.value, levelsFailed = false) }
                is ApiResult.Failed -> _state.update { it.copy(levelsFailed = true) }
            }
        }
    }
}
