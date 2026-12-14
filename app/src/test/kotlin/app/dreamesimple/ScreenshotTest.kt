package app.dreamesimple

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.time.Duration
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Draws the real screens on the computer and saves them as PNG files, so the look can be checked without a phone.
 * The folder comes from the `screenshots.dir` system property; without it the test does nothing.
 * All names below are made up.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class ScreenshotTest {
    private val shortcuts = listOf(Shortcut(32, "Camere", false), Shortcut(33, "Soggiorno e cucina", false))
    private fun status(state: Int, charging: Int = 1, minutes: Int = 0, area: Int = 0, error: Int = 0, battery: Int = 96) =
        RobotStatus(state, error, battery, charging, 0, minutes, area, 0)

    private fun shoot(name: String, settings: AppSettings = AppSettings(), content: @Composable () -> Unit) {
        val dir = System.getProperty("screenshots.dir")?.takeIf { it.isNotBlank() } ?: return
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        activity.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                DreameTheme(settings) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Box(Modifier.fillMaxSize()) { content() }
                    }
                }
            }
        }
        val looper = shadowOf(Looper.getMainLooper())
        repeat(5) { looper.idleFor(Duration.ofMillis(100)) }

        val width = 1080
        val height = 2340
        val root = activity.window.decorView
        root.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, width, height)
        repeat(3) { looper.idleFor(Duration.ofMillis(100)) }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        File(dir).mkdirs()
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        controller.pause().stop().destroy()
    }

    private fun robot(state: UiState) = @Composable {
        RobotScreen(state, {}, {}, {}, {}, {}, {}, {}, {})
    }

    private val ready = UiState(
        phase = Phase.READY,
        robotName = "Un robot con un nome molto molto lungo",
        status = status(13, battery = 100),
        shortcuts = shortcuts,
    )

    @Test fun home() = shoot("home", content = robot(ready.copy(robotName = "Robot")))

    @Test fun homeDark() = shoot("home_dark", AppSettings(theme = ThemeMode.DARK), robot(ready))

    @Test fun homeBigText() = shoot("home_big_text", AppSettings(textScale = 1.6f), robot(ready))

    @Test fun homeBusy() = shoot(
        "home_busy",
        content = robot(ready.copy(robotName = "Robot", status = status(8, battery = 100))),
    )

    @Test fun cleaning() = shoot(
        "cleaning",
        content = robot(
            ready.copy(
                robotName = "Robot",
                status = status(97, charging = 2, minutes = 24, area = 18),
                shortcuts = listOf(Shortcut(32, "Camere", true)),
            )
        ),
    )

    @Test fun paused() = shoot(
        "paused",
        content = robot(ready.copy(robotName = "Robot", status = status(3, charging = 2, minutes = 24, area = 18))),
    )

    @Test fun washing() = shoot(
        "washing",
        content = robot(ready.copy(robotName = "Robot", status = status(8, battery = 15))),
    )

    @Test fun checks() = shoot("checks") {
        ChecksScreen(
            ready.copy(
                robotName = "Robot",
                levels = Levels(0, 0, 0, 0, 0, 99, 298, 99, 198, 99, 148, 95),
            ),
            {}, {}, {},
        )
    }

    @Test fun settings() = shoot("settings") { SettingsScreen(AppSettings(), {}, {}, {}, {}) }

    @Test fun login() = shoot("login") { LoginScreen(null, false, null, null) { _, _, _ -> } }

    @Test fun details() = shoot("details") {
        ShortcutDetailsDialog(
            DetailsState(
                Shortcut(32, "Camere", false),
                listOf(ShortcutStep(2, 1, 3, 1, 2), ShortcutStep(9, 1, 3, 1, 2)),
            )
        ) {}
    }

    // The same screens in the other languages, for the README.
    @Test fun homeItalian() = shoot(
        "home_it",
        AppSettings(language = AppLanguage.ITALIAN),
        robot(ready.copy(robotName = "Robot", shortcuts = listOf(Shortcut(32, "Camere", false), Shortcut(33, "Soggiorno e cucina", false)))),
    )

    @Test fun homeEnglish() = shoot(
        "home_en",
        AppSettings(language = AppLanguage.ENGLISH),
        robot(ready.copy(robotName = "Robot", shortcuts = listOf(Shortcut(32, "Bedrooms", false), Shortcut(33, "Living room and kitchen", false)))),
    )

    @Test fun homeFrench() = shoot(
        "home_fr",
        AppSettings(language = AppLanguage.FRENCH),
        robot(ready.copy(robotName = "Robot", shortcuts = listOf(Shortcut(32, "Chambres", false), Shortcut(33, "Salon et cuisine", false)))),
    )

    @Test fun pausedEnglish() = shoot(
        "paused_en",
        AppSettings(language = AppLanguage.ENGLISH),
        robot(ready.copy(robotName = "Robot", status = status(3, charging = 2, minutes = 24, area = 18))),
    )

    @Test fun pausedFrench() = shoot(
        "paused_fr",
        AppSettings(language = AppLanguage.FRENCH),
        robot(ready.copy(robotName = "Robot", status = status(3, charging = 2, minutes = 24, area = 18))),
    )

    @Test fun settingsFrench() = shoot("settings_fr", AppSettings(language = AppLanguage.FRENCH)) {
        SettingsScreen(AppSettings(language = AppLanguage.FRENCH), {}, {}, {}, {})
    }

    @Test fun cleaningEnglish() = shoot(
        "cleaning_en",
        AppSettings(language = AppLanguage.ENGLISH),
        robot(
            ready.copy(
                robotName = "Robot",
                status = status(97, charging = 2, minutes = 24, area = 18),
                shortcuts = listOf(Shortcut(32, "Bedrooms", true), Shortcut(33, "Living room and kitchen", false)),
            )
        ),
    )

    @Test fun settingsEnglish() = shoot("settings_en", AppSettings(language = AppLanguage.ENGLISH)) {
        SettingsScreen(AppSettings(language = AppLanguage.ENGLISH), {}, {}, {}, {})
    }

    @Test fun checksEnglish() = shoot("checks_en", AppSettings(language = AppLanguage.ENGLISH)) {
        ChecksScreen(
            ready.copy(robotName = "Robot", levels = Levels(0, 0, 0, 0, 0, 99, 298, 99, 198, 99, 148, 95)),
            {}, {}, {},
        )
    }
}
