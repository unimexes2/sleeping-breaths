package app.sleepingbreaths

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/** The file isn't one of our backups, or is damaged. */
class NotABackup(cause: Throwable? = null) : Exception(cause)

/** A newer version of the app wrote this file. */
class NewerBackup : Exception()

/** A readable JSON file, so the records are never locked inside this app. */
data class Backup(val pets: List<Pet>, val readings: List<Reading>) {

    fun write(): String = JSONObject()
        .put("app", APP)
        .put("version", VERSION)
        .put("pets", JSONArray(pets.map { pet ->
            JSONObject()
                .put("id", pet.id).put("name", pet.name).put("kind", if (pet.isCat) "cat" else "dog").put("limit", pet.limit)
                .putOpt("sex", pet.isFemale?.let { if (it) "female" else "male" })
                .put("counts", JSONArray(readings.filter { it.petId == pet.id }.map { r ->
                    JSONObject().put("id", r.id).put("at", Instant.ofEpochMilli(r.at).toString())
                        .put("breathsPerMinute", r.perMinute).putOpt("breaths", r.breaths).putOpt("seconds", r.seconds)
                }))
        }))
        .toString(2)

    companion object {
        private const val APP = "sleeping-breaths"
        private const val VERSION = 1

        /** Reads and checks the whole file before anything is stored. */
        fun read(text: String): Backup {
            try {
                val root = JSONObject(text)
                if (root.getString("app") != APP) throw NotABackup()
                if (root.getInt("version") > VERSION) throw NewerBackup()
                val pets = ArrayList<Pet>()
                val readings = ArrayList<Reading>()
                for (p in root.getJSONArray("pets").objects()) {
                    val pet = Pet(
                        name = p.getString("name"),
                        isCat = p.getString("kind") == "cat",
                        limit = p.getInt("limit").also { require(it in POSSIBLE_LIMITS) },
                        isFemale = when (p.optString("sex")) { "female" -> true; "male" -> false; else -> null },
                        id = p.getString("id"),
                    )
                    pets += pet
                    for (r in p.getJSONArray("counts").objects()) readings += Reading(
                        petId = pet.id,
                        at = Instant.parse(r.getString("at")).toEpochMilli(),
                        perMinute = r.getInt("breathsPerMinute").also { require(it in POSSIBLE_RATES) },
                        breaths = if (r.has("breaths")) r.getInt("breaths") else null,
                        seconds = if (r.has("seconds")) r.getInt("seconds") else null,
                        id = r.getString("id"),
                    )
                }
                return Backup(pets, readings)
            } catch (e: NewerBackup) {
                throw e
            } catch (e: Exception) {
                throw e as? NotABackup ?: NotABackup(e)
            }
        }

        private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
    }
}
