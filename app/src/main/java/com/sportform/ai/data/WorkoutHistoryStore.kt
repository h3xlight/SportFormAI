package com.sportform.ai.data

import android.content.Context
import com.sportform.ai.model.ExerciseType
import com.sportform.ai.model.WorkoutSessionRecord
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight local workout history persistence using SharedPreferences + JSON.
 */
class WorkoutHistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSessions(): List<WorkoutSessionRecord> {
        val raw = prefs.getString(KEY_SESSIONS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val exName = obj.optString("exercise", ExerciseType.PUSH_UP.name)
                    val exercise = runCatching { ExerciseType.valueOf(exName) }
                        .getOrDefault(ExerciseType.PUSH_UP)
                    add(
                        WorkoutSessionRecord(
                            id = obj.optString("id"),
                            timestampMillis = obj.optLong("timestampMillis"),
                            exercise = exercise,
                            totalReps = obj.optInt("totalReps"),
                            holdSeconds = obj.optInt("holdSeconds"),
                            averageFormScore = obj.optInt("averageFormScore"),
                            durationSeconds = obj.optInt("durationSeconds"),
                            topErrorCue = obj.optString("topErrorCue").ifBlank { null },
                        )
                    )
                }
            }.sortedByDescending { it.timestampMillis }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveSession(record: WorkoutSessionRecord) {
        val updated = (listOf(record) + loadSessions()).take(50)
        val array = JSONArray()
        updated.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("timestampMillis", item.timestampMillis)
                    put("exercise", item.exercise.name)
                    put("totalReps", item.totalReps)
                    put("holdSeconds", item.holdSeconds)
                    put("averageFormScore", item.averageFormScore)
                    put("durationSeconds", item.durationSeconds)
                    put("topErrorCue", item.topErrorCue ?: "")
                }
            )
        }
        prefs.edit().putString(KEY_SESSIONS, array.toString()).apply()
    }

    fun clearAll() {
        prefs.edit().remove(KEY_SESSIONS).apply()
    }

    companion object {
        private const val PREFS_NAME = "sportform_history"
        private const val KEY_SESSIONS = "sessions_json"
    }
}
