package app.sleepingbreaths

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.UUID

/** [isFemale] is null until someone says: pets saved before version 1.0.3 were never asked. */
data class Pet(val name: String, val isCat: Boolean, val limit: Int = USUAL_LIMIT, val isFemale: Boolean? = null, val id: String = newId())

/** [breaths] and [seconds] are null when the number was typed in instead of counted. */
data class Reading(
    val petId: String,
    val at: Long,
    val perMinute: Int,
    val breaths: Int? = null,
    val seconds: Int? = null,
    val id: String = newId(),
)

fun newId(): String = UUID.randomUUID().toString()

/**
 * Every record lives here. Rule for future versions: onUpgrade may add tables and columns,
 * and must never drop or empty one. People rely on years of history.
 */
class Store(context: Context) : SQLiteOpenHelper(context, "breaths.db", null, 2) {
    init {
        // Keeps everything in one file, so Android's own backup can't copy half of it.
        setWriteAheadLoggingEnabled(false)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE pet(id TEXT PRIMARY KEY NOT NULL, name TEXT NOT NULL, is_cat INTEGER NOT NULL, rate_limit INTEGER NOT NULL, is_female INTEGER)")
        db.execSQL("CREATE TABLE reading(id TEXT PRIMARY KEY NOT NULL, pet TEXT NOT NULL REFERENCES pet(id), at INTEGER NOT NULL, per_minute INTEGER NOT NULL, breaths INTEGER, seconds INTEGER)")
        db.execSQL("CREATE INDEX reading_by_pet ON reading(pet, at)")
    }

    override fun onConfigure(db: SQLiteDatabase) = db.setForeignKeyConstraintsEnabled(true)

    override fun onUpgrade(db: SQLiteDatabase, from: Int, to: Int) {
        if (from < 2) db.execSQL("ALTER TABLE pet ADD COLUMN is_female INTEGER")
    }

    fun pets(): List<Pet> = readableDatabase.rawQuery("SELECT name, is_cat, rate_limit, is_female, id FROM pet ORDER BY rowid", null)
        .rows { Pet(getString(0), getInt(1) == 1, getInt(2), intOrNull(3)?.let { it == 1 }, getString(4)) }

    /** Newest first. */
    fun readings(petId: String): List<Reading> =
        readableDatabase.rawQuery("SELECT pet, at, per_minute, breaths, seconds, id FROM reading WHERE pet = ? ORDER BY at DESC, rowid DESC", arrayOf(petId))
            .rows { Reading(getString(0), getLong(1), getInt(2), intOrNull(3), intOrNull(4), getString(5)) }

    fun save(pet: Pet) = writableDatabase.put("pet", pet.id, pet.values())
    fun save(reading: Reading) = writableDatabase.put("reading", reading.id, reading.values())

    fun delete(reading: Reading) {
        writableDatabase.delete("reading", "id = ?", arrayOf(reading.id))
    }

    fun delete(pet: Pet) = writableDatabase.inTransaction {
        delete("reading", "pet = ?", arrayOf(pet.id))
        delete("pet", "id = ?", arrayOf(pet.id))
    }

    /** Adds what is missing and leaves everything already here alone. Returns how many counts were added. */
    fun merge(backup: Backup): Int {
        var added = 0
        writableDatabase.inTransaction {
            for (pet in backup.pets) insertWithOnConflict("pet", null, pet.values(), SQLiteDatabase.CONFLICT_IGNORE)
            for (r in backup.readings) if (insertWithOnConflict("reading", null, r.values(), SQLiteDatabase.CONFLICT_IGNORE) != -1L) added++
        }
        return added
    }

    fun everything() = pets().let { pets -> Backup(pets, pets.flatMap { readings(it.id) }) }

    private fun Pet.values() = ContentValues().apply {
        put("id", id); put("name", name); put("is_cat", if (isCat) 1 else 0); put("rate_limit", limit); put("is_female", isFemale?.let { if (it) 1 else 0 })
    }

    private fun Reading.values() = ContentValues().apply {
        put("id", id); put("pet", petId); put("at", at); put("per_minute", perMinute); put("breaths", breaths); put("seconds", seconds)
    }

    private fun SQLiteDatabase.put(table: String, id: String, values: ContentValues) = inTransaction {
        if (update(table, values, "id = ?", arrayOf(id)) == 0) insertOrThrow(table, null, values)
    }

    private fun SQLiteDatabase.inTransaction(work: SQLiteDatabase.() -> Unit) {
        beginTransaction()
        try {
            work()
            setTransactionSuccessful()
        } finally {
            endTransaction()
        }
    }

    private fun <T> Cursor.rows(read: Cursor.() -> T): List<T> = use { buildList { while (moveToNext()) add(read()) } }
    private fun Cursor.intOrNull(column: Int) = if (isNull(column)) null else getInt(column)
}
