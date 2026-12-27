package app.sleepingbreaths

import android.app.Application
import android.app.LocaleManager
import android.os.LocaleList
import android.view.View
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class LanguageTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()

    private fun openMore() {
        compose.onNodeWithText("Your pet's name").performClick()
        compose.runOnIdle { androidx.lifecycle.ViewModelProvider(compose.activity)[AppModel::class.java].run { save(Pet("Minou", true)); open(Screen.More) } }
    }

    /** Before Android 13 the app has to do all of it itself. */
    @Test
    @Config(sdk = [30], fontScale = 1.3f)
    fun aLanguageCanBeChosenOnAnOlderPhone() {
        openMore()
        compose.onNodeWithText("Same as the phone").performScrollTo().performClick()
        compose.onNode(isDialog()).captureRoboImage("build/screens/34-languages.png")
        compose.onNodeWithText("العربية").performScrollTo().performClick()
        compose.onNodeWithText("اللغة").performScrollTo().assertExists()
        compose.onRoot().captureRoboImage("build/screens/35-more-ar.png")
        compose.runOnIdle {
            assertEquals(View.LAYOUT_DIRECTION_RTL, compose.activity.window.decorView.layoutDirection)
            assertEquals("the text size of the phone is kept", 1.3f, compose.activity.resources.configuration.fontScale)
            assertEquals("the date window follows", "ar", Locale.getDefault().language)
        }
        compose.onNodeWithText("العربية").performClick()
        compose.onNodeWithText("مثل لغة الهاتف").performScrollTo().performClick()
        compose.onNodeWithText("Same as the phone").performScrollTo().assertExists()
        compose.runOnIdle {
            assertEquals(View.LAYOUT_DIRECTION_LTR, compose.activity.window.decorView.layoutDirection)
            assertEquals("en", Locale.getDefault().language)
        }
    }

    @Test
    fun fromAndroid13OnAndroidRemembersTheLanguage() {
        openMore()
        compose.onNodeWithText("Same as the phone").performScrollTo().performClick()
        compose.onNodeWithText("Français").performScrollTo().performClick()
        val android = app.getSystemService(LocaleManager::class.java)
        assertEquals("fr", android.applicationLocales.toLanguageTags())
        app.chooseLanguage(null)
        assertEquals(LocaleList.getEmptyLocaleList(), android.applicationLocales)
    }

    @Test
    fun aChoiceFromBeforeTheUpdateToAndroid13IsKept() {
        app.getSharedPreferences("settings", 0).edit().putString("language", "ja").commit()
        app.handLanguageToAndroid()
        assertEquals("ja", app.chosenLanguage())
        app.chooseLanguage(null)
        app.handLanguageToAndroid()
        assertNull("handed over only once", app.chosenLanguage())
    }

    @Test
    fun tagsFromAndroidAreRecognised() {
        val tags = mapOf("pt-BR" to "pt", "zh-TW" to "zh-Hant", "zh-Hant-HK" to "zh-Hant", "zh-CN" to "zh", "zh" to "zh", "in" to "id", "id-ID" to "id", "sv" to null)
        for ((theirs, ours) in tags) assertEquals(theirs, ours, knownTag(Locale.forLanguageTag(theirs)))
        for ((tag) in LANGUAGES) assertEquals(tag, knownTag(Locale.forLanguageTag(tag)))
    }
}
