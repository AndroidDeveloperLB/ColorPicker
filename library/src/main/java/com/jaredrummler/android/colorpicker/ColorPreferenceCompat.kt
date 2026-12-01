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
package com.jaredrummler.android.colorpicker

import android.content.Context
import android.content.ContextWrapper
import android.content.res.TypedArray
import android.graphics.Color
import android.util.AttributeSet
import androidx.annotation.ColorInt
import androidx.annotation.NonNull
import androidx.annotation.StringRes
import androidx.fragment.app.FragmentActivity
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder

open class ColorPreferenceCompat : Preference, ColorPickerDialogListener {

  private var onShowDialogListener: OnShowDialogListener? = null
  var color = Color.BLACK
    private set
  private var showDialog = false
  @ColorPickerDialog.DialogType
  private var dialogType = 0
  private var colorShape = 0
  private var allowPresets = false
  private var allowCustom = false
  private var showAlphaSlider = false
  private var showColorShades = false
  private var previewSize = 0
  var presets: IntArray = ColorPickerDialog.MATERIAL_COLORS
    set(@NonNull value) {
      field = value
    }
  private var dialogTitle = 0
  @StringRes
  private var dialogPresetsActionText = 0
  @StringRes
  private var dialogSelectActionText = 0
  @StringRes
  private var dialogCustomActionText = 0
  @StringRes
  private var dialogTransparencyActionText = 0

  constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
    init(attrs)
  }

  constructor(context: Context, attrs: AttributeSet?, defStyle: Int) : super(context, attrs, defStyle) {
    init(attrs)
  }

  private fun init(attrs: AttributeSet?) {
    isPersistent = true
    val a = context.obtainStyledAttributes(attrs, R.styleable.ColorPreference)
    showDialog = a.getBoolean(R.styleable.ColorPreference_cpv_showDialog, true)
    dialogType = a.getInt(R.styleable.ColorPreference_cpv_dialogType, ColorPickerDialog.TYPE_PRESETS)
    colorShape = a.getInt(R.styleable.ColorPreference_cpv_colorShape, ColorShape.CIRCLE)
    allowPresets = a.getBoolean(R.styleable.ColorPreference_cpv_allowPresets, true)
    allowCustom = a.getBoolean(R.styleable.ColorPreference_cpv_allowCustom, true)
    showAlphaSlider = a.getBoolean(R.styleable.ColorPreference_cpv_showAlphaSlider, false)
    showColorShades = a.getBoolean(R.styleable.ColorPreference_cpv_showColorShades, true)
    previewSize = a.getInt(R.styleable.ColorPreference_cpv_previewSize, SIZE_NORMAL)
    val presetsResId = a.getResourceId(R.styleable.ColorPreference_cpv_colorPresets, 0)
    dialogTitle = a.getResourceId(R.styleable.ColorPreference_cpv_dialogTitle, R.string.cpv_default_title)
    dialogPresetsActionText = a.getResourceId(R.styleable.ColorPreference_cpv_dialogPresetsActionText, R.string.cpv_presets)
    dialogSelectActionText = a.getResourceId(R.styleable.ColorPreference_cpv_dialogSelectActionText, R.string.cpv_select)
    dialogCustomActionText = a.getResourceId(R.styleable.ColorPreference_cpv_dialogCustomActionText, R.string.cpv_custom)
    dialogTransparencyActionText = a.getResourceId(R.styleable.ColorPreference_cpv_dialogTransparencyActionText, R.string.cpv_transparency)

    presets = if (presetsResId != 0) {
      context.resources.getIntArray(presetsResId)
    } else {
      ColorPickerDialog.MATERIAL_COLORS
    }
    if (colorShape == ColorShape.CIRCLE) {
      widgetLayoutResource = if (previewSize == SIZE_LARGE) R.layout.cpv_preference_circle_large else R.layout.cpv_preference_circle
    } else {
      widgetLayoutResource = if (previewSize == SIZE_LARGE) R.layout.cpv_preference_square_large else R.layout.cpv_preference_square
    }
    a.recycle()
  }

  override fun onClick() {
    super.onClick()
    if (onShowDialogListener != null) {
      onShowDialogListener?.onShowColorPickerDialog(title?.toString(), color)
    } else if (showDialog) {
      val dialog = ColorPickerDialog.newBuilder()
          .setDialogType(dialogType)
          .setDialogTitle(dialogTitle)
          .setPresetsButtonText(dialogPresetsActionText)
          .setSelectedButtonText(dialogSelectActionText)
          .setCustomButtonText(dialogCustomActionText)
          .setTransparencyButtonText(dialogTransparencyActionText)
          .setColorShape(colorShape)
          .setPresets(presets)
          .setAllowPresets(allowPresets)
          .setAllowCustom(allowCustom)
          .setShowAlphaSlider(showAlphaSlider)
          .setShowColorShades(showColorShades)
          .setColor(color)
          .create()
      dialog.colorPickerDialogListener = this
      activity.supportFragmentManager
          .beginTransaction()
          .add(dialog, fragmentTag)
          .commitAllowingStateLoss()
    }
  }

  val activity: FragmentActivity
    get() {
      var ctx: Context? = context
      while (ctx != null) {
        if (ctx is FragmentActivity) {
          return ctx
        }
        ctx = if (ctx is ContextWrapper) ctx.baseContext else null
      }
      throw IllegalStateException("Error getting activity from context")
    }

  override fun onAttached() {
    super.onAttached()
    if (showDialog) {
      val fragment = activity.supportFragmentManager.findFragmentByTag(fragmentTag) as ColorPickerDialog?
      fragment?.colorPickerDialogListener = this
    }
  }

  override fun onBindViewHolder(holder: PreferenceViewHolder) {
    super.onBindViewHolder(holder)
    val preview = holder.itemView.findViewById<ColorPanelView>(R.id.cpv_preference_preview_color_panel)
    preview?.color = color
  }

  override fun onSetInitialValue(defaultValue: Any?) {
    super.onSetInitialValue(defaultValue)
    if (defaultValue is Int) {
      color = defaultValue
      persistInt(color)
    } else {
      color = getPersistedInt(0xFF000000.toInt())
    }
  }

  override fun onGetDefaultValue(a: TypedArray, index: Int): Any {
    return a.getInteger(index, Color.BLACK)
  }

  override fun onColorSelected(dialogId: Int, @ColorInt color: Int) {
    saveValue(color)
  }

  override fun onDialogDismissed(dialogId: Int) {
    // no-op
  }

  fun saveValue(@ColorInt color: Int) {
    this.color = color
    persistInt(this.color)
    notifyChanged()
    callChangeListener(color)
  }

  val fragmentTag: String
    get() = "color_$key"

  interface OnShowDialogListener {
    fun onShowColorPickerDialog(title: String?, currentColor: Int)
  }

  companion object {
    private const val SIZE_NORMAL = 0
    private const val SIZE_LARGE = 1
  }
}
