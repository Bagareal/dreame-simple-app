package app.dreamesimple

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakeApi : RobotApi {
    var loginResult: ApiResult<RobotInfo> = ApiResult.Ok(RobotInfo("Robot", "model"))
    var statusResult: ApiResult<RobotStatus> = ApiResult.Ok(RobotStatus(13, 0, 100, 1, 14, 0, 0, 0))
    var shortcutsResult: ApiResult<List<Shortcut>> = ApiResult.Ok(listOf(Shortcut(32, "Camere", false)))
    var commandResult: ApiResult<Unit> = ApiResult.Ok(Unit)
    val calls = mutableListOf<String>()

    override suspend fun login(region: String, email: String, password: String): ApiResult<RobotInfo> {
        calls += "login"
        return loginResult
    }
    override suspend fun logout() { calls += "logout" }
    override suspend fun status() = statusResult
    override suspend fun shortcuts() = shortcutsResult
    override suspend fun shortcutDetails(id: Int): ApiResult<List<ShortcutStep>> =
        ApiResult.Ok(listOf(ShortcutStep(2, 1, 3, 1, 2)))
    override suspend fun levels(): ApiResult<Levels> = ApiResult.Failed(Failure.UNREACHABLE)
    override suspend fun startShortcut(id: Int): ApiResult<Unit> { calls += "start $id"; return commandResult }
    override suspend fun pause(): ApiResult<Unit> { calls += "pause"; return commandResult }
    override suspend fun resume(): ApiResult<Unit> { calls += "resume"; return commandResult }
    override suspend fun returnToDock(): ApiResult<Unit> { calls += "dock"; return commandResult }
    override suspend fun locate(): ApiResult<Unit> { calls += "locate"; return commandResult }
}

private class FakeCredentials(var saved: Credentials? = null) : CredentialStore {
    var canSave = true
    override fun save(credentials: Credentials): Boolean { if (canSave) saved = credentials; return canSave }
    override fun load() = saved
    override fun clear() { saved = null }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `without a saved account the login screen is shown`() = runTest(dispatcher) {
        val viewModel = AppViewModel(FakeApi(), FakeCredentials())
        advanceUntilIdle()
        assertEquals(Phase.LOGGED_OUT, viewModel.state.value.phase)
    }

    @Test
    fun `a saved account signs in by itself`() = runTest(dispatcher) {
        val viewModel = AppViewModel(FakeApi(), FakeCredentials(Credentials("eu", "a@b.c", "pw")))
        advanceUntilIdle()
        assertEquals(Phase.READY, viewModel.state.value.phase)
        assertEquals("Robot", viewModel.state.value.robotName)
    }

    @Test
    fun `signing in keeps the account only when it works`() = runTest(dispatcher) {
        val api = FakeApi().apply { loginResult = ApiResult.Failed(Failure.WRONG_CREDENTIALS) }
        val store = FakeCredentials()
        val viewModel = AppViewModel(api, store)
        advanceUntilIdle()
        viewModel.signIn("eu", "a@b.c", "wrong")
        advanceUntilIdle()
        assertNull(store.saved)
        assertEquals(R.string.login_wrong, viewModel.state.value.loginMessage)

        api.loginResult = ApiResult.Ok(RobotInfo("Robot", null))
        viewModel.signIn("eu", "a@b.c", "right")
        advanceUntilIdle()
        assertEquals("right", store.saved?.password)
        assertEquals(Phase.READY, viewModel.state.value.phase)
    }

    @Test
    fun `a password that stopped working keeps the saved account and fills in the email`() = runTest(dispatcher) {
        val api = FakeApi().apply { loginResult = ApiResult.Failed(Failure.WRONG_CREDENTIALS) }
        val store = FakeCredentials(Credentials("eu", "a@b.c", "old"))
        val viewModel = AppViewModel(api, store)
        advanceUntilIdle()
        assertEquals(Phase.LOGGED_OUT, viewModel.state.value.phase)
        assertTrue(store.saved != null)
        assertEquals("a@b.c", viewModel.state.value.savedEmail)
    }

    @Test
    fun `the app says when the phone could not store the account`() = runTest(dispatcher) {
        val store = FakeCredentials().apply { canSave = false }
        val viewModel = AppViewModel(FakeApi(), store)
        advanceUntilIdle()
        viewModel.signIn("eu", "a@b.c", "pw")
        advanceUntilIdle()
        assertEquals(Phase.READY, viewModel.state.value.phase)
        assertTrue(viewModel.state.value.accountNotSaved)
    }

    @Test
    fun `no internet at start-up offers a retry and keeps the account`() = runTest(dispatcher) {
        val api = FakeApi().apply { loginResult = ApiResult.Failed(Failure.UNREACHABLE) }
        val store = FakeCredentials(Credentials("eu", "a@b.c", "pw"))
        val viewModel = AppViewModel(api, store)
        advanceUntilIdle()
        assertEquals(Phase.STARTING, viewModel.state.value.phase)
        assertTrue(viewModel.state.value.loginMessage != null)
        assertTrue(store.saved != null)
    }

    @Test
    fun `refresh loads the status and the shortcuts`() = runTest(dispatcher) {
        val viewModel = AppViewModel(FakeApi(), FakeCredentials(Credentials("eu", "a", "b")))
        advanceUntilIdle()
        viewModel.refresh()
        assertEquals(13, viewModel.state.value.status?.state)
        assertEquals("Camere", viewModel.state.value.shortcuts.single().name)
    }

    @Test
    fun `three failed reads in a row are reported, one is not`() = runTest(dispatcher) {
        val api = FakeApi()
        val viewModel = AppViewModel(api, FakeCredentials(Credentials("eu", "a", "b")))
        advanceUntilIdle()
        viewModel.refresh()
        api.statusResult = ApiResult.Failed(Failure.UNREACHABLE)
        viewModel.refresh()
        assertEquals(false, viewModel.state.value.connectionProblem)
        viewModel.refresh()
        viewModel.refresh()
        assertEquals(true, viewModel.state.value.connectionProblem)
        // The last good status stays on screen.
        assertEquals(13, viewModel.state.value.status?.state)
    }

    @Test
    fun `starting a shortcut sends its id`() = runTest(dispatcher) {
        val api = FakeApi()
        val viewModel = AppViewModel(api, FakeCredentials(Credentials("eu", "a", "b")))
        advanceUntilIdle()
        viewModel.startShortcut(Shortcut(32, "Camere", false))
        advanceUntilIdle()
        assertTrue("start 32" in api.calls)
        assertNull(viewModel.state.value.commandMessage)
    }

    @Test
    fun `resuming sends the resume command`() = runTest(dispatcher) {
        val api = FakeApi()
        val viewModel = AppViewModel(api, FakeCredentials(Credentials("eu", "a", "b")))
        advanceUntilIdle()
        viewModel.resume()
        advanceUntilIdle()
        assertTrue("resume" in api.calls)
        assertNull(viewModel.state.value.commandMessage)
    }

    @Test
    fun `a refused command says so in words`() = runTest(dispatcher) {
        val api = FakeApi().apply { commandResult = ApiResult.Failed(Failure.REJECTED) }
        val viewModel = AppViewModel(api, FakeCredentials(Credentials("eu", "a", "b")))
        advanceUntilIdle()
        viewModel.pause()
        advanceUntilIdle()
        assertEquals(R.string.msg_pause_failed, viewModel.state.value.commandMessage)
    }

    @Test
    fun `signing out forgets the account`() = runTest(dispatcher) {
        val api = FakeApi()
        val store = FakeCredentials(Credentials("eu", "a", "b"))
        val viewModel = AppViewModel(api, store)
        advanceUntilIdle()
        viewModel.signOut()
        advanceUntilIdle()
        assertNull(store.saved)
        assertEquals(Phase.LOGGED_OUT, viewModel.state.value.phase)
        assertTrue("logout" in api.calls)
    }
}
