package com.example.cleverlikekeyboard.ui.settings

import android.os.Bundle
import androidx.preference.EditTextPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.example.cleverlikekeyboard.R

class SettingsFragment : PreferenceFragmentCompat() {
    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.prefs, rootKey)

        val apiKeyPref: EditTextPreference? = findPreference("api_key")
        apiKeyPref?.summaryProvider = EditTextPreference.SimpleSummaryProvider.getInstance()

        findPreference<Preference>("open_ime_settings")?.setOnPreferenceClickListener {
            startActivity(android.content.Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS))
            true
        }
    }
}
