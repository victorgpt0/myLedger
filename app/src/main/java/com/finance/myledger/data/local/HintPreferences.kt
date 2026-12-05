package com.finance.myledger.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.finance.myledger.domain.settings.HintSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.hintDataStore: DataStore<Preferences> by preferencesDataStore(name = "hint_prefs")

/** DataStore-backed [HintSettings]. */
@Singleton
class HintPreferences @Inject constructor(
    @ApplicationContext context: Context
) : HintSettings {

    private val dataStore = context.hintDataStore

    override val dismissedGapKeys: Flow<Set<String>> = dataStore.data.map { it[KEY_DISMISSED_GAPS].orEmpty() }

    override suspend fun dismissGap(key: String) {
        dataStore.edit { it[KEY_DISMISSED_GAPS] = it[KEY_DISMISSED_GAPS].orEmpty() + key }
    }

    private companion object {
        val KEY_DISMISSED_GAPS = stringSetPreferencesKey("dismissed_gap_keys")
    }
}
