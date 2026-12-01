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

import android.graphics.PixelFormat
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.PreferenceManager
import com.jaredrummler.android.colorpicker.ColorPanelView
import com.jaredrummler.android.colorpicker.ColorPickerView
import com.jaredrummler.android.colorpicker.ColorPickerView.OnColorChangedListener

class ColorPickerActivity : AppCompatActivity(), OnColorChangedListener, View.OnClickListener {

  private lateinit var colorPickerView: ColorPickerView
  private lateinit var newColorPanelView: ColorPanelView

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    window.setFormat(PixelFormat.RGBA_8888)

    setContentView(R.layout.activity_color_picker)

    val prefs = PreferenceManager.getDefaultSharedPreferences(this)
    val initialColor = prefs.getInt("color_3", 0xFF000000.toInt())

    colorPickerView = findViewById(com.jaredrummler.android.colorpicker.R.id.cpv_color_picker_view)
    val colorPanelView = findViewById<ColorPanelView>(com.jaredrummler.android.colorpicker.R.id.cpv_color_panel_old)
    newColorPanelView = findViewById(com.jaredrummler.android.colorpicker.R.id.cpv_color_panel_new)

    val btnOK = findViewById<Button>(R.id.okButton)
    val btnCancel = findViewById<Button>(R.id.cancelButton)

    (colorPanelView.parent as LinearLayout).setPadding(
        colorPickerView.paddingLeft, 0,
        colorPickerView.paddingRight, 0
    )

    colorPickerView.setOnColorChangedListener(this)
    colorPickerView.setColor(initialColor, true)
    colorPanelView.color = initialColor

    btnOK.setOnClickListener(this)
    btnCancel.setOnClickListener(this)
  }

  override fun onColorChanged(newColor: Int) {
    newColorPanelView.color = colorPickerView.getColor()
  }

  override fun onClick(v: View) {
    when (v.id) {
      R.id.okButton -> {
        val edit = PreferenceManager.getDefaultSharedPreferences(this).edit()
        edit.putInt("color_3", colorPickerView.getColor())
        edit.apply()
        finish()
      }
      R.id.cancelButton -> {
        finish()
      }
    }
  }
}
