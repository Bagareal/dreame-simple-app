package app.dreamesimple

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import android.content.res.Resources
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The texts of the app in one of its languages. */
fun resourcesIn(language: AppLanguage): Resources =
    RuntimeEnvironment.getApplication().withLanguage(language).resources

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class RobotTextTest {
    private val r = resourcesIn(AppLanguage.ITALIAN)

    private fun status(state: Int?, charging: Int? = 1, error: Int? = 0) =
        RobotStatus(state, error, 90, charging, 0, 0, 0, 0)

    @Test
    fun `the running shortcut is named in the sentence`() {
        assertEquals("Sta pulendo: Camere", RobotText.state(r, 97, "Camere"))
        assertEquals("Sta pulendo", RobotText.state(r, 97, null))
    }

    @Test
    fun `washing and drying are told apart from cleaning`() {
        assertEquals("Sta lavando i panni", RobotText.state(r, 9))
        assertEquals("Sta asciugando i panni", RobotText.state(r, 8))
    }

    @Test
    fun `screens follow what the robot is doing`() {
        assertEquals(RobotText.Mode.CLEANING, RobotText.mode(status(97, charging = 2)))
        assertEquals(RobotText.Mode.PAUSED, RobotText.mode(status(3, charging = 2)))
        assertEquals(RobotText.Mode.RETURNING, RobotText.mode(status(5, charging = 5)))
        assertEquals(RobotText.Mode.HOME, RobotText.mode(status(13)))
        assertEquals(RobotText.Mode.HOME, RobotText.mode(status(8)))
        assertEquals(RobotText.Mode.HOME, RobotText.mode(null))
    }

    @Test
    fun `a robot stopped away from its dock offers the way back`() {
        assertEquals(RobotText.Mode.STOPPED_AWAY, RobotText.mode(status(2, charging = 2)))
        assertEquals(RobotText.Mode.HOME, RobotText.mode(status(2, charging = 1)))
    }

    @Test
    fun `shortcuts can start only from the dock, whatever the error code says`() {
        assertTrue(RobotText.isReady(status(13)))
        assertTrue(RobotText.isReady(status(6)))
        assertFalse(RobotText.isReady(status(8)))
        assertFalse(RobotText.isReady(status(9)))
        assertFalse(RobotText.isReady(status(2, charging = 2)))
        assertTrue(RobotText.isReady(status(13, error = 68)))
        assertFalse(RobotText.isReady(null))
    }

    @Test
    fun `minutes and area read naturally`() {
        assertEquals("1 minuto", RobotText.minutes(r, 1))
        assertEquals("24 minuti", RobotText.minutes(r, 24))
        assertEquals("18 m²", RobotText.area(r, 18))
        assertEquals("-", RobotText.area(r, null))
        assertEquals("24 minutes", RobotText.minutes(resourcesIn(AppLanguage.FRENCH), 24))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class ShortcutTextTest {
    private val r = resourcesIn(AppLanguage.ITALIAN)
    private fun step(target: Int, suction: Int = 1, water: Int = 3, passes: Int = 1, mode: Int = 2) =
        ShortcutStep(target, suction, water, passes, mode)

    private fun describe(vararg steps: ShortcutStep) = ShortcutText.describe(r, steps.toList()).toMap()

    @Test
    fun `settings shared by all steps are shown once with the words of the original app`() {
        val lines = describe(step(2), step(9), step(1), step(7))
        assertEquals("Stanze 2, 9, 1, 7", lines["Dove"])
        assertEquals("Aspirazione e lavaggio mocio", lines["Modalità"])
        assertEquals("Standard", lines["Aspirazione"])
        assertEquals("Umido", lines["Acqua"])
        assertEquals("1 passaggio", lines["Passaggi"])
    }

    @Test
    fun `the strong suction and two passes of the day zone`() {
        val lines = describe(step(3, suction = 2, passes = 2), step(5, suction = 2, passes = 2))
        assertEquals("Intensiva", lines["Aspirazione"])
        assertEquals("2 passaggi", lines["Passaggi"])
    }

    @Test
    fun `a vacuum only shortcut does not talk about water`() {
        val lines = describe(step(2, mode = 0), step(9, mode = 0))
        assertEquals("Aspira", lines["Modalità"])
        assertFalse(lines.containsKey("Acqua"))
    }

    @Test
    fun `steps that differ are listed one by one`() {
        val lines = ShortcutText.describe(r, listOf(step(1, suction = 1), step(2, suction = 3)))
        assertTrue(lines.any { it.first == "Stanza 2" && it.second.contains("Massima") })
    }

    @Test
    fun `the whole house and a single room read well`() {
        assertEquals("Tutta la casa", describe(step(-1))["Dove"])
        assertEquals("Stanza 4", describe(step(4))["Dove"])
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class LevelTextTest {
    private val r = resourcesIn(AppLanguage.ITALIAN)
    private fun levels(
        clean: Int? = 0, dirty: Int? = 0, bag: Int? = 0, detergent: Int? = 0, warning: Int? = 0,
    ) = Levels(clean, dirty, bag, detergent, warning, 99, 298, 99, 198, 99, 148, 95)

    @Test
    fun `everything fine reads as fine`() {
        val lines = LevelText.lines(r, levels())
        assertEquals(4, lines.size)
        assertTrue(lines.all { it.tone == LevelText.Tone.GOOD })
    }

    @Test
    fun `low water and a full dirty tank are warnings`() {
        val lines = LevelText.lines(r, levels(clean = 2, dirty = 1, warning = 5))
        assertEquals("Da riempire", lines[0].value)
        assertEquals(LevelText.Tone.WARNING, lines[1].tone)
        assertEquals("Avviso", lines.last().label)
    }

    @Test
    fun `wear shows hours and percent`() {
        val parts = LevelText.parts(r, levels())
        assertEquals("Ancora circa 298 ore (99%)", parts[0].value)
        assertEquals("95% rimasto", parts[3].value)
    }
}

/** Every text must exist in every language, and the three languages must really differ. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class TranslationsTest {
    private val namesOf = { folder: String ->
        val file = java.io.File("src/main/res/$folder/strings.xml")
        Regex("""<(string|plurals) name="([a-z0-9_]+)"""").findAll(file.readText()).map { it.groupValues[2] }.toSet()
    }

    @Test
    fun `italian and french have every text that english has`() {
        val english = namesOf("values")
        assertTrue(english.size > 100)
        assertEquals(emptySet<String>(), english - namesOf("values-it"))
        assertEquals(emptySet<String>(), english - namesOf("values-fr"))
        assertEquals(emptySet<String>(), namesOf("values-it") - english)
        assertEquals(emptySet<String>(), namesOf("values-fr") - english)
    }

    @Test
    fun `each language shows its own words`() {
        fun status(language: AppLanguage) = RobotText.state(resourcesIn(language), 3)
        assertEquals("In pausa", status(AppLanguage.ITALIAN))
        assertEquals("Paused", status(AppLanguage.ENGLISH))
        assertEquals("En pause", status(AppLanguage.FRENCH))
    }

    @Test
    fun `plurals follow each language`() {
        val english = resourcesIn(AppLanguage.ENGLISH)
        assertEquals("1 minute", RobotText.minutes(english, 1))
        assertEquals("24 minutes", RobotText.minutes(english, 24))
        assertEquals("2 passes", english.getQuantityString(R.plurals.sh_passes_count, 2, 2))
        assertEquals("2 passaggi", resourcesIn(AppLanguage.ITALIAN).getQuantityString(R.plurals.sh_passes_count, 2, 2))
    }

    @Test
    fun `a text with a placeholder keeps it in every language`() {
        for (language in listOf(AppLanguage.ITALIAN, AppLanguage.ENGLISH, AppLanguage.FRENCH)) {
            val r = resourcesIn(language)
            assertTrue(r.getString(R.string.st_97_named, "X").contains("X"))
            assertTrue(r.getString(R.string.start_message, "X").contains("X"))
            assertTrue(r.getString(R.string.battery_pill, 96).contains("96"))
        }
    }
}
