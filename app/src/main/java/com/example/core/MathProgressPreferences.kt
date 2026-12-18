package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.mathProgressDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "shiksha_guru_math300_prefs"
)

data class Math300Progress(
    val solvedCorrectIds: Set<Int> = emptySet(),
    val bookmarkedIds: Set<Int> = emptySet(),
    val totalAttempts: Int = 0,
)

class MathProgressPreferences(context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val SOLVED_CORRECT_IDS = stringSetPreferencesKey("solved_correct_ids")
        val BOOKMARKED_IDS = stringSetPreferencesKey("bookmarked_ids")
        val TOTAL_ATTEMPTS = intPreferencesKey("total_attempts")
    }

    val progressFlow: Flow<Math300Progress> = appContext.mathProgressDataStore.data.map { prefs ->
        val solved = prefs[Keys.SOLVED_CORRECT_IDS].orEmpty().mapNotNull { it.toIntOrNull() }.toSet()
        val bookmarked = prefs[Keys.BOOKMARKED_IDS].orEmpty().mapNotNull { it.toIntOrNull() }.toSet()
        val attempts = prefs[Keys.TOTAL_ATTEMPTS] ?: 0
        Math300Progress(
            solvedCorrectIds = solved,
            bookmarkedIds = bookmarked,
            totalAttempts = attempts,
        )
    }

    suspend fun recordAttempt(questionId: Int, isCorrect: Boolean) {
        appContext.mathProgressDataStore.edit { prefs ->
            val currentSolved = prefs[Keys.SOLVED_CORRECT_IDS].orEmpty().toMutableSet()
            if (isCorrect) {
                currentSolved.add(questionId.toString())
            }
            prefs[Keys.SOLVED_CORRECT_IDS] = currentSolved
            prefs[Keys.TOTAL_ATTEMPTS] = (prefs[Keys.TOTAL_ATTEMPTS] ?: 0) + 1
        }
    }

    suspend fun toggleBookmark(questionId: Int) {
        appContext.mathProgressDataStore.edit { prefs ->
            val current = prefs[Keys.BOOKMARKED_IDS].orEmpty().toMutableSet()
            val key = questionId.toString()
            if (key in current) current.remove(key) else current.add(key)
            prefs[Keys.BOOKMARKED_IDS] = current
        }
    }

    suspend fun restoreProgress(progress: Math300Progress) {
        appContext.mathProgressDataStore.edit { prefs ->
            prefs[Keys.SOLVED_CORRECT_IDS] = progress.solvedCorrectIds.map { it.toString() }.toSet()
            prefs[Keys.BOOKMARKED_IDS] = progress.bookmarkedIds.map { it.toString() }.toSet()
            prefs[Keys.TOTAL_ATTEMPTS] = progress.totalAttempts.coerceAtLeast(0)
        }
    }
}
