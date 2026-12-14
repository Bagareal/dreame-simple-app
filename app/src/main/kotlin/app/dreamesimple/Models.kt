package app.dreamesimple

/** What the robot reports right now. Any value can be missing if the robot did not answer for it. */
data class RobotStatus(
    val state: Int?,
    val error: Int?,
    val battery: Int?,
    /** 1 charging, 2 not charging (away from the dock), 3 charge completed, 5 on its way to charge. */
    val charging: Int?,
    val status: Int?,
    /** Minutes since the cleaning started. */
    val cleaningMinutes: Int?,
    /** Square metres cleaned so far. */
    val cleanedArea: Int?,
    val taskStatus: Int?,
)

data class Shortcut(val id: Int, val name: String, val running: Boolean)

/** One step of a shortcut. The raw numbers are turned into words by [ShortcutText]. */
data class ShortcutStep(val target: Int, val suction: Int, val water: Int, val passes: Int, val mode: Int)

/** Raw station and wear values, turned into words by [LevelText]. */
data class Levels(
    val cleanWaterTank: Int?,
    val dirtyWaterTank: Int?,
    val dustBag: Int?,
    val detergent: Int?,
    val lowWaterWarning: Int?,
    val mainBrushPercent: Int?,
    val mainBrushHours: Int?,
    val sideBrushPercent: Int?,
    val sideBrushHours: Int?,
    val filterPercent: Int?,
    val filterHours: Int?,
    val sensorsPercent: Int?,
)

data class RobotInfo(val name: String, val model: String?)

enum class Failure {
    WRONG_CREDENTIALS,
    UNREACHABLE,
    NO_ROBOT,
    NOT_LOGGED_IN,
    REJECTED,
    OTHER,
}

sealed interface ApiResult<out T> {
    data class Ok<T>(val value: T) : ApiResult<T>
    data class Failed(val reason: Failure) : ApiResult<Nothing>
}

/** Everything the app asks of the robot. The real one talks to the Dreame cloud; tests use a fake. */
interface RobotApi {
    suspend fun login(region: String, email: String, password: String): ApiResult<RobotInfo>
    suspend fun logout()
    suspend fun status(): ApiResult<RobotStatus>
    suspend fun shortcuts(): ApiResult<List<Shortcut>>
    suspend fun shortcutDetails(id: Int): ApiResult<List<ShortcutStep>>
    suspend fun levels(): ApiResult<Levels>
    suspend fun startShortcut(id: Int): ApiResult<Unit>
    suspend fun pause(): ApiResult<Unit>
    suspend fun resume(): ApiResult<Unit>
    suspend fun returnToDock(): ApiResult<Unit>
    suspend fun locate(): ApiResult<Unit>
}

data class Credentials(val region: String, val email: String, val password: String)

interface CredentialStore {
    /** Returns false when the phone could not store the account, so the app can say so. */
    fun save(credentials: Credentials): Boolean
    fun load(): Credentials?
    fun clear()
}
