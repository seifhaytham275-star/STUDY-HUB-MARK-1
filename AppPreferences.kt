package com.focusstudy.hub

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "focus_study_prefs")

class AppPreferences(private val context: Context) {

    companion object {
        val BLOCKED_PACKAGES = stringSetPreferencesKey("blocked_packages")
        val COMPLETED_SUBJECTS = stringSetPreferencesKey("completed_subjects")
        val SESSION_END_MILLIS = longPreferencesKey("session_end_millis")

        val DEFAULT_SUBJECTS = listOf(
            "اللغة العربية",
            "التاريخ",
            "الفلسفة والمنطق",
            "الرياضيات (جبر، هندسة، مثلثات)",
            "اللغة الأجنبية الأولى (English)",
            "العلوم المتكاملة (بيئة مائية وجوية)"
        )
    }

    val blockedPackages: Flow<Set<String>> =
        context.dataStore.data.map { it[BLOCKED_PACKAGES] ?: emptySet() }

    val completedSubjects: Flow<Set<String>> =
        context.dataStore.data.map { it[COMPLETED_SUBJECTS] ?: emptySet() }

    val sessionEndMillis: Flow<Long> =
        context.dataStore.data.map { it[SESSION_END_MILLIS] ?: 0L }

    suspend fun toggleBlockedPackage(pkg: String) {
        context.dataStore.edit { prefs ->
            val current = (prefs[BLOCKED_PACKAGES] ?: emptySet()).toMutableSet()
            if (!current.add(pkg)) current.remove(pkg)
            prefs[BLOCKED_PACKAGES] = current
        }
    }

    suspend fun toggleSubject(subject: String) {
        context.dataStore.edit { prefs ->
            val current = (prefs[COMPLETED_SUBJECTS] ?: emptySet()).toMutableSet()
            if (!current.add(subject)) current.remove(subject)
            prefs[COMPLETED_SUBJECTS] = current
        }
    }

    suspend fun setSessionEndMillis(endMillis: Long) {
        context.dataStore.edit { prefs ->
            prefs[SESSION_END_MILLIS] = endMillis
        }
    }
}
