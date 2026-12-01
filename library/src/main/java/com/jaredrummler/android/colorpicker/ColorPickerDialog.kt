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

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.DialogInterface
import android.content.res.TypedArray
import android.graphics.Color
import android.graphics.PorterDuff
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.util.Log
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.View.OnTouchListener
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.annotation.IntDef
import androidx.annotation.NonNull
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.core.graphics.ColorUtils
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentActivity
import java.util.Arrays
import java.util.Locale

open class ColorPickerDialog : DialogFragment(), ColorPickerView.OnColorChangedListener, TextWatcher {

  var colorPickerDialogListener: ColorPickerDialogListener? = null
  lateinit var rootView: FrameLayout
  lateinit var presets: IntArray
  @ColorInt
  var color = 0
  var dialogType = 0
  var dialogId = 0
  var showColorShades = false
  var colorShape = 0

  internal var adapter: ColorPaletteAdapter? = null
  lateinit var shadesLayout: LinearLayout
  lateinit var transparencySeekBar: SeekBar
  lateinit var transparencyPercText: TextView

  var colorPicker: ColorPickerView? = null
  var newColorPanel: ColorPanelView? = null
  var hexEditText: EditText? = null
  var showAlphaSlider = false
  private var presetsButtonStringRes = 0
  private var fromEditText = false
  private var customButtonStringRes = 0

  private val onPickerTouchListener = OnTouchListener { v, _ ->
    if (v != hexEditText && hexEditText?.hasFocus() == true) {
      hexEditText?.clearFocus()
      val imm = requireActivity().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
      imm.hideSoftInputFromWindow(hexEditText?.windowToken, 0)
      hexEditText?.clearFocus()
      return@OnTouchListener true
    }
    false
  }

  override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
    val args = requireArguments()
    dialogId = args.getInt(ARG_ID)
    showAlphaSlider = args.getBoolean(ARG_ALPHA)
    showColorShades = args.getBoolean(ARG_SHOW_COLOR_SHADES)
    colorShape = args.getInt(ARG_COLOR_SHAPE)
    if (savedInstanceState == null) {
      color = args.getInt(ARG_COLOR)
      dialogType = args.getInt(ARG_TYPE)
    } else {
      color = savedInstanceState.getInt(ARG_COLOR)
      dialogType = savedInstanceState.getInt(ARG_TYPE)
    }

    rootView = FrameLayout(requireActivity())
    if (dialogType == TYPE_CUSTOM) {
      rootView.addView(createPickerView())
    } else if (dialogType == TYPE_PRESETS) {
      rootView.addView(createPresetsView())
    }

    var selectedButtonStringRes = args.getInt(ARG_SELECTED_BUTTON_TEXT)
    if (selectedButtonStringRes == 0) {
      selectedButtonStringRes = R.string.cpv_select
    }
    val builder = AlertDialog.Builder(requireActivity())
        .setView(rootView)
        .setPositiveButton(selectedButtonStringRes) { _, _ -> onColorSelected(color) }

    val dialogTitleStringRes = args.getInt(ARG_DIALOG_TITLE)
    if (dialogTitleStringRes != 0) {
      builder.setTitle(dialogTitleStringRes)
    }

    presetsButtonStringRes = args.getInt(ARG_PRESETS_BUTTON_TEXT)
    customButtonStringRes = args.getInt(ARG_CUSTOM_BUTTON_TEXT)

    val neutralButtonStringRes = when {
      dialogType == TYPE_CUSTOM && args.getBoolean(ARG_ALLOW_PRESETS) ->
        if (presetsButtonStringRes != 0) presetsButtonStringRes else R.string.cpv_presets
      dialogType == TYPE_PRESETS && args.getBoolean(ARG_ALLOW_CUSTOM) ->
        if (customButtonStringRes != 0) customButtonStringRes else R.string.cpv_custom
      else -> 0
    }

    if (neutralButtonStringRes != 0) {
      builder.setNeutralButton(neutralButtonStringRes, null)
    }

    return builder.create()
  }

  override fun onStart() {
    super.onStart()
    val dialog = dialog as AlertDialog? ?: return

    dialog.window?.clearFlags(
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
    )
    dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)

    val neutralButton = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
    neutralButton?.setOnClickListener { v ->
      rootView.removeAllViews()
      when (dialogType) {
        TYPE_CUSTOM -> {
          dialogType = TYPE_PRESETS
          (v as Button).text = if (customButtonStringRes != 0) getString(customButtonStringRes) else getString(R.string.cpv_custom)
          rootView.addView(createPresetsView())
        }
        TYPE_PRESETS -> {
          dialogType = TYPE_CUSTOM
          (v as Button).text = if (presetsButtonStringRes != 0) getString(presetsButtonStringRes) else getString(R.string.cpv_presets)
          rootView.addView(createPickerView())
        }
      }
    }
  }

  override fun onDismiss(dialog: DialogInterface) {
    super.onDismiss(dialog)
    onDialogDismissed()
  }

  override fun onSaveInstanceState(outState: Bundle) {
    outState.putInt(ARG_COLOR, color)
    outState.putInt(ARG_TYPE, dialogType)
    super.onSaveInstanceState(outState)
  }


  internal fun createPickerView(): View {
    val contentView = View.inflate(activity, R.layout.cpv_dialog_color_picker, null)
    colorPicker = contentView.findViewById(R.id.cpv_color_picker_view)
    val oldColorPanel = contentView.findViewById<ColorPanelView>(R.id.cpv_color_panel_old)
    newColorPanel = contentView.findViewById(R.id.cpv_color_panel_new)
    val arrowRight = contentView.findViewById<ImageView>(R.id.cpv_arrow_right)
    hexEditText = contentView.findViewById(R.id.cpv_hex)

    try {
      val value = TypedValue()
      val typedArray = requireActivity().obtainStyledAttributes(value.data, intArrayOf(android.R.attr.textColorPrimary))
      val arrowColor = typedArray.getColor(0, Color.BLACK)
      typedArray.recycle()
      arrowRight.setColorFilter(arrowColor)
    } catch (_: Exception) {
    }

    colorPicker?.setAlphaSliderVisible(showAlphaSlider)
    oldColorPanel.color = requireArguments().getInt(ARG_COLOR)
    colorPicker?.setColor(color, true)
    newColorPanel?.color = color
    setHex(color)

    if (!showAlphaSlider) {
      hexEditText?.filters = arrayOf(InputFilter.LengthFilter(6))
    }

    newColorPanel?.setOnClickListener {
      if (newColorPanel?.color == color) {
        onColorSelected(color)
        dismiss()
      }
    }

    contentView.setOnTouchListener(onPickerTouchListener)
    colorPicker?.setOnColorChangedListener(this)
    hexEditText?.addTextChangedListener(this)

    hexEditText?.setOnFocusChangeListener { _, hasFocus ->
      if (hasFocus) {
        val imm = requireActivity().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(hexEditText, InputMethodManager.SHOW_IMPLICIT)
      }
    }

    return contentView
  }

  override fun onColorChanged(newColor: Int) {
    color = newColor
    newColorPanel?.color = newColor
    if (!fromEditText && hexEditText != null) {
      setHex(newColor)
      if (hexEditText?.hasFocus() == true) {
        val imm = requireActivity().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(hexEditText?.windowToken, 0)
        hexEditText?.clearFocus()
      }
    }
    fromEditText = false
  }

  override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
  override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

  override fun afterTextChanged(s: Editable?) {
    if (hexEditText?.isFocused() == true) {
      val parsedColor = parseColorString(s.toString())
      if (parsedColor != colorPicker?.getColor()) {
        fromEditText = true
        colorPicker?.setColor(parsedColor, true)
      }
    }
  }

  private fun setHex(color: Int) {
    if (showAlphaSlider) {
      hexEditText?.setText(String.format(Locale.ENGLISH, "%08X", color))
    } else {
      hexEditText?.setText(String.format(Locale.ENGLISH, "%06X", 0xFFFFFF and color))
    }
  }

  private fun parseColorString(colorString: String): Int {
    var str = colorString
    var a: Int
    var r: Int
    var g: Int
    var b: Int
    if (str.startsWith("#")) {
      str = str.substring(1)
    }
    when (str.length) {
      0 -> {
        r = 0; a = 255; g = 0; b = 0
      }
      1, 2 -> {
        a = 255; r = 0; b = str.toInt(16); g = 0
      }
      3 -> {
        a = 255
        r = str.substring(0, 1).toInt(16)
        g = str.substring(1, 2).toInt(16)
        b = str.substring(2, 3).toInt(16)
      }
      4 -> {
        a = 255
        r = str.substring(0, 2).toInt(16)
        g = r
        r = 0
        b = str.substring(2, 4).toInt(16)
      }
      5 -> {
        a = 255
        r = str.substring(0, 1).toInt(16)
        g = str.substring(1, 3).toInt(16)
        b = str.substring(3, 5).toInt(16)
      }
      6 -> {
        a = 255
        r = str.substring(0, 2).toInt(16)
        g = str.substring(2, 4).toInt(16)
        b = str.substring(4, 6).toInt(16)
      }
      7 -> {
        a = str.substring(0, 1).toInt(16)
        r = str.substring(1, 3).toInt(16)
        g = str.substring(3, 5).toInt(16)
        b = str.substring(5, 7).toInt(16)
      }
      8 -> {
        a = str.substring(0, 2).toInt(16)
        r = str.substring(2, 4).toInt(16)
        g = str.substring(4, 6).toInt(16)
        b = str.substring(6, 8).toInt(16)
      }
      else -> {
        b = -1; g = -1; r = -1; a = -1
      }
    }
    return Color.argb(a, r, g, b)
  }

  internal fun createPresetsView(): View {
    val contentView = View.inflate(activity, R.layout.cpv_dialog_presets, null)
    shadesLayout = contentView.findViewById(R.id.shades_layout)
    transparencySeekBar = contentView.findViewById(R.id.transparency_seekbar)
    transparencyPercText = contentView.findViewById(R.id.transparency_text)
    val transparencyTitle = contentView.findViewById<TextView>(R.id.transparency_title)
    var transparencyButtonStringRes = requireArguments().getInt(ARG_TRANSPARENCY_BUTTON_TEXT)
    if (transparencyButtonStringRes == 0) {
      transparencyButtonStringRes = R.string.cpv_transparency
    }
    transparencyTitle.setText(transparencyButtonStringRes)

    val gridView = contentView.findViewById<GridView>(R.id.gridView)

    loadPresets()

    if (showColorShades) {
      createColorShades(color)
    } else {
      shadesLayout.visibility = View.GONE
      contentView.findViewById<View>(R.id.shades_divider).visibility = View.GONE
    }

    adapter = ColorPaletteAdapter(object : ColorPaletteAdapter.OnColorSelectedListener {
      override fun onColorSelected(newColor: Int) {
        if (color == newColor) {
          this@ColorPickerDialog.onColorSelected(color)
          dismiss()
          return
        }
        color = newColor
        if (showColorShades) {
          createColorShades(color)
        }
      }
    }, presets, selectedItemPosition, colorShape)

    gridView.adapter = adapter

    if (showAlphaSlider) {
      setupTransparency()
    } else {
      contentView.findViewById<View>(R.id.transparency_layout).visibility = View.GONE
      transparencyTitle.visibility = View.GONE
    }

    return contentView
  }

  private fun loadPresets() {
    val alpha = Color.alpha(color)
    val presetsArg = requireArguments().getIntArray(ARG_PRESETS)
    presets = presetsArg ?: MATERIAL_COLORS
    val isMaterialColors = presets === MATERIAL_COLORS
    presets = Arrays.copyOf(presets, presets.size)
    if (alpha != 255) {
      for (i in presets.indices) {
        val c = presets[i]
        val red = Color.red(c)
        val green = Color.green(c)
        val blue = Color.blue(c)
        presets[i] = Color.argb(alpha, red, green, blue)
      }
    }
    presets = unshiftIfNotExists(presets, color)
    val initialColor = requireArguments().getInt(ARG_COLOR)
    if (initialColor != color) {
      presets = unshiftIfNotExists(presets, initialColor)
    }
    if (isMaterialColors && presets.size == 19) {
      presets = pushIfNotExists(presets, Color.argb(alpha, 0, 0, 0))
    }
  }

  fun createColorShades(@ColorInt colorVal: Int) {
    val colorShades = getColorShades(colorVal)

    if (shadesLayout.childCount != 0) {
      for (i in 0 until shadesLayout.childCount) {
        val layout = shadesLayout.getChildAt(i) as FrameLayout
        val cpv = layout.findViewById<ColorPanelView>(R.id.cpv_color_panel_view)
        val iv = layout.findViewById<ImageView>(R.id.cpv_color_image_view)
        cpv.color = colorShades[i]
        cpv.tag = false
        iv.setImageDrawable(null)
      }
      return
    }

    val horizontalPadding = resources.getDimensionPixelSize(R.dimen.cpv_item_horizontal_padding)

    for (colorShade in colorShades) {
      val layoutResId = if (colorShape == ColorShape.SQUARE) {
        R.layout.cpv_color_item_square
      } else {
        R.layout.cpv_color_item_circle
      }

      val view = View.inflate(activity, layoutResId, null)
      val colorPanelView = view.findViewById<ColorPanelView>(R.id.cpv_color_panel_view)

      val params = colorPanelView.layoutParams as ViewGroup.MarginLayoutParams
      params.leftMargin = horizontalPadding
      params.rightMargin = horizontalPadding
      colorPanelView.layoutParams = params
      colorPanelView.color = colorShade
      shadesLayout.addView(view)

      colorPanelView.post { colorPanelView.color = colorShade }

      colorPanelView.setOnClickListener { v ->
        if (v.tag is Boolean && (v.tag as Boolean)) {
          onColorSelected(this@ColorPickerDialog.color)
          dismiss()
          return@setOnClickListener
        }
        this@ColorPickerDialog.color = colorPanelView.color
        adapter?.selectNone()
        for (i in 0 until shadesLayout.childCount) {
          val layout = shadesLayout.getChildAt(i) as FrameLayout
          val cpv = layout.findViewById<ColorPanelView>(R.id.cpv_color_panel_view)
          val iv = layout.findViewById<ImageView>(R.id.cpv_color_image_view)
          iv.setImageResource(if (cpv == v) R.drawable.cpv_preset_checked else 0)
          if ((cpv == v && ColorUtils.calculateLuminance(cpv.color) >= 0.65) || Color.alpha(cpv.color) <= ALPHA_THRESHOLD) {
            iv.setColorFilter(Color.BLACK, PorterDuff.Mode.SRC_IN)
          } else {
            iv.setColorFilter(null)
          }
          cpv.tag = (cpv == v)
        }
      }
      colorPanelView.setOnLongClickListener {
        colorPanelView.showHint()
        true
      }
    }
  }

  private fun onColorSelected(selectedColor: Int) {
    if (colorPickerDialogListener != null) {
      Log.w(TAG, "Using deprecated listener which may be remove in future releases")
      colorPickerDialogListener?.onColorSelected(dialogId, selectedColor)
      return
    }
    val act = activity
    if (act is ColorPickerDialogListener) {
      act.onColorSelected(dialogId, selectedColor)
    } else {
      throw IllegalStateException("The activity must implement ColorPickerDialogListener")
    }
  }

  private fun onDialogDismissed() {
    if (colorPickerDialogListener != null) {
      Log.w(TAG, "Using deprecated listener which may be remove in future releases")
      colorPickerDialogListener?.onDialogDismissed(dialogId)
      return
    }
    val act = activity
    if (act is ColorPickerDialogListener) {
      act.onDialogDismissed(dialogId)
    }
  }

  private fun shadeColor(@ColorInt colorVal: Int, percent: Double): Int {
    val hex = String.format(Locale.ENGLISH, "#%06X", 0xFFFFFF and colorVal)
    val f = hex.substring(1).toLong(16)
    val t = if (percent < 0) 0.0 else 255.0
    val p = if (percent < 0) percent * -1 else percent
    val r = f shr 16
    val g = (f ushr 8) and 0x00FF
    val b = f and 0x0000FF
    val alpha = Color.alpha(colorVal)
    val red = (Math.round((t - r) * p) + r).toInt()
    val green = (Math.round((t - g) * p) + g).toInt()
    val blue = (Math.round((t - b) * p) + b).toInt()
    return Color.argb(alpha, red, green, blue)
  }

  private fun getColorShades(@ColorInt colorVal: Int): IntArray {
    return intArrayOf(
        shadeColor(colorVal, 0.9), shadeColor(colorVal, 0.7), shadeColor(colorVal, 0.5), shadeColor(colorVal, 0.333),
        shadeColor(colorVal, 0.166), shadeColor(colorVal, -0.125), shadeColor(colorVal, -0.25), shadeColor(colorVal, -0.375),
        shadeColor(colorVal, -0.5), shadeColor(colorVal, -0.675), shadeColor(colorVal, -0.7), shadeColor(colorVal, -0.775)
    )
  }

  private fun setupTransparency() {
    val progress = 255 - Color.alpha(color)
    transparencySeekBar.max = 255
    transparencySeekBar.progress = progress
    val percentage = (progress * 100 / 255.0).toInt()
    transparencyPercText.text = String.format(Locale.ENGLISH, "%d%%", percentage)
    transparencySeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
      override fun onProgressChanged(seekBar: SeekBar?, progressVal: Int, fromUser: Boolean) {
        val pct = (progressVal * 100 / 255.0).toInt()
        transparencyPercText.text = String.format(Locale.ENGLISH, "%d%%", pct)
        val alpha = 255 - progressVal
        adapter?.let { adp ->
          for (i in adp.colors.indices) {
            val c = adp.colors[i]
            adp.colors[i] = Color.argb(alpha, Color.red(c), Color.green(c), Color.blue(c))
          }
          adp.notifyDataSetChanged()
        }
        for (i in 0 until shadesLayout.childCount) {
          val layout = shadesLayout.getChildAt(i) as FrameLayout
          val cpv = layout.findViewById<ColorPanelView>(R.id.cpv_color_panel_view)
          val iv = layout.findViewById<ImageView>(R.id.cpv_color_image_view)
          if (layout.tag == null) {
            layout.tag = cpv.borderColor
          }
          var c = cpv.color
          c = Color.argb(alpha, Color.red(c), Color.green(c), Color.blue(c))
          if (alpha <= ALPHA_THRESHOLD) {
            cpv.borderColor = c or 0xFF000000.toInt()
          } else {
            cpv.borderColor = layout.tag as Int
          }
          if (cpv.tag != null && (cpv.tag as Boolean)) {
            if (alpha <= ALPHA_THRESHOLD) {
              iv.setColorFilter(Color.BLACK, PorterDuff.Mode.SRC_IN)
            } else {
              if (ColorUtils.calculateLuminance(c) >= 0.65) {
                iv.setColorFilter(Color.BLACK, PorterDuff.Mode.SRC_IN)
              } else {
                iv.setColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
              }
            }
          }
          cpv.color = c
        }
        color = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
      }

      override fun onStartTrackingTouch(seekBar: SeekBar?) {}
      override fun onStopTrackingTouch(seekBar: SeekBar?) {}
    })
  }

  private fun unshiftIfNotExists(array: IntArray, value: Int): IntArray {
    var present = false
    for (i in array) {
      if (i == value) {
        present = true
        break
      }
    }
    if (!present) {
      val newArray = IntArray(array.size + 1)
      newArray[0] = value
      System.arraycopy(array, 0, newArray, 1, array.size)
      return newArray
    }
    return array
  }

  private fun pushIfNotExists(array: IntArray, value: Int): IntArray {
    var present = false
    for (i in array) {
      if (i == value) {
        present = true
        break
      }
    }
    if (!present) {
      val newArray = IntArray(array.size + 1)
      newArray[newArray.size - 1] = value
      System.arraycopy(array, 0, newArray, 0, array.size)
      return newArray
    }
    return array
  }

  val selectedItemPosition: Int
    get() {
      for (i in presets.indices) {
        if (presets[i] == color) {
          return i
        }
      }
      return -1
    }

  @Target(AnnotationTarget.VALUE_PARAMETER, AnnotationTarget.FIELD, AnnotationTarget.FUNCTION)
  @Retention(AnnotationRetention.SOURCE)
  @IntDef(TYPE_CUSTOM, TYPE_PRESETS)
  annotation class DialogType

  class Builder {
    var colorPickerDialogListener: ColorPickerDialogListener? = null
    @StringRes
    var dialogTitle = R.string.cpv_default_title
    @StringRes
    var presetsButtonText = R.string.cpv_presets
    @StringRes
    var customButtonText = R.string.cpv_custom
    @StringRes
    var selectedButtonText = R.string.cpv_select
    @StringRes
    var transparencyButtonText = R.string.cpv_transparency
    @DialogType
    var dialogType = TYPE_PRESETS
    var presets = MATERIAL_COLORS
    @ColorInt
    var color = Color.BLACK
    var dialogId = 0
    var showAlphaSlider = false
    var allowPresets = true
    var allowCustom = true
    var showColorShades = true
    @ColorShape
    var colorShape = ColorShape.CIRCLE

    fun setDialogTitle(@StringRes dialogTitle: Int): Builder = apply { this.dialogTitle = dialogTitle }
    fun setSelectedButtonText(@StringRes selectedButtonText: Int): Builder = apply { this.selectedButtonText = selectedButtonText }
    fun setTransparencyButtonText(@StringRes transparencyButtonText: Int): Builder = apply { this.transparencyButtonText = transparencyButtonText }
    fun setPresetsButtonText(@StringRes presetsButtonText: Int): Builder = apply { this.presetsButtonText = presetsButtonText }
    fun setCustomButtonText(@StringRes customButtonText: Int): Builder = apply { this.customButtonText = customButtonText }
    fun setDialogType(@DialogType dialogType: Int): Builder = apply { this.dialogType = dialogType }
    fun setPresets(@NonNull presets: IntArray): Builder = apply { this.presets = presets }
    fun setColor(color: Int): Builder = apply { this.color = color }
    fun setDialogId(dialogId: Int): Builder = apply { this.dialogId = dialogId }
    fun setShowAlphaSlider(showAlphaSlider: Boolean): Builder = apply { this.showAlphaSlider = showAlphaSlider }
    fun setAllowPresets(allowPresets: Boolean): Builder = apply { this.allowPresets = allowPresets }
    fun setAllowCustom(allowCustom: Boolean): Builder = apply { this.allowCustom = allowCustom }
    fun setShowColorShades(showColorShades: Boolean): Builder = apply { this.showColorShades = showColorShades }
    fun setColorShape(@ColorShape colorShape: Int): Builder = apply { this.colorShape = colorShape }

    fun create(): ColorPickerDialog {
      val dialog = ColorPickerDialog()
      val args = Bundle().apply {
        putInt(ARG_ID, dialogId)
        putInt(ARG_TYPE, dialogType)
        putInt(ARG_COLOR, color)
        putIntArray(ARG_PRESETS, presets)
        putBoolean(ARG_ALPHA, showAlphaSlider)
        putBoolean(ARG_ALLOW_CUSTOM, allowCustom)
        putBoolean(ARG_ALLOW_PRESETS, allowPresets)
        putInt(ARG_DIALOG_TITLE, dialogTitle)
        putBoolean(ARG_SHOW_COLOR_SHADES, showColorShades)
        putInt(ARG_COLOR_SHAPE, colorShape)
        putInt(ARG_PRESETS_BUTTON_TEXT, presetsButtonText)
        putInt(ARG_CUSTOM_BUTTON_TEXT, customButtonText)
        putInt(ARG_SELECTED_BUTTON_TEXT, selectedButtonText)
        putInt(ARG_TRANSPARENCY_BUTTON_TEXT, transparencyButtonText)
      }
      dialog.arguments = args
      return dialog
    }

    fun show(activity: FragmentActivity) {
      create().show(activity.supportFragmentManager, "color-picker-dialog")
    }
  }

  companion object {
    private const val TAG = "ColorPickerDialog"

    const val TYPE_CUSTOM = 0
    const val TYPE_PRESETS = 1

    val MATERIAL_COLORS = intArrayOf(
        0xFFF44336.toInt(), 0xFFE91E63.toInt(), 0xFFFF2C93.toInt(), 0xFF9C27B0.toInt(),
        0xFF673AB7.toInt(), 0xFF3F51B5.toInt(), 0xFF2196F3.toInt(), 0xFF03A9F4.toInt(),
        0xFF00BCD4.toInt(), 0xFF009688.toInt(), 0xFF4CAF50.toInt(), 0xFF8BC34A.toInt(),
        0xFFCDDC39.toInt(), 0xFFFFEB3B.toInt(), 0xFFFFC107.toInt(), 0xFFFF9800.toInt(),
        0xFF795548.toInt(), 0xFF607D8B.toInt(), 0xFF9E9E9E.toInt()
    )

    const val ALPHA_THRESHOLD = 165

    private const val ARG_ID = "id"
    private const val ARG_TYPE = "dialogType"
    private const val ARG_COLOR = "color"
    private const val ARG_ALPHA = "alpha"
    private const val ARG_PRESETS = "presets"
    private const val ARG_ALLOW_PRESETS = "allowPresets"
    private const val ARG_ALLOW_CUSTOM = "allowCustom"
    private const val ARG_DIALOG_TITLE = "dialogTitle"
    private const val ARG_SHOW_COLOR_SHADES = "showColorShades"
    private const val ARG_COLOR_SHAPE = "colorShape"
    private const val ARG_PRESETS_BUTTON_TEXT = "presetsButtonText"
    private const val ARG_CUSTOM_BUTTON_TEXT = "customButtonText"
    private const val ARG_SELECTED_BUTTON_TEXT = "selectedButtonText"
    private const val ARG_TRANSPARENCY_BUTTON_TEXT = "transparencyButtonText"

    fun newBuilder(): Builder = Builder()
  }
}
