package com.michael.arcworkout

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Password-encrypted backup file. Save it to Google Drive through the system file picker. */
object Backup {
    private val MAGIC = "ARC1".toByteArray()

    private fun key(pw: String, salt: ByteArray) = SecretKeySpec(
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(pw.toCharArray(), salt, 120_000, 256)).encoded, "AES")

    private fun encrypt(data: ByteArray, pw: String): ByteArray {
        val r = SecureRandom()
        val salt = ByteArray(16).also { r.nextBytes(it) }
        val iv = ByteArray(12).also { r.nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key(pw, salt), GCMParameterSpec(128, iv))
        return MAGIC + salt + iv + c.doFinal(data)
    }

    private fun decrypt(b: ByteArray, pw: String): ByteArray {
        require(b.size > 32 && b.copyOfRange(0, 4).contentEquals(MAGIC)) { "Invalid file" }
        val salt = b.copyOfRange(4, 20); val iv = b.copyOfRange(20, 32)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(pw, salt), GCMParameterSpec(128, iv))
        return c.doFinal(b, 32, b.size - 32)
    }

    private fun JSONArray.objs(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

    private suspend fun dump(c: Context): String {
        val dao = ArcDb.get(c).dao()
        val o = JSONObject()
        o.put("workouts", JSONArray(dao.allWorkouts().map {
            JSONObject().put("id", it.id).put("type", it.type).put("startTs", it.startTs).put("durationSec", it.durationSec)
                .put("distanceM", it.distanceM).put("steps", it.steps).put("count", it.count).put("note", it.note) }))
        o.put("points", JSONArray(dao.allPoints().map {
            JSONObject().put("id", it.id).put("workoutId", it.workoutId).put("lat", it.lat).put("lon", it.lon).put("ts", it.ts) }))
        o.put("sets", JSONArray(dao.allSets().map {
            JSONObject().put("id", it.id).put("workoutId", it.workoutId).put("exercise", it.exercise).put("weightKg", it.weightKg)
                .put("reps", it.reps).put("durationSec", it.durationSec) }))
        o.put("steps", JSONArray(dao.allStepDays().map { JSONObject().put("day", it.day).put("steps", it.steps) }))
        o.put("notes", JSONArray(dao.allNotes().map { JSONObject().put("day", it.day).put("note", it.note) }))
        o.put("overrides", JSONArray(dao.allOverrides().map { JSONObject().put("day", it.day).put("items", it.items) }))
        o.put("prefs", Prefs.exportAll())
        return o.toString()
    }

    private suspend fun restore(c: Context, json: String) {
        val db = ArcDb.get(c); val dao = db.dao()
        val j = JSONObject(json)
        db.clearAllTables()
        dao.insertWorkouts(j.getJSONArray("workouts").objs().map {
            Workout(it.getLong("id"), it.getString("type"), it.getLong("startTs"), it.getLong("durationSec"),
                it.getDouble("distanceM"), it.getInt("steps"), it.getInt("count"), it.getString("note")) })
        dao.insertPoints(j.getJSONArray("points").objs().map {
            RoutePoint(it.getLong("id"), it.getLong("workoutId"), it.getDouble("lat"), it.getDouble("lon"), it.getLong("ts")) })
        dao.insertSets(j.getJSONArray("sets").objs().map {
            ArmSet(it.getLong("id"), it.getLong("workoutId"), it.getString("exercise"), it.getDouble("weightKg"), it.getInt("reps"), it.getInt("durationSec")) })
        dao.insertStepDays(j.getJSONArray("steps").objs().map { StepDay(it.getString("day"), it.getInt("steps")) })
        dao.insertNotes(j.getJSONArray("notes").objs().map { DayNote(it.getString("day"), it.getString("note")) })
        dao.insertOverrides(j.getJSONArray("overrides").objs().map { DayOverride(it.getString("day"), it.getString("items")) })
        Prefs.importAll(j.getJSONObject("prefs"))
    }

    suspend fun export(c: Context, uri: Uri, pw: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val enc = encrypt(dump(c).toByteArray(), pw)
            c.contentResolver.openOutputStream(uri)!!.use { it.write(enc) }
        }
    }

    suspend fun import(c: Context, uri: Uri, pw: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = c.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
            restore(c, String(decrypt(bytes, pw)))
        }
    }
}
