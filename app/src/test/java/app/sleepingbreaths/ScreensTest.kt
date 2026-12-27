package app.sleepingbreaths

import android.app.Application
import android.content.res.Configuration
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

private const val PHONE = "w390dp-h844dp-xhdpi"

/** Walks through the app like a person would, and leaves pictures in build/screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = PHONE)
class ScreensTest {
    @get:Rule val compose = createComposeRule()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val cat = Pet("Minou", isCat = true)

    private fun picture(name: String) = compose.onNode(isRoot()).captureRoboImage("build/screens/$name.png")

    private fun fill(vararg rates: Int) = Store(app).use { s ->
        s.save(cat)
        val now = System.currentTimeMillis()
        rates.reversed().forEachIndexed { i, r -> s.save(Reading(cat.id, now - i * 86_400_000L - 3_600_000L, r, r / 2, 30)) }
    }

    private val month = intArrayOf(21, 22, 20, 23, 22, 24, 21, 22, 25, 23, 22, 24, 26, 23, 25, 24, 27, 26, 25, 28, 27, 29, 33, 31, 27, 26, 25, 24)

    @Test
    fun firstStartThenACount() {
        val model = AppModel(app)
        compose.setContent { App(model) }
        picture("1-welcome")
        compose.onNodeWithText("Begin").performClick()
        compose.onNodeWithText("Type your pet's name.").assertExists()
        compose.onNodeWithText("Choose cat or dog.").assertExists()
        assertEquals("nothing is saved until the form is complete", 0, model.pets.size)
        picture("1b-missing")
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Minou")
        compose.onNodeWithText("Cat").performClick()
        compose.onNodeWithText("Female").performClick()
        picture("1c-filled")
        compose.onNodeWithText("Begin").performClick()
        assertEquals(true, model.pets.single().isFemale)
        picture("2-empty")
        compose.onNodeWithText("Count breaths").performClick()
        picture("3-ready")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Start").performClick()
        compose.mainClock.advanceTimeBy(100)
        repeat(3) {
            android.os.SystemClock.sleep(700)
            compose.onNodeWithContentDescription("Tap at every breath").performTouchInput { down(center); up() }
            compose.mainClock.advanceTimeBy(100)
        }
        assertEquals(3, model.breaths)
        picture("4-counting")
        compose.onNodeWithText("Take back a tap").performClick()
        compose.mainClock.advanceTimeBy(100)
        assertEquals("the button must not count as a breath", 2, model.breaths)
        android.os.SystemClock.sleep(30_000)
        compose.mainClock.advanceTimeBy(200)
        compose.mainClock.autoAdvance = true
        assertEquals(4, model.result?.perMinute)
        picture("5-result")
        compose.onNodeWithText("This is very low", substring = true).assertExists()
        compose.onNodeWithText("not above your limit", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithText("History").assertExists()
    }

    @Test
    fun homeWithAMonth() {
        fill(*month)
        val model = AppModel(app)
        var links: (String) -> Unit = {}
        compose.setContent {
            CompositionLocalProvider(LocalUriHandler provides object : UriHandler { override fun openUri(uri: String) = links(uri) }) { App(model) }
        }
        picture("6-home")
        compose.onNodeWithText("No backup saved yet.").assertExists()
        compose.onNodeWithText("Add a past count").performClick()
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("350")
        compose.onNodeWithText("Enter a number from 1 to 300.").assertExists()
        picture("7-type")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithContentDescription("More").performClick()
        picture("8-more")
        compose.onNodeWithContentDescription("A sphynx cat lying on a blanket").performScrollTo()
        compose.onNodeWithText("Dedicated to Glasha", substring = true).performScrollTo()
        picture("8b-dedication")
        var opened = ""
        links = { opened = it }
        compose.onNodeWithText("Privacy policy").performScrollTo().performClick()
        assertEquals("https://unimexes2.github.io/sleeping-breaths/privacy.html", opened)
        compose.onNodeWithText("Pets").performScrollTo()
        compose.onNodeWithText("Minou").performClick()
        compose.onNodeWithText("Delete Minou").performClick()
        compose.onNodeWithText("28 counts will be deleted too. This can't be undone.").assertExists()
        compose.onNodeWithText("Keep").performClick()
        assertEquals(28, model.readings.size)
    }

    /** The pictures for the store page: real screens with believable numbers. */
    @Test
    fun storePictures() {
        fill(*month)
        val model = AppModel(app)
        compose.setContent { App(model) }
        picture("store-home")
        model.open(Screen.Count)
        picture("store-ready")
        model.startCount(0)
        for (i in 1..11) model.tap(i * 2_600L)
        model.finishCount()
        compose.onNodeWithText("11 breaths in 30 seconds", substring = true).assertExists()
        assertEquals(22, model.result?.perMinute)
        picture("store-result")
        model.startCount(0)
        for (i in 1..17) model.tap(i * 1_500L)
        model.finishCount()
        assertEquals(34, model.result?.perMinute)
        picture("store-high")
    }

    @Test
    @Config(qualifiers = "fr-rFR-w390dp-h844dp-night-xhdpi")
    fun frenchAtNight() {
        fill(*month, 34)
        val model = AppModel(app)
        compose.setContent { App(model) }
        picture("9-home-fr-night")
        model.open(Screen.More)
        compose.onNodeWithContentDescription("Un chat sphynx couché sur un plaid").performScrollTo()
        compose.onNodeWithText("Dédiée à Glasha", substring = true).performScrollTo()
        picture("9b-dedication-fr-night")
        model.back()
        model.open(Screen.Count)
        picture("10-ready-fr")
        model.startCount(0)
        for (i in 1..17) model.tap(i * 1_500L)
        model.finishCount()
        picture("11-result-high-fr")
    }

    @Test
    @Config(qualifiers = "fr-rFR-w320dp-h568dp-xhdpi", fontScale = 1.5f)
    fun smallPhoneBigText() {
        fill(*month)
        val model = AppModel(app)
        compose.setContent { App(model) }
        picture("12-home-small")
        model.open(Screen.Count)
        picture("13-ready-small")
        model.startCount(0)
        for (i in 1..17) model.tap(i * 1_500L)
        model.finishCount()
        picture("14-result-small")
        // The warning must start on screen, not hide below the buttons, even on a small phone with large text.
        val warning = compose.onNodeWithText("C'est au-dessus", substring = true).fetchSemanticsNode()
        val shown = warning.boundsInRoot.height / warning.size.height
        assertTrue("only ${(shown * 100).toInt()}% of the warning is visible", shown > 0.7f)
        model.back(); model.open(Screen.More)
        picture("15-more-small")
    }

    @Test
    @Config(qualifiers = "fr-rFR-w320dp-h568dp-xhdpi", fontScale = 1.5f)
    fun smallPhoneFirstStart() {
        val model = AppModel(app)
        compose.setContent { App(model) }
        picture("17-welcome-small")
        model.save(cat)
        picture("18-empty-small")
    }

    @Test
    fun oldAdviceDoesNotStayOnHome() {
        val hour = 3_600_000L
        Store(app).use { s -> s.save(cat); s.save(Reading(cat.id, System.currentTimeMillis() - 72 * hour, 34, 17, 30)) }
        val model = AppModel(app)
        compose.setContent { App(model) }
        compose.onNodeWithText("This was above your limit of 30.").assertExists()
        compose.onNodeWithText("next two hours", substring = true).assertDoesNotExist()
        picture("19-home-old-high")
        compose.runOnIdle { model.save(Reading(cat.id, System.currentTimeMillis() - hour, 34, 17, 30)) }
        compose.onNodeWithText("next two hours", substring = true).assertExists()
    }

    @Test
    @Config(qualifiers = "es-rES-w360dp-h806dp-xhdpi")
    fun spanish() {
        val model = AppModel(app)
        compose.setContent { App(model) }
        picture("20-welcome-es")
        model.save(cat)
        model.open(Screen.Count)
        picture("21-ready-es")
        model.startCount(0)
        for (i in 1..17) model.tap(i * 1_500L)
        model.finishCount()
        picture("22-high-es")
        model.back()
        picture("23-home-es")
        model.open(Screen.More)
        picture("24-more-es")
        model.back(); model.open(Screen.EditReading(null))
        picture("25-past-es")
    }

    private fun walk(name: String) {
        fill(*month, 34)
        val model = AppModel(app)
        compose.setContent { App(model) }
        picture("lang-$name-1-home")
        model.open(Screen.Count)
        picture("lang-$name-2-ready")
        model.startCount(0)
        for (i in 1..2) model.tap(i * 1_500L)
        model.finishCount()
        picture("lang-$name-3-low")
        model.back(); model.open(Screen.More)
        picture("lang-$name-4-more")
        model.back(); model.open(Screen.EditReading(null))
        picture("lang-$name-5-past")
    }

    @Test
    fun aDogGetsTheDogPicture() {
        val model = AppModel(app)
        model.save(Pet("Rex", false))
        compose.setContent { App(model) }
        model.open(Screen.Count)
        picture("26-ready-dog")
    }

    @Test
    fun aPetCanBeDeletedFromTheList() {
        fill(*month)
        val model = AppModel(app)
        model.save(Pet("Rex", false, 35, isFemale = false))
        model.save(cat.copy(isFemale = true))
        compose.setContent { App(model) }
        model.open(Screen.More)
        compose.onNodeWithText("Cat · Female · limit 30").assertExists()
        picture("31-pets")
        compose.onNodeWithContentDescription("Delete Minou").performClick()
        compose.onNodeWithText("28 counts will be deleted too. This can't be undone.").assertExists()
        compose.onNode(isDialog()).captureRoboImage("build/screens/32-ask.png")
        compose.onNodeWithText("Keep").performClick()
        assertEquals(2, model.pets.size)
        compose.onNodeWithContentDescription("Delete Minou").performClick()
        compose.onNode(hasText("Delete") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(listOf("Rex"), model.pets.map { it.name })
        assertEquals("Rex", model.pet?.name)
        compose.onNodeWithText("Minou").assertDoesNotExist()
        compose.onNodeWithText("Rex").performClick()
        picture("33-edit")
    }

    @Test
    fun nightModeStaysOn() {
        fill(*month)
        val model = AppModel(app)
        compose.setContent { App(model) }
        compose.onNodeWithContentDescription("Night mode").performClick()
        assertTrue(model.night)
        picture("28-home-night")
        assertTrue("remembered after closing the app", AppModel(app).night)
        model.open(Screen.EditReading(null))
        compose.onNodeWithText("Today").performClick()
        val dialog = ShadowDialog.getLatestDialog()
        assertEquals("the date window is dark too", Configuration.UI_MODE_NIGHT_YES, dialog.context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK)
        dialog.dismiss()
        model.back(); model.open(Screen.More)
        compose.onNodeWithText("Night mode").performScrollTo()
        picture("29-more-night")
        compose.onNodeWithText("Night mode").performClick()
        assertTrue(!model.night)
        picture("30-more-day")
    }

    /** Two digits once broke onto two lines in Arabic. */
    @Test
    @Config(qualifiers = "ar-rEG-ldrtl-w360dp-h806dp-xhdpi")
    fun bigNumberStaysOnOneLine() {
        fill(128)
        val model = AppModel(app)
        compose.setContent { App(model) }
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onAllNodesWithText("١٢٨", useUnmergedTree = true).onFirst().performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val number = layouts.single()
        assertEquals("one line", 1, number.lineCount)
        assertEquals("no digit is lost", 3, number.getLineEnd(0, visibleEnd = true))
        assertTrue("nothing is cut off", number.getLineRight(0) - number.getLineLeft(0) <= number.size.width + 1)
        picture("27-number-ar")
    }

    @Test @Config(qualifiers = "ja-rJP-w360dp-h806dp-xhdpi") fun japanese() = walk("ja")
    @Test @Config(qualifiers = "b+zh+Hans+CN-w360dp-h806dp-xhdpi") fun chinese() = walk("zh")
    @Test @Config(qualifiers = "b+zh+Hant+TW-w360dp-h806dp-xhdpi") fun traditionalChinese() = walk("zh-Hant")
    @Test @Config(qualifiers = "hi-rIN-w360dp-h806dp-xhdpi") fun hindi() = walk("hi")
    @Test @Config(qualifiers = "ar-rEG-ldrtl-w360dp-h806dp-xhdpi") fun arabic() = walk("ar")
    @Test @Config(qualifiers = "de-rDE-w360dp-h806dp-xhdpi") fun german() = walk("de")
    @Test @Config(qualifiers = "ru-rRU-w360dp-h806dp-xhdpi") fun russian() = walk("ru")

    /** Every language must be found by phones set to it, and every plural must work for every kind of number. */
    @Test
    fun everyLanguageIsUsed() {
        val english = app.getString(R.string.welcome)
        val seen = HashSet<String>()
        for (tag in listOf("ar", "de", "es", "fr", "hi", "id", "it", "ja", "ko", "nl", "pl", "pt-BR", "ru", "tr", "uk", "vi", "zh-CN", "zh-TW", "zh-HK")) {
            val there = app.createConfigurationContext(android.content.res.Configuration().apply { setLocale(java.util.Locale.forLanguageTag(tag)) }).resources
            val welcome = there.getString(R.string.welcome)
            assertTrue("$tag shows English", welcome != english)
            if (tag != "zh-HK") assertTrue("$tag shows another language", seen.add(welcome))
            for (n in listOf(0, 1, 2, 3, 5, 11, 21, 22, 25, 100)) {
                for (plural in listOf(R.plurals.delete_pet_text, R.plurals.backup_saved, R.plurals.restored)) assertTrue(there.getQuantityString(plural, n, n).isNotBlank())
                assertTrue(there.getQuantityString(R.plurals.how_counted, n, n, 30).isNotBlank())
                assertTrue(there.getQuantityString(R.plurals.chart_summary, n, n, 20, 30).isNotBlank())
            }
        }
        assertEquals(18, seen.size)
        assertEquals("and can be chosen in the app", 19, LANGUAGES.size)
    }

    @Test
    fun icon() {
        compose.setContent {
            Row {
                Image(painterResource(R.drawable.ic_photo), null, Modifier.size(180.dp))
                Image(painterResource(R.drawable.ic_mono), null, Modifier.size(180.dp).background(Color(0xFFD9E3FA)))
            }
        }
        picture("16-icon")
    }
}
