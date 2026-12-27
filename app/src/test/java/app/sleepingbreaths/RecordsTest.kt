package app.sleepingbreaths

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RecordsTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val cat = Pet("Minou", isCat = true)
    private val dog = Pet("Rex", isCat = false, limit = 35, isFemale = false)

    private fun <T> store(work: Store.() -> T) = Store(app).use(work)

    // --- Counting ---

    /** One such count used to make every later backup fail. */
    @Test
    fun theFastestTappingCanStillBeBackedUp() {
        store { save(cat) }
        val model = AppModel(app)
        model.startCount(0)
        for (at in 0L until 30_000L step Counter.BOUNCE_MS) model.tap(at)
        model.finishCount()
        assertEquals(POSSIBLE_RATES.last, model.result?.perMinute)
        val all = store { everything() }
        assertEquals(all, Backup.read(all.write()))
    }

    /** Undo used to crash here: the count had no pet to come back to. */
    @Test
    fun deletingAPetTakesAwayTheUndoOfItsCountsOnly() {
        store { save(cat); save(dog); save(Reading(cat.id, 1_000, 20)); save(Reading(dog.id, 1_000, 20)) }
        val model = AppModel(app)
        model.show(cat); model.delete(model.readings.single())
        model.delete(dog)
        assertNotNull(model.message?.undo)
        model.delete(cat)
        assertNull(model.message)
    }

    @Test
    fun ratesAreScaledToAMinute() {
        assertEquals(22, perMinute(11, 30))
        assertEquals(27, perMinute(27, 60))
    }

    @Test
    fun aCounterIgnoresBouncesAndLateTaps() {
        val counter = Counter(30, startedAt = 1_000)
        assertTrue(counter.tap(2_000))
        assertFalse(counter.tap(2_100))
        assertTrue(counter.tap(4_000))
        assertFalse(counter.tap(31_000))
        assertEquals(2, counter.breaths)
        counter.takeBack()
        assertEquals(1, counter.breaths)
        assertTrue(counter.isOver(31_000))
        assertFalse(counter.isOver(30_999))
    }

    @Test
    fun aFinishedCountIsSavedBeforeAnyoneTapsDone() {
        store { save(cat) }
        val model = AppModel(app)
        model.startCount(0)
        for (i in 1..12) model.tap(i * 2_000L)
        model.finishCount()
        assertEquals(listOf(24), store { readings(cat.id) }.map { it.perMinute })
        assertEquals(24, model.result?.perMinute)
    }

    @Test
    fun emptyOrInterruptedCountsAreNotSaved() {
        store { save(cat) }
        val model = AppModel(app)
        model.startCount(0)
        model.finishCount()
        assertNull(model.result)
        model.startCount(0)
        model.tap(1_000)
        model.interruptCount()
        model.finishCount()
        assertEquals(emptyList<Reading>(), store { readings(cat.id) })
    }

    @Test
    fun aMiscountIsOnlyReplacedOnceTheNewCountIsSaved() {
        store { save(cat) }
        val model = AppModel(app)
        fun count(taps: Int, replace: Reading? = null) { model.startCount(0, replace); for (i in 1..taps) model.tap(i * 1_000L) }
        fun saved() = store { readings(cat.id) }.map { it.perMinute }.sorted()
        count(4); model.finishCount()
        val wrong = model.result!!

        count(3, wrong); model.stopCount()
        assertEquals("stopping keeps the earlier count", listOf(8), saved())
        count(3, wrong); model.interruptCount()
        assertEquals("leaving the app keeps it", listOf(8), saved())
        count(0, wrong); model.finishCount()
        assertEquals("a count without taps keeps it", listOf(8), saved())
        count(12); model.finishCount()
        assertEquals("a normal count adds to it", listOf(8, 24), saved())
        count(13, wrong); model.finishCount()
        assertEquals(listOf(24, 26), saved())
        model.message!!.undo!!()
        assertEquals("undo brings it back", listOf(8, 24, 26), saved())
    }

    @Test
    fun slowBreathingIsNormalForASleepingDogButNotForACat() {
        assertTrue(8 < cat.suspiciouslyLow)
        assertFalse(8 < dog.suspiciouslyLow)
        assertTrue(4 < dog.suspiciouslyLow)
    }

    // --- Keeping records ---

    @Test
    fun recordsSurviveClosingTheApp() {
        val counted = Reading(cat.id, 5_000, 24, 12, 30)
        val typed = Reading(cat.id, 9_000, 28)
        store { save(cat); save(counted); save(typed) }
        assertEquals(listOf(cat), store { pets() })
        assertEquals(listOf(typed, counted), store { readings(cat.id) })
    }

    @Test
    fun editingAPetKeepsItsCounts() {
        val reading = Reading(cat.id, 5_000, 24)
        store { save(cat); save(reading); save(cat.copy(name = "Minette", limit = 28, isFemale = true)) }
        assertEquals(cat.copy(name = "Minette", limit = 28, isFemale = true), store { pets() }.single())
        assertEquals(listOf(reading), store { readings(cat.id) })
    }

    @Test
    fun deletingOnePetLeavesTheOther() {
        val kept = Reading(dog.id, 1, 20)
        store { save(cat); save(dog); save(Reading(cat.id, 1, 24)); save(kept); delete(cat) }
        assertEquals(listOf(dog), store { pets() })
        assertEquals(listOf(kept), store { readings(dog.id) })
        assertEquals(emptyList<Reading>(), store { readings(cat.id) })
    }

    @Test
    fun aDeletedCountCanBeBroughtBack() {
        val reading = Reading(cat.id, 5_000, 24, 12, 30)
        store { save(cat); save(reading) }
        val model = AppModel(app)
        model.delete(reading)
        assertEquals(emptyList<Reading>(), model.readings)
        model.message!!.undo!!()
        assertEquals(listOf(reading), store { readings(cat.id) })
    }

    /** The tables exactly as versions 1.0.0 to 1.0.2 made them. */
    @Test
    fun recordsFromTheFirstVersionsSurviveTheUpdate() {
        app.openOrCreateDatabase("breaths.db", Context.MODE_PRIVATE, null).use { db ->
            db.execSQL("CREATE TABLE pet(id TEXT PRIMARY KEY NOT NULL, name TEXT NOT NULL, is_cat INTEGER NOT NULL, rate_limit INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE reading(id TEXT PRIMARY KEY NOT NULL, pet TEXT NOT NULL REFERENCES pet(id), at INTEGER NOT NULL, per_minute INTEGER NOT NULL, breaths INTEGER, seconds INTEGER)")
            db.execSQL("CREATE INDEX reading_by_pet ON reading(pet, at)")
            db.execSQL("INSERT INTO pet VALUES('a', 'Minou', 1, 28), ('b', 'Rex', 0, 35)")
            db.execSQL("INSERT INTO reading VALUES('r1', 'a', 5000, 24, 12, 30), ('r2', 'b', 9000, 41, NULL, NULL)")
            db.version = 1
        }
        val old = Backup(
            listOf(Pet("Minou", true, 28, null, "a"), Pet("Rex", false, 35, null, "b")),
            listOf(Reading("a", 5_000, 24, 12, 30, "r1"), Reading("b", 9_000, 41, null, null, "r2")),
        )
        assertEquals(old, store { everything() })
        store { save(old.pets[0].copy(isFemale = true)) }
        assertEquals(listOf(true, null), store { pets() }.map { it.isFemale })
        assertEquals(old.readings, store { everything() }.readings)
    }

    // --- Backup ---

    private val full = Backup(listOf(cat, dog), listOf(Reading(cat.id, 1_700_000_000_123, 24, 12, 30), Reading(dog.id, 1_700_000_500_000, 41)))

    @Test
    fun aBackupComesBackExactly() = assertEquals(full, Backup.read(full.write()))

    @Test
    fun aBackupFromBeforeSexWasAskedStillOpens() {
        val old = full.write().lines().filterNot { "\"sex\"" in it }.joinToString("\n")
        assertTrue(old != full.write())
        assertEquals(listOf(cat, dog.copy(isFemale = null)), Backup.read(old).pets)
    }

    @Test
    fun restoringOnANewPhoneBringsEverythingBack() {
        assertEquals(2, store { merge(full) })
        assertEquals(full, store { everything() })
    }

    @Test
    fun restoringNeverOverwritesOrDuplicates() {
        val edited = full.readings[0].copy(perMinute = 26, breaths = null, seconds = null)
        store { save(cat.copy(limit = 25)); save(edited) }
        assertEquals(1, store { merge(full) })
        assertEquals(0, store { merge(full) })
        assertEquals(listOf(edited), store { readings(cat.id) })
        assertEquals(25, store { pets() }.first { it.id == cat.id }.limit)
    }

    @Test
    fun badFilesAreRefused() {
        val good = full.write()
        for (bad in listOf("", "hello", "{}", "[]", good.dropLast(40), good.replace("sleeping-breaths", "other"), good.replace("\"breathsPerMinute\": 41", "\"breathsPerMinute\": -3")))
            assertThrows(NotABackup::class.java) { Backup.read(bad) }
        assertThrows(NewerBackup::class.java) { Backup.read(good.replace("\"version\": 1", "\"version\": 2")) }
    }

    @Test
    fun savingAndOpeningABackupFileWorks() {
        store { merge(full) }
        val file = File(app.cacheDir, "backup.json")
        val model = AppModel(app)
        model.saveBackup(Uri.fromFile(file)); model.waitForWork()
        assertEquals(R.plurals.backup_saved, model.message!!.plural)
        assertEquals(2, model.message!!.count)
        assertNotNull(model.lastBackup)

        model.delete(cat); model.delete(dog)
        assertNull(model.pet)
        model.restoreBackup(Uri.fromFile(file)); model.waitForWork()
        assertEquals(full, store { everything() })
        assertNotNull(model.pet)

        file.writeText("broken")
        model.restoreBackup(Uri.fromFile(file)); model.waitForWork()
        assertEquals(R.string.not_a_backup, model.message!!.text)
        assertEquals(full, store { everything() })
    }

    private fun AppModel.waitForWork() {
        val end = System.currentTimeMillis() + 10_000
        while (busy && System.currentTimeMillis() < end) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(5) }
        assertFalse(busy)
    }

    // --- Promises ---

    @Test
    fun theAppAsksForNoPermissions() {
        val asked = app.packageManager.getPackageInfo(app.packageName, android.content.pm.PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty()
        assertEquals(emptyList<String>(), asked.filterNot { it.startsWith(app.packageName) })
    }
}
