/*
 * Copyright (C) 2017 Jared Rummler
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.jaredrummler.android.colorpicker.demo

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.jaredrummler.android.colorpicker.ColorPickerDialog
import com.jaredrummler.android.colorpicker.ColorPickerDialogListener

class MainActivity : AppCompatActivity(), ColorPickerDialogListener {

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (savedInstanceState == null) {
      supportFragmentManager.beginTransaction().add(android.R.id.content, DemoFragment()).commit()
    }
  }

  override fun onCreateOptionsMenu(menu: Menu): Boolean {
    menuInflater.inflate(R.menu.main, menu)
    return true
  }

  override fun onOptionsItemSelected(item: MenuItem): Boolean {
    when (item.itemId) {
      R.id.menu_color_picker_dialog -> {
        ColorPickerDialog.newBuilder()
            .setDialogType(ColorPickerDialog.TYPE_PRESETS)
            .setDialogId(DIALOG_ID)
            .setColor(Color.BLACK)
            .setAllowPresets(true)
            .setShowColorShades(false)
            .setAllowCustom(true)
            .setShowAlphaSlider(true)
            .setCustomButtonText(R.string.test)
            .setSelectedButtonText(R.string.test2)
            .setPresetsButtonText(R.string.test3)
            .show(this)
        return true
      }
      R.id.menu_github -> {
        try {
          startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/jaredrummler/ColorPicker")))
        } catch (_: ActivityNotFoundException) {
        }
        return true
      }
    }
    return super.onOptionsItemSelected(item)
  }

  override fun onColorSelected(dialogId: Int, color: Int) {
    Log.d(TAG, "onColorSelected() called with: dialogId = [$dialogId], color = [$color]")
    if (dialogId == DIALOG_ID) {
      Toast.makeText(this@MainActivity, "Selected Color: #" + Integer.toHexString(color), Toast.LENGTH_SHORT).show()
    }
  }

  override fun onDialogDismissed(dialogId: Int) {
    Log.d(TAG, "onDialogDismissed() called with: dialogId = [$dialogId]")
  }

  companion object {
    private const val TAG = "MainActivity"
    private const val DIALOG_ID = 0
  }
}
