package com.example.linguago.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_prefs")

/** Raw saved values plus helpers that apply "today" logic. */
data class UserPrefs(
    val learningLang: String = "es",
    val explanationLang: String = "en",
    val dailyGoal: Int = 1,
    private val storedStreak: Int = 0,
    private val lastActiveDay: Long = 0,
    private val storedTodayCount: Int = 0,
    private val countDay: Long = 0
) {
    private fun today(): Long = LocalDate.now().toEpochDay()

    /** The streak only counts if the user was active today or yesterday. */
    val streak: Int get() = if (lastActiveDay >= today() - 1) storedStreak else 0

    /** Lessons completed today (resets automatically at midnight). */
    val todayCount: Int get() = if (countDay == today()) storedTodayCount else 0

    companion object {
        fun fromPreferences(p: Preferences) = UserPrefs(
            learningLang = p[Keys.LEARNING] ?: "es",
            explanationLang = p[Keys.EXPLANATION] ?: "en",
            dailyGoal = p[Keys.GOAL] ?: 1,
            storedStreak = p[Keys.STREAK] ?: 0,
            lastActiveDay = p[Keys.LAST_ACTIVE] ?: 0L,
            storedTodayCount = p[Keys.TODAY_COUNT] ?: 0,
            countDay = p[Keys.COUNT_DAY] ?: 0L
        )
    }
}

private object Keys {
    val LEARNING = stringPreferencesKey("learning_lang")
    val EXPLANATION = stringPreferencesKey("explanation_lang")
    val GOAL = intPreferencesKey("daily_goal")
    val STREAK = intPreferencesKey("streak")
    val LAST_ACTIVE = longPreferencesKey("last_active_day")
    val TODAY_COUNT = intPreferencesKey("today_count")
    val COUNT_DAY = longPreferencesKey("count_day")
}

class UserPreferencesRepository(private val context: Context) {

    val prefs: Flow<UserPrefs> = context.dataStore.data.map { UserPrefs.fromPreferences(it) }

    suspend fun setLearningLanguage(code: String) {
        context.dataStore.edit { it[Keys.LEARNING] = code }
    }

    suspend fun setExplanationLanguage(code: String) {
        context.dataStore.edit { it[Keys.EXPLANATION] = code }
    }

    suspend fun setDailyGoal(goal: Int) {
        context.dataStore.edit { it[Keys.GOAL] = goal.coerceIn(1, 20) }
    }

    /** Call when the user finishes a lesson: updates today's count and the streak. */
    suspend fun recordLessonCompleted() {
        context.dataStore.edit { p ->
            val today = LocalDate.now().toEpochDay()
            val current = if ((p[Keys.COUNT_DAY] ?: 0L) == today) p[Keys.TODAY_COUNT] ?: 0 else 0
            p[Keys.TODAY_COUNT] = current + 1
            p[Keys.COUNT_DAY] = today
            updateStreak(p, today)
        }
    }

    /** Call when the user finishes any learning activity (e.g. a quiz). Updates the streak only. */
    suspend fun recordActivity() {
        context.dataStore.edit { p -> updateStreak(p, LocalDate.now().toEpochDay()) }
    }

    private fun updateStreak(p: androidx.datastore.preferences.core.MutablePreferences, today: Long) {
        val last = p[Keys.LAST_ACTIVE] ?: 0L
        val streak = p[Keys.STREAK] ?: 0
        when {
            last == today -> if (streak == 0) p[Keys.STREAK] = 1
            last == today - 1 -> p[Keys.STREAK] = streak + 1
            else -> p[Keys.STREAK] = 1
        }
        p[Keys.LAST_ACTIVE] = today
    }
}
