package app.dreamesimple

import com.chaquo.python.PyObject
import com.chaquo.python.Python
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

/**
 * Talks to the Dreame cloud through dreame_bridge.py. All calls run one after the other on a single
 * thread, because the cloud session behind them is not built for parallel use.
 */
class PythonRobotApi : RobotApi {
    private val dispatcher = Executors.newSingleThreadExecutor { Thread(it, "dreame-python") }.asCoroutineDispatcher()
    private val bridge: PyObject by lazy { Python.getInstance().getModule("dreame_bridge") }

    private suspend fun call(function: String, vararg arguments: Any?): String =
        withContext(dispatcher) {
            try {
                bridge.callAttr(function, *arguments).toString()
            } catch (_: Exception) {
                // The text of the exception is dropped on purpose: it could contain account details.
                """{"ok": false, "error": "failed"}"""
            }
        }

    override suspend fun login(region: String, email: String, password: String) =
        BridgeJson.login(call("login", region, email, password))

    override suspend fun logout() {
        call("logout")
    }

    override suspend fun status() = BridgeJson.status(call("status"))
    override suspend fun shortcuts() = BridgeJson.shortcuts(call("shortcuts"))
    override suspend fun shortcutDetails(id: Int) = BridgeJson.steps(call("shortcut_details", id))
    override suspend fun levels() = BridgeJson.levels(call("levels"))
    override suspend fun startShortcut(id: Int) = BridgeJson.command(call("start_shortcut", id))
    override suspend fun pause() = BridgeJson.command(call("pause"))
    override suspend fun resume() = BridgeJson.command(call("resume"))
    override suspend fun returnToDock() = BridgeJson.command(call("return_to_dock"))
    override suspend fun locate() = BridgeJson.command(call("locate"))
}
