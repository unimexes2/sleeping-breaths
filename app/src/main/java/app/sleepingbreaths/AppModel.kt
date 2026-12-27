package app.sleepingbreaths

import android.app.Application
import android.app.UiModeManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Screen {
    data object Home : Screen
    data object Count : Screen
    data object More : Screen
    /** null adds a new pet. */
    data class EditPet(val pet: Pet?) : Screen
    /** null types in a new number. */
    data class EditReading(val reading: Reading?) : Screen
}

/** [undo] brings back a count of the pet [undoFor]. */
class Message(@param:StringRes val text: Int, val undo: (() -> Unit)? = null, val undoFor: String? = null, @param:PluralsRes val plural: Int = 0, val count: Int = 0)

class AppModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    private val settings = app.getSharedPreferences("settings", 0)

    private val screens = mutableStateListOf<Screen>(Screen.Home)
    val screen get() = screens.last()

    var pets by mutableStateOf(store.pets())
        private set
    var pet by mutableStateOf(pets.find { it.id == settings.getString("pet", null) } ?: pets.firstOrNull())
        private set
    var readings by mutableStateOf(pet?.let { store.readings(it.id) }.orEmpty())
        private set
    var message by mutableStateOf<Message?>(null)
    var lastBackup by mutableStateOf(settings.getLong("lastBackup", 0).takeIf { it > 0 })
        private set
    var busy by mutableStateOf(false)
        private set

    /** Keeps every screen dark. When off, the app looks like the rest of the phone. */
    var night by mutableStateOf(settings.getBoolean("night", false))
        private set

    fun chooseNight(on: Boolean) {
        night = on
        settings.edit { putBoolean("night", on) }
        tellAndroid()
    }

    /** So that the app is also dark while it opens, before it has drawn anything. */
    private fun tellAndroid() {
        if (Build.VERSION.SDK_INT < 31) return
        getApplication<Application>().getSystemService(UiModeManager::class.java)
            .setApplicationNightMode(if (night) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_AUTO)
    }

    init {
        // A copied setting on a new phone: Android there doesn't know yet.
        if (night) tellAndroid()
    }

    // --- Moving around ---

    fun open(screen: Screen) {
        screens += screen
    }

    fun back() {
        if (screen == Screen.Count) endCount()
        if (screens.size > 1) screens.removeAt(screens.lastIndex)
    }

    // --- Pets ---

    fun show(pet: Pet?) {
        this.pet = pet
        readings = pet?.let { store.readings(it.id) }.orEmpty()
        settings.edit { putString("pet", pet?.id) }
    }

    fun countsOf(pet: Pet) = store.readings(pet.id).size

    fun save(pet: Pet) {
        store.save(pet)
        pets = store.pets()
        show(pet)
    }

    fun delete(pet: Pet) {
        store.delete(pet)
        // Its counts have nothing left to come back to.
        if (message?.undoFor == pet.id) message = null
        pets = store.pets()
        if (this.pet?.id == pet.id) show(pets.firstOrNull())
    }

    // --- Counting ---

    var seconds by mutableIntStateOf(settings.getInt("seconds", 30))
        private set
    var counter by mutableStateOf<Counter?>(null)
        private set
    var breaths by mutableIntStateOf(0)
        private set
    var result by mutableStateOf<Reading?>(null)
        private set
    private var replacing: Reading? = null

    fun chooseSeconds(value: Int) {
        seconds = value
        settings.edit { putInt("seconds", value) }
    }

    /** [replace] is a miscounted reading. It is kept until the new count is saved. */
    fun startCount(now: Long = SystemClock.elapsedRealtime(), replace: Reading? = null) {
        replacing = replace
        result = null
        breaths = 0
        counter = Counter(seconds, now)
    }

    fun tap(now: Long = SystemClock.elapsedRealtime()): Boolean {
        val counted = counter?.tap(now) == true
        breaths = counter?.breaths ?: 0
        return counted
    }

    fun takeBackTap() {
        counter?.takeBack()
        breaths = counter?.breaths ?: 0
    }

    /** The count is saved right away, so closing the app at this point loses nothing. */
    fun finishCount() {
        val done = counter ?: return
        val pet = pet ?: return
        counter = null
        if (done.breaths == 0) {
            message = Message(R.string.no_taps)
            return
        }
        val reading = Reading(pet.id, System.currentTimeMillis(), perMinute(done.breaths, done.seconds), done.breaths, done.seconds)
        store.save(reading)
        replacing?.let { old ->
            store.delete(old)
            message = Message(R.string.replaced, undo = { save(old) }, undoFor = old.petId)
        }
        replacing = null
        readings = store.readings(pet.id)
        result = reading
    }

    /** Someone who left the app stopped watching the pet, so the number would be wrong. */
    fun interruptCount() {
        if (counter == null) return
        counter = null
        message = Message(R.string.count_interrupted)
    }

    fun stopCount() {
        counter = null
    }

    private fun endCount() {
        counter = null
        result = null
    }

    // --- Records ---

    fun save(reading: Reading) {
        store.save(reading)
        refresh()
    }

    fun delete(reading: Reading) {
        store.delete(reading)
        refresh()
        message = Message(R.string.deleted, undo = { save(reading) }, undoFor = reading.petId)
    }

    private fun refresh() {
        readings = pet?.let { store.readings(it.id) }.orEmpty()
    }

    // --- Backup ---

    fun saveBackup(to: Uri) = inBackground(R.string.backup_failed) {
        val files = getApplication<Application>().contentResolver
        val backup = store.everything()
        files.openOutputStream(to, "wt")!!.use { it.write(backup.write().toByteArray()) }
        // Read it back: a backup that can't be opened is worse than none.
        val written = files.openInputStream(to)!!.use { Backup.read(it.readBytes().decodeToString()) }
        check(written.pets.size == backup.pets.size && written.readings.size == backup.readings.size)
        val now = System.currentTimeMillis()
        settings.edit { putLong("lastBackup", now) }
        withContext(Dispatchers.Main) { lastBackup = now }
        Message(0, plural = R.plurals.backup_saved, count = written.readings.size)
    }

    fun restoreBackup(from: Uri) = inBackground(R.string.restore_failed) {
        val text = getApplication<Application>().contentResolver.openInputStream(from)!!.use { it.readBytes().decodeToString() }
        val added = store.merge(Backup.read(text))
        withContext(Dispatchers.Main) {
            pets = store.pets()
            show(pets.find { it.id == pet?.id } ?: pets.firstOrNull())
        }
        Message(0, plural = R.plurals.restored, count = added)
    }

    private fun inBackground(@StringRes failure: Int, work: suspend () -> Message) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            message = try {
                withContext(Dispatchers.IO) { work() }
            } catch (e: NewerBackup) {
                Message(R.string.backup_is_newer)
            } catch (e: NotABackup) {
                Message(if (failure == R.string.restore_failed) R.string.not_a_backup else failure)
            } catch (e: Exception) {
                Message(failure)
            } finally {
                busy = false
            }
        }
    }

    override fun onCleared() = store.close()
}
