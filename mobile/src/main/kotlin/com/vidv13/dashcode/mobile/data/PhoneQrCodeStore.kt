package com.vidv13.dashcode.mobile.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vidv13.dashcode.shared.CodeEntry
import com.vidv13.dashcode.shared.SyncContract
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "qr_codes")
private val KEY = stringPreferencesKey("codes_json")

@Singleton
class PhoneQrCodeStore @Inject constructor(@ApplicationContext private val context: Context) {
    val codes: Flow<List<CodeEntry>> = context.dataStore.data
        .map { prefs -> prefs[KEY]?.let(SyncContract::decode).orEmpty() }

    /** Atomically applies [transform] and returns the saved list, with sortOrder matching list position. */
    suspend fun update(transform: (List<CodeEntry>) -> List<CodeEntry>): List<CodeEntry> {
        var saved = emptyList<CodeEntry>()
        context.dataStore.edit { prefs ->
            val current = prefs[KEY]?.let(SyncContract::decode).orEmpty()
            saved = transform(current).mapIndexed { index, code -> code.copy(sortOrder = index) }
            prefs[KEY] = SyncContract.encode(saved)
        }
        return saved
    }
}
