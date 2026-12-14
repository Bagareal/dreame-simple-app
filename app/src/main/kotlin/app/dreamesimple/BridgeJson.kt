package app.dreamesimple

import org.json.JSONArray
import org.json.JSONObject

/** Turns the JSON text returned by dreame_bridge.py into Kotlin values. Kept free of Android classes so it is unit-tested. */
object BridgeJson {
    private fun JSONObject.intOrNull(key: String): Int? =
        if (!has(key) || isNull(key)) null else optInt(key)

    private fun failure(json: JSONObject): ApiResult.Failed =
        ApiResult.Failed(
            when (json.optString("error")) {
                "wrong_credentials" -> Failure.WRONG_CREDENTIALS
                "unreachable" -> Failure.UNREACHABLE
                "no_robot" -> Failure.NO_ROBOT
                "not_logged_in" -> Failure.NOT_LOGGED_IN
                "rejected" -> Failure.REJECTED
                else -> Failure.OTHER
            }
        )

    private fun <T> parse(text: String, onOk: (JSONObject) -> T): ApiResult<T> {
        val json = try {
            JSONObject(text)
        } catch (_: Exception) {
            return ApiResult.Failed(Failure.OTHER)
        }
        return if (json.optBoolean("ok")) ApiResult.Ok(onOk(json)) else failure(json)
    }

    fun login(text: String): ApiResult<RobotInfo> =
        parse(text) { RobotInfo(it.optString("name"), if (it.isNull("model")) null else it.optString("model")) }

    fun status(text: String): ApiResult<RobotStatus> =
        parse(text) {
            RobotStatus(
                state = it.intOrNull("state"),
                error = it.intOrNull("error"),
                battery = it.intOrNull("battery"),
                charging = it.intOrNull("charging"),
                status = it.intOrNull("status"),
                cleaningMinutes = it.intOrNull("cleaning_time"),
                cleanedArea = it.intOrNull("cleaned_area"),
                taskStatus = it.intOrNull("task_status"),
            )
        }

    fun levels(text: String): ApiResult<Levels> =
        parse(text) {
            Levels(
                cleanWaterTank = it.intOrNull("clean_water_tank"),
                dirtyWaterTank = it.intOrNull("dirty_water_tank"),
                dustBag = it.intOrNull("dust_bag"),
                detergent = it.intOrNull("detergent"),
                lowWaterWarning = it.intOrNull("low_water_warning"),
                mainBrushPercent = it.intOrNull("main_brush_percent"),
                mainBrushHours = it.intOrNull("main_brush_hours"),
                sideBrushPercent = it.intOrNull("side_brush_percent"),
                sideBrushHours = it.intOrNull("side_brush_hours"),
                filterPercent = it.intOrNull("filter_percent"),
                filterHours = it.intOrNull("filter_hours"),
                sensorsPercent = it.intOrNull("sensors_percent"),
            )
        }

    fun shortcuts(text: String): ApiResult<List<Shortcut>> =
        parse(text) { json ->
            val array: JSONArray = json.optJSONArray("shortcuts") ?: JSONArray()
            (0 until array.length()).map {
                val item = array.getJSONObject(it)
                Shortcut(item.getInt("id"), item.getString("name"), item.optBoolean("running"))
            }
        }

    fun steps(text: String): ApiResult<List<ShortcutStep>> =
        parse(text) { json ->
            val array: JSONArray = json.optJSONArray("steps") ?: JSONArray()
            (0 until array.length()).map {
                val item = array.getJSONObject(it)
                ShortcutStep(
                    target = item.getInt("target"),
                    suction = item.getInt("suction"),
                    water = item.getInt("water"),
                    passes = item.getInt("passes"),
                    mode = item.getInt("mode"),
                )
            }
        }

    fun command(text: String): ApiResult<Unit> = parse(text) { }
}
