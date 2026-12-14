package app.dreamesimple

import android.content.res.Resources
import androidx.annotation.StringRes

/**
 * Words for what the robot is doing, in plain words for people who are not used to apps.
 * The state numbers are the ones the upstream integration documents (DreameVacuumState).
 */
object RobotText {
    /** The groups below decide which screen is shown. */
    val CLEANING_STATES = setOf(1, 7, 12, 15, 25, 26, 27, 37, 38, 97, 120)
    val PAUSED_STATES = setOf(3, 21, 36, 95, 99, 102, 106, 108, 115)
    val RETURNING_STATES = setOf(5, 10, 17, 18, 28, 31)

    /** The robot can take a new job from these states; anything else means it is busy or needs help. */
    val READY_STATES = setOf(2, 6, 13)

    @StringRes
    fun stateRes(state: Int?): Int = when (state) {
        1 -> R.string.st_1
        2 -> R.string.st_2
        3 -> R.string.st_3
        4 -> R.string.st_4
        5 -> R.string.st_5
        6 -> R.string.st_6
        7 -> R.string.st_7
        8 -> R.string.st_8
        9 -> R.string.st_9
        10 -> R.string.st_10
        11 -> R.string.st_11
        12 -> R.string.st_12
        13 -> R.string.st_13
        14 -> R.string.st_14
        17, 18, 116, 117 -> R.string.st_17
        19 -> R.string.st_19
        20 -> R.string.st_20
        22, 28, 34 -> R.string.st_22
        27 -> R.string.st_27
        30 -> R.string.st_30
        97 -> R.string.st_97
        null -> R.string.st_unknown
        else -> R.string.st_other
    }

    fun state(r: Resources, state: Int?, shortcutName: String? = null): String =
        if (state == 97 && !shortcutName.isNullOrBlank()) r.getString(R.string.st_97_named, shortcutName)
        else r.getString(stateRes(state))

    /** True when it makes sense to offer the shortcuts. */
    fun isReady(status: RobotStatus?): Boolean {
        if (status == null) return false
        // Idle but away from the dock (stopped in a room) is not a state to start from.
        if (status.state == 2 && status.charging == 2) return false
        // The robot's error codes are left to the original app; if it cannot start, it refuses the command.
        return status.state in READY_STATES
    }

    /** The robot is standing still somewhere in the house, not on its dock. */
    fun isStoppedAwayFromDock(status: RobotStatus?): Boolean =
        status != null && status.state == 2 && status.charging == 2

    enum class Mode { HOME, CLEANING, PAUSED, RETURNING, STOPPED_AWAY }

    fun mode(status: RobotStatus?): Mode = when {
        status == null -> Mode.HOME
        status.state in CLEANING_STATES -> Mode.CLEANING
        status.state in PAUSED_STATES -> Mode.PAUSED
        status.state in RETURNING_STATES -> Mode.RETURNING
        isStoppedAwayFromDock(status) -> Mode.STOPPED_AWAY
        else -> Mode.HOME
    }

    fun minutes(r: Resources, value: Int?): String =
        if (value == null) "-" else "$value " + r.getQuantityString(R.plurals.minutes_unit, value)

    fun area(r: Resources, value: Int?): String = if (value == null) "-" else "$value m²"
}

/** Words for the checks screen. */
object LevelText {
    enum class Tone { GOOD, WARNING }

    data class Line(val label: String, val value: String, val tone: Tone)

    fun lines(r: Resources, levels: Levels): List<Line> = buildList {
        fun t(id: Int) = r.getString(id)
        fun line(label: Int, value: Int, tone: Tone) = Line(t(label), t(value), tone)
        val ok = { label: Int -> line(label, R.string.lv_ok, Tone.GOOD) }

        add(
            when (levels.cleanWaterTank) {
                0 -> ok(R.string.lv_clean_water)
                1 -> line(R.string.lv_clean_water, R.string.lv_tank_missing, Tone.WARNING)
                2 -> line(R.string.lv_clean_water, R.string.lv_to_fill, Tone.WARNING)
                3 -> line(R.string.lv_clean_water, R.string.lv_checking, Tone.GOOD)
                else -> line(R.string.lv_clean_water, R.string.lv_unknown, Tone.WARNING)
            }
        )
        add(
            when (levels.dirtyWaterTank) {
                0 -> ok(R.string.lv_dirty_water)
                1 -> line(R.string.lv_dirty_water, R.string.lv_to_empty, Tone.WARNING)
                else -> line(R.string.lv_dirty_water, R.string.lv_unknown, Tone.WARNING)
            }
        )
        add(
            when (levels.dustBag) {
                0 -> ok(R.string.lv_dust_bag)
                1 -> line(R.string.lv_dust_bag, R.string.lv_not_in_place, Tone.WARNING)
                2 -> line(R.string.lv_dust_bag, R.string.lv_to_check, Tone.WARNING)
                else -> line(R.string.lv_dust_bag, R.string.lv_unknown, Tone.WARNING)
            }
        )
        add(
            when (levels.detergent) {
                0 -> ok(R.string.lv_detergent)
                1 -> line(R.string.lv_detergent, R.string.lv_not_active, Tone.GOOD)
                2 -> line(R.string.lv_detergent, R.string.lv_almost_out, Tone.WARNING)
                else -> line(R.string.lv_detergent, R.string.lv_unknown, Tone.WARNING)
            }
        )
        if ((levels.lowWaterWarning ?: 0) != 0) {
            add(line(R.string.lv_notice, R.string.lv_water_low, Tone.WARNING))
        }
    }

    private fun part(r: Resources, label: Int, percent: Int?, hours: Int?): Line {
        val value = when {
            hours != null && percent != null ->
                r.getString(R.string.part_both, r.getQuantityString(R.plurals.hours_left, hours, hours), percent)
            hours != null -> r.getQuantityString(R.plurals.hours_left, hours, hours)
            percent != null -> r.getString(R.string.part_percent_left, percent)
            else -> r.getString(R.string.lv_unknown)
        }
        val low = (percent != null && percent <= 10) || (hours != null && hours <= 10)
        return Line(r.getString(label), value, if (low) Tone.WARNING else Tone.GOOD)
    }

    fun parts(r: Resources, levels: Levels): List<Line> = listOf(
        part(r, R.string.part_main_brush, levels.mainBrushPercent, levels.mainBrushHours),
        part(r, R.string.part_side_brush, levels.sideBrushPercent, levels.sideBrushHours),
        part(r, R.string.part_filter, levels.filterPercent, levels.filterHours),
        part(r, R.string.part_sensors, levels.sensorsPercent, null),
    )
}

/** Words for what a shortcut does, using the same names the Dreame Home app shows. */
object ShortcutText {
    fun suction(r: Resources, value: Int): String = when (value) {
        0 -> r.getString(R.string.sh_suction_0)
        1 -> r.getString(R.string.sh_suction_1)
        2 -> r.getString(R.string.sh_suction_2)
        3 -> r.getString(R.string.sh_suction_3)
        else -> r.getString(R.string.sh_level, value)
    }

    /**
     * The shortcut stores the water level as 2, 3 or 4. Only 3 ("moist") was checked against the
     * real app; 2 and 4 follow the upstream code, which maps them to the lowest and highest level.
     */
    fun water(r: Resources, value: Int): String = when (value) {
        1, 2 -> r.getString(R.string.sh_water_low)
        3 -> r.getString(R.string.sh_water_mid)
        4 -> r.getString(R.string.sh_water_high)
        else -> r.getString(R.string.sh_level, value)
    }

    fun mode(r: Resources, value: Int): String = when (value) {
        0 -> r.getString(R.string.sh_mode_0)
        1 -> r.getString(R.string.sh_mode_1)
        2 -> r.getString(R.string.sh_mode_2)
        3 -> r.getString(R.string.sh_mode_3)
        else -> r.getString(R.string.sh_mode_n, value)
    }

    private fun rooms(r: Resources, steps: List<ShortcutStep>): String {
        if (steps.any { it.target == -1 }) return r.getString(R.string.sh_whole_house)
        val numbers = steps.filter { it.target >= 0 }.map { it.target }
        val zones = steps.count { it.target == -2 }
        val parts = mutableListOf<String>()
        if (numbers.isNotEmpty()) {
            parts += if (numbers.size == 1) r.getString(R.string.sh_room, numbers[0])
            else r.getString(R.string.sh_rooms, numbers.joinToString(", "))
        }
        if (zones > 0) parts += r.getQuantityString(R.plurals.sh_zones, zones, zones)
        return if (parts.size == 2) r.getString(R.string.sh_and, parts[0], parts[1]) else parts.joinToString("")
    }

    private fun passes(r: Resources, value: Int): String = r.getQuantityString(R.plurals.sh_passes_count, value, value)

    /** Lines for the information window. Settings shared by every step are shown once. */
    fun describe(r: Resources, steps: List<ShortcutStep>): List<Pair<String, String>> {
        if (steps.isEmpty()) return emptyList()
        val lines = mutableListOf(r.getString(R.string.sh_where) to rooms(r, steps))

        fun <T> shared(select: (ShortcutStep) -> T): T? = steps.map(select).distinct().singleOrNull()

        val sharedMode = shared { it.mode }
        val sharedSuction = shared { it.suction }
        val sharedWater = shared { it.water }
        val sharedPasses = shared { it.passes }

        if (sharedMode != null) lines += r.getString(R.string.sh_mode) to mode(r, sharedMode)
        // Suction does not matter for mopping only, and water does not matter for vacuuming only.
        if (sharedSuction != null && sharedMode != 1) lines += r.getString(R.string.sh_suction) to suction(r, sharedSuction)
        if (sharedWater != null && sharedMode != 0) lines += r.getString(R.string.sh_water) to water(r, sharedWater)
        if (sharedPasses != null) lines += r.getString(R.string.sh_passes) to passes(r, sharedPasses)

        if (sharedMode == null || sharedSuction == null || sharedWater == null || sharedPasses == null) {
            lines += r.getString(R.string.sh_varies) to r.getString(R.string.sh_varies_text)
            steps.forEach { step ->
                val where = when (step.target) {
                    -1 -> r.getString(R.string.sh_whole_house)
                    -2 -> r.getString(R.string.sh_zone)
                    else -> r.getString(R.string.sh_room, step.target)
                }
                val parts = mutableListOf(mode(r, step.mode))
                if (step.mode != 1) parts += suction(r, step.suction)
                if (step.mode != 0) parts += water(r, step.water)
                parts += passes(r, step.passes)
                lines += where to parts.joinToString(", ")
            }
        }
        return lines
    }
}
