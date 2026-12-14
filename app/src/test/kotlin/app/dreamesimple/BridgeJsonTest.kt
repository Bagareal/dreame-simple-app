package app.dreamesimple

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BridgeJsonTest {
    @Test
    fun `status with a missing value keeps it as null`() {
        val result = BridgeJson.status(
            """{"ok": true, "state": 13, "error": 0, "battery": 100, "charging": 1, "status": 14,
               "cleaning_time": 0, "cleaned_area": null, "task_status": 0}"""
        ) as ApiResult.Ok
        assertEquals(13, result.value.state)
        assertEquals(100, result.value.battery)
        assertNull(result.value.cleanedArea)
    }

    @Test
    fun `errors from the bridge become reasons`() {
        assertEquals(Failure.WRONG_CREDENTIALS, (BridgeJson.login("""{"ok": false, "error": "wrong_credentials"}""") as ApiResult.Failed).reason)
        assertEquals(Failure.UNREACHABLE, (BridgeJson.status("""{"ok": false, "error": "unreachable"}""") as ApiResult.Failed).reason)
        assertEquals(Failure.REJECTED, (BridgeJson.command("""{"ok": false, "error": "rejected", "code": -1}""") as ApiResult.Failed).reason)
    }

    @Test
    fun `text that is not json is a plain failure`() {
        assertTrue(BridgeJson.status("not json") is ApiResult.Failed)
    }

    @Test
    fun `shortcuts and steps are read`() {
        val shortcuts = (BridgeJson.shortcuts(
            """{"ok": true, "shortcuts": [{"id": 32, "name": "Camere", "running": true}]}"""
        ) as ApiResult.Ok).value
        assertEquals(Shortcut(32, "Camere", true), shortcuts[0])

        val steps = (BridgeJson.steps(
            """{"ok": true, "steps": [{"target": 2, "suction": 1, "water": 3, "passes": 1, "mode": 2}]}"""
        ) as ApiResult.Ok).value
        assertEquals(ShortcutStep(2, 1, 3, 1, 2), steps[0])
    }

    @Test
    fun `login gives the name and no ids`() {
        val info = (BridgeJson.login("""{"ok": true, "name": "Robot", "model": "m", "online": true}""") as ApiResult.Ok).value
        assertEquals(RobotInfo("Robot", "m"), info)
    }
}
