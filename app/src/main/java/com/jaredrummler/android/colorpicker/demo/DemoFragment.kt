package com.jaredrummler.android.colorpicker.demo

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.preference.Preference
import com.jaredrummler.android.colorpicker.ColorPreferenceCompat

class DemoFragment : BasePreferenceFragment() {

  override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
    setPreferencesFromResource(R.xml.main, rootKey)

    val colorPreference = findPreference<ColorPreferenceCompat>(KEY_DEFAULT_COLOR)
    colorPreference?.onPreferenceChangeListener = Preference.OnPreferenceChangeListener { preference, newValue ->
      if (KEY_DEFAULT_COLOR == preference.key) {
        val newDefaultColor = Integer.toHexString(newValue as Int)
        Log.d(TAG, "New default color is: #$newDefaultColor")
      }
      true
    }

    findPreference<Preference>("show_activity")?.onPreferenceClickListener = Preference.OnPreferenceClickListener {
      startActivity(Intent(activity, ColorPickerActivity::class.java))
      true
    }
  }

  companion object {
    private const val TAG = "DemoFragment"
    private const val KEY_DEFAULT_COLOR = "default_color"
  }
}
