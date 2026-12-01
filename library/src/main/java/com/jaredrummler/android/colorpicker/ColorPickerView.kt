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
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Point
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.os.Bundle
import android.os.Parcelable
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View

open class ColorPickerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0
) : View(context, attrs, defStyle) {

  private var huePanelWidthPx = 0
  private var alphaPanelHeightPx = 0
  private var panelSpacingPx = 0
  private var circleTrackerRadiusPx = 0
  private var sliderTrackerOffsetPx = 0
  private var sliderTrackerSizePx = 0

  private lateinit var satValPaint: Paint
  private lateinit var satValTrackerPaint: Paint
  private lateinit var alphaPaint: Paint
  private lateinit var alphaTextPaint: Paint
  private lateinit var hueAlphaTrackerPaint: Paint
  private lateinit var borderPaint: Paint

  private var valShader: Shader? = null
  private var satShader: Shader? = null
  private var alphaShader: Shader? = null

  private var satValBackgroundCache: BitmapCache? = null
  private var hueBackgroundCache: BitmapCache? = null

  var alpha = 0xff
  var hue = 360f
  var sat = 0f
  var colorVal = 0f

  private var showAlphaPanel = false
  private var alphaSliderText: String? = null
  private var sliderTrackerColor = DEFAULT_SLIDER_COLOR
  private var borderColor = DEFAULT_BORDER_COLOR

  private var mRequiredPadding = 0

  private lateinit var drawingRect: Rect
  private lateinit var satValRect: Rect
  private lateinit var hueRect: Rect
  private var alphaRect: Rect? = null

  private var startTouchPoint: Point? = null

  private var alphaPatternDrawable: AlphaPatternDrawable? = null
  private var onColorChangedListener: OnColorChangedListener? = null

  init {
    init(context, attrs)
  }

  override fun onSaveInstanceState(): Parcelable {
    return Bundle().apply {
      putParcelable("instanceState", super.onSaveInstanceState())
      putInt("alpha", alpha)
      putFloat("hue", hue)
      putFloat("sat", sat)
      putFloat("val", colorVal)
      putBoolean("show_alpha", showAlphaPanel)
      putString("alpha_text", alphaSliderText)
    }
  }

  override fun onRestoreInstanceState(state: Parcelable?) {
    var restoredState = state
    if (restoredState is Bundle) {
      alpha = restoredState.getInt("alpha")
      hue = restoredState.getFloat("hue")
      sat = restoredState.getFloat("sat")
      colorVal = restoredState.getFloat("val")
      showAlphaPanel = restoredState.getBoolean("show_alpha")
      alphaSliderText = restoredState.getString("alpha_text")
      restoredState = restoredState.getParcelable("instanceState")
    }
    super.onRestoreInstanceState(restoredState)
  }

  private fun init(context: Context, attrs: AttributeSet?) {
    val a = context.obtainStyledAttributes(attrs, R.styleable.ColorPickerView)
    showAlphaPanel = a.getBoolean(R.styleable.ColorPickerView_cpv_alphaChannelVisible, false)
    alphaSliderText = a.getString(R.styleable.ColorPickerView_cpv_alphaChannelText)
    sliderTrackerColor = a.getColor(R.styleable.ColorPickerView_cpv_sliderColor, DEFAULT_SLIDER_COLOR)
    borderColor = a.getColor(R.styleable.ColorPickerView_cpv_borderColor, DEFAULT_BORDER_COLOR)
    a.recycle()

    applyThemeColors(context)

    huePanelWidthPx = DrawingUtils.dpToPx(context, HUE_PANEL_WDITH_DP.toFloat())
    alphaPanelHeightPx = DrawingUtils.dpToPx(context, ALPHA_PANEL_HEIGH_DP.toFloat())
    panelSpacingPx = DrawingUtils.dpToPx(context, PANEL_SPACING_DP.toFloat())
    circleTrackerRadiusPx = DrawingUtils.dpToPx(context, CIRCLE_TRACKER_RADIUS_DP.toFloat())
    sliderTrackerSizePx = DrawingUtils.dpToPx(context, SLIDER_TRACKER_SIZE_DP.toFloat())
    sliderTrackerOffsetPx = DrawingUtils.dpToPx(context, SLIDER_TRACKER_OFFSET_DP.toFloat())

    mRequiredPadding = resources.getDimensionPixelSize(R.dimen.cpv_required_padding)

    initPaintTools()

    isFocusable = true
    isFocusableInTouchMode = true
  }

  private fun applyThemeColors(c: Context) {
    val value = TypedValue()
    val a = c.obtainStyledAttributes(value.data, intArrayOf(android.R.attr.textColorSecondary))
    if (borderColor == DEFAULT_BORDER_COLOR) {
      borderColor = a.getColor(0, DEFAULT_BORDER_COLOR)
    }
    if (sliderTrackerColor == DEFAULT_SLIDER_COLOR) {
      sliderTrackerColor = a.getColor(0, DEFAULT_SLIDER_COLOR)
    }
    a.recycle()
  }

  private fun initPaintTools() {
    satValPaint = Paint()
    satValTrackerPaint = Paint().apply {
      style = Paint.Style.STROKE
      strokeWidth = DrawingUtils.dpToPx(context, 2f).toFloat()
      isAntiAlias = true
    }
    hueAlphaTrackerPaint = Paint().apply {
      color = sliderTrackerColor
      style = Paint.Style.STROKE
      strokeWidth = DrawingUtils.dpToPx(context, 2f).toFloat()
      isAntiAlias = true
    }
    alphaPaint = Paint()
    alphaTextPaint = Paint().apply {
      color = 0xff1c1c1c.toInt()
      textSize = DrawingUtils.dpToPx(context, 14f).toFloat()
      isAntiAlias = true
      textAlign = Paint.Align.CENTER
      isFakeBoldText = true
    }
    borderPaint = Paint()
  }

  override fun onDraw(canvas: Canvas) {
    if (drawingRect.width() <= 0 || drawingRect.height() <= 0) {
      return
    }
    drawSatValPanel(canvas)
    drawHuePanel(canvas)
    drawAlphaPanel(canvas)
  }

  private fun drawSatValPanel(canvas: Canvas) {
    val rect = satValRect

    if (BORDER_WIDTH_PX > 0) {
      borderPaint.color = borderColor
      canvas.drawRect(drawingRect.left.toFloat(), drawingRect.top.toFloat(), (rect.right + BORDER_WIDTH_PX).toFloat(), (rect.bottom + BORDER_WIDTH_PX).toFloat(), borderPaint)
    }

    if (valShader == null) {
      valShader = LinearGradient(rect.left.toFloat(), rect.top.toFloat(), rect.left.toFloat(), rect.bottom.toFloat(), 0xffffffff.toInt(), 0xff000000.toInt(), Shader.TileMode.CLAMP)
    }

    if (satValBackgroundCache == null || satValBackgroundCache!!.value != hue) {
      if (satValBackgroundCache == null) {
        satValBackgroundCache = BitmapCache()
      }
      if (satValBackgroundCache!!.bitmap == null) {
        satValBackgroundCache!!.bitmap = Bitmap.createBitmap(rect.width(), rect.height(), Bitmap.Config.ARGB_8888)
      }
      if (satValBackgroundCache!!.canvas == null) {
        satValBackgroundCache!!.canvas = Canvas(satValBackgroundCache!!.bitmap!!)
      }

      val rgb = Color.HSVToColor(floatArrayOf(hue, 1f, 1f))
      satShader = LinearGradient(rect.left.toFloat(), rect.top.toFloat(), rect.right.toFloat(), rect.top.toFloat(), 0xffffffff.toInt(), rgb, Shader.TileMode.CLAMP)

      val mShader = ComposeShader(valShader!!, satShader!!, PorterDuff.Mode.MULTIPLY)
      satValPaint.shader = mShader

      satValBackgroundCache!!.canvas!!.drawRect(
          0f, 0f,
          satValBackgroundCache!!.bitmap!!.width.toFloat(),
          satValBackgroundCache!!.bitmap!!.height.toFloat(),
          satValPaint
      )
      satValBackgroundCache!!.value = hue
    }

    canvas.drawBitmap(satValBackgroundCache!!.bitmap!!, null, rect, null)

    val p = satValToPoint(sat, colorVal)

    satValTrackerPaint.color = 0xff000000.toInt()
    canvas.drawCircle(p.x.toFloat(), p.y.toFloat(), (circleTrackerRadiusPx - DrawingUtils.dpToPx(context, 1f)).toFloat(), satValTrackerPaint)

    satValTrackerPaint.color = 0xffdddddd.toInt()
    canvas.drawCircle(p.x.toFloat(), p.y.toFloat(), circleTrackerRadiusPx.toFloat(), satValTrackerPaint)
  }

  private fun drawHuePanel(canvas: Canvas) {
    val rect = hueRect

    if (BORDER_WIDTH_PX > 0) {
      borderPaint.color = borderColor
      canvas.drawRect(
          (rect.left - BORDER_WIDTH_PX).toFloat(),
          (rect.top - BORDER_WIDTH_PX).toFloat(),
          (rect.right + BORDER_WIDTH_PX).toFloat(),
          (rect.bottom + BORDER_WIDTH_PX).toFloat(),
          borderPaint
      )
    }

    if (hueBackgroundCache == null) {
      hueBackgroundCache = BitmapCache().apply {
        bitmap = Bitmap.createBitmap(rect.width(), rect.height(), Bitmap.Config.ARGB_8888)
        this.canvas = Canvas(bitmap!!)
      }

      val hueColors = IntArray((rect.height() + 0.5f).toInt())
      var h = 360f
      for (i in hueColors.indices) {
        hueColors[i] = Color.HSVToColor(floatArrayOf(h, 1f, 1f))
        h -= 360f / hueColors.size
      }

      val linePaint = Paint().apply { strokeWidth = 0f }
      for (i in hueColors.indices) {
        linePaint.color = hueColors[i]
        hueBackgroundCache!!.canvas!!.drawLine(0f, i.toFloat(), hueBackgroundCache!!.bitmap!!.width.toFloat(), i.toFloat(), linePaint)
      }
    }

    canvas.drawBitmap(hueBackgroundCache!!.bitmap!!, null, rect, null)

    val p = hueToPoint(hue)

    val r = RectF().apply {
      left = (rect.left - sliderTrackerOffsetPx).toFloat()
      right = (rect.right + sliderTrackerOffsetPx).toFloat()
      top = (p.y - (sliderTrackerSizePx / 2)).toFloat()
      bottom = (p.y + (sliderTrackerSizePx / 2)).toFloat()
    }

    canvas.drawRoundRect(r, 2f, 2f, hueAlphaTrackerPaint)
  }

  private fun drawAlphaPanel(canvas: Canvas) {
    if (!showAlphaPanel || alphaRect == null || alphaPatternDrawable == null) return

    val rect = alphaRect!!

    if (BORDER_WIDTH_PX > 0) {
      borderPaint.color = borderColor
      canvas.drawRect(
          (rect.left - BORDER_WIDTH_PX).toFloat(),
          (rect.top - BORDER_WIDTH_PX).toFloat(),
          (rect.right + BORDER_WIDTH_PX).toFloat(),
          (rect.bottom + BORDER_WIDTH_PX).toFloat(),
          borderPaint
      )
    }

    alphaPatternDrawable?.draw(canvas)

    val hsv = floatArrayOf(hue, sat, colorVal)
    val color = Color.HSVToColor(hsv)
    val acolor = Color.HSVToColor(0, hsv)

    alphaShader = LinearGradient(rect.left.toFloat(), rect.top.toFloat(), rect.right.toFloat(), rect.top.toFloat(), color, acolor, Shader.TileMode.CLAMP)
    alphaPaint.shader = alphaShader

    canvas.drawRect(rect, alphaPaint)

    if (!alphaSliderText.isNullOrEmpty()) {
      canvas.drawText(
          alphaSliderText!!,
          rect.exactCenterX(),
          rect.exactCenterY() + DrawingUtils.dpToPx(context, 4f),
          alphaTextPaint
      )
    }

    val p = alphaToPoint(alpha)

    val r = RectF().apply {
      left = (p.x - (sliderTrackerSizePx / 2)).toFloat()
      right = (p.x + (sliderTrackerSizePx / 2)).toFloat()
      top = (rect.top - sliderTrackerOffsetPx).toFloat()
      bottom = (rect.bottom + sliderTrackerOffsetPx).toFloat()
    }

    canvas.drawRoundRect(r, 2f, 2f, hueAlphaTrackerPaint)
  }

  private fun hueToPoint(hue: Float): Point {
    val rect = hueRect
    val height = rect.height().toFloat()
    val p = Point()
    p.y = (height - (hue * height / 360f) + rect.top).toInt()
    p.x = rect.left
    return p
  }

  private fun satValToPoint(sat: Float, colorVal: Float): Point {
    val rect = satValRect
    val height = rect.height().toFloat()
    val width = rect.width().toFloat()
    val p = Point()
    p.x = (sat * width + rect.left).toInt()
    p.y = ((1f - colorVal) * height + rect.top).toInt()
    return p
  }

  private fun alphaToPoint(alpha: Int): Point {
    val rect = alphaRect!!
    val width = rect.width().toFloat()
    val p = Point()
    p.x = (width - (alpha * width / 255f) + rect.left).toInt()
    p.y = rect.top
    return p
  }

  private fun pointToSatVal(x: Float, y: Float): FloatArray {
    var rx = x
    var ry = y
    val rect = satValRect
    val result = FloatArray(2)
    val width = rect.width().toFloat()
    val height = rect.height().toFloat()

    rx = when {
      rx < rect.left -> 0f
      rx > rect.right -> width
      else -> rx - rect.left
    }

    ry = when {
      ry < rect.top -> 0f
      ry > rect.bottom -> height
      else -> ry - rect.top
    }

    result[0] = 1.0f / width * rx
    result[1] = 1.0f - (1.0f / height * ry)
    return result
  }

  private fun pointToHue(y: Float): Float {
    var ry = y
    val rect = hueRect
    val height = rect.height().toFloat()
    ry = when {
      ry < rect.top -> 0f
      ry > rect.bottom -> height
      else -> ry - rect.top
    }
    return 360f - (ry * 360f / height)
  }

  private fun pointToAlpha(x: Int): Int {
    var rx = x
    val rect = alphaRect!!
    val width = rect.width()
    rx = when {
      rx < rect.left -> 0
      rx > rect.right -> width
      else -> rx - rect.left
    }
    return 0xff - (rx * 0xff / width)
  }

  override fun onTouchEvent(event: MotionEvent): Boolean {
    var update = false
    when (event.action) {
      MotionEvent.ACTION_DOWN -> {
        startTouchPoint = Point(event.x.toInt(), event.y.toInt())
        update = moveTrackersIfNeeded(event)
      }
      MotionEvent.ACTION_MOVE -> {
        update = moveTrackersIfNeeded(event)
      }
      MotionEvent.ACTION_UP -> {
        startTouchPoint = null
        update = moveTrackersIfNeeded(event)
      }
    }

    if (update) {
      onColorChangedListener?.onColorChanged(Color.HSVToColor(alpha, floatArrayOf(hue, sat, colorVal)))
      invalidate()
      return true
    }
    return super.onTouchEvent(event)
  }

  private fun moveTrackersIfNeeded(event: MotionEvent): Boolean {
    val point = startTouchPoint ?: return false
    val startX = point.x
    val startY = point.y

    return if (hueRect.contains(startX, startY)) {
      hue = pointToHue(event.y)
      true
    } else if (satValRect.contains(startX, startY)) {
      val result = pointToSatVal(event.x, event.y)
      sat = result[0]
      colorVal = result[1]
      true
    } else if (alphaRect != null && alphaRect!!.contains(startX, startY)) {
      alpha = pointToAlpha(event.x.toInt())
      true
    } else {
      false
    }
  }

  override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
    val finalWidth: Int
    val finalHeight: Int

    val widthMode = MeasureSpec.getMode(widthMeasureSpec)
    val heightMode = MeasureSpec.getMode(heightMeasureSpec)

    val widthAllowed = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
    val heightAllowed = MeasureSpec.getSize(heightMeasureSpec) - paddingBottom - paddingTop

    if (widthMode == MeasureSpec.EXACTLY || heightMode == MeasureSpec.EXACTLY) {
      if (widthMode == MeasureSpec.EXACTLY && heightMode != MeasureSpec.EXACTLY) {
        var h = widthAllowed - panelSpacingPx - huePanelWidthPx
        if (showAlphaPanel) {
          h += panelSpacingPx + alphaPanelHeightPx
        }
        finalHeight = if (h > heightAllowed) heightAllowed else h
        finalWidth = widthAllowed
      } else if (heightMode == MeasureSpec.EXACTLY && widthMode != MeasureSpec.EXACTLY) {
        var w = heightAllowed + panelSpacingPx + huePanelWidthPx
        if (showAlphaPanel) {
          w -= (panelSpacingPx + alphaPanelHeightPx)
        }
        finalWidth = if (w > widthAllowed) widthAllowed else w
        finalHeight = heightAllowed
      } else {
        finalWidth = widthAllowed
        finalHeight = heightAllowed
      }
    } else {
      val widthNeeded = heightAllowed + panelSpacingPx + huePanelWidthPx
      val heightNeeded = widthAllowed - panelSpacingPx - huePanelWidthPx

      var wNeeded = widthNeeded
      var hNeeded = heightNeeded
      if (showAlphaPanel) {
        wNeeded -= (panelSpacingPx + alphaPanelHeightPx)
        hNeeded += panelSpacingPx + alphaPanelHeightPx
      }

      val widthOk = wNeeded <= widthAllowed
      val heightOk = hNeeded <= heightAllowed

      if (widthOk && heightOk) {
        finalWidth = widthAllowed
        finalHeight = hNeeded
      } else if (!heightOk && widthOk) {
        finalHeight = heightAllowed
        finalWidth = wNeeded
      } else if (!widthOk && heightOk) {
        finalHeight = hNeeded
        finalWidth = widthAllowed
      } else {
        finalHeight = heightAllowed
        finalWidth = widthAllowed
      }
    }

    setMeasuredDimension(finalWidth + paddingLeft + paddingRight, finalHeight + paddingTop + paddingBottom)
  }

  override fun getPaddingTop(): Int = Math.max(super.getPaddingTop(), mRequiredPadding)
  override fun getPaddingBottom(): Int = Math.max(super.getPaddingBottom(), mRequiredPadding)
  override fun getPaddingLeft(): Int = Math.max(super.getPaddingLeft(), mRequiredPadding)
  override fun getPaddingRight(): Int = Math.max(super.getPaddingRight(), mRequiredPadding)

  override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
    super.onSizeChanged(w, h, oldw, oldh)

    drawingRect = Rect(paddingLeft, paddingTop, w - paddingRight, h - paddingBottom)

    valShader = null
    satShader = null
    alphaShader = null
    satValBackgroundCache = null
    hueBackgroundCache = null

    setUpSatValRect()
    setUpHueRect()
    setUpAlphaRect()
  }

  private fun setUpSatValRect() {
    val dRect = drawingRect
    val left = dRect.left + BORDER_WIDTH_PX
    val top = dRect.top + BORDER_WIDTH_PX
    val bottom = dRect.bottom - BORDER_WIDTH_PX - if (showAlphaPanel) (alphaPanelHeightPx + panelSpacingPx) else 0
    val right = dRect.right - BORDER_WIDTH_PX - panelSpacingPx - huePanelWidthPx
    satValRect = Rect(left, top, right, bottom)
  }

  private fun setUpHueRect() {
    val dRect = drawingRect
    val left = dRect.right - huePanelWidthPx + BORDER_WIDTH_PX
    val top = dRect.top + BORDER_WIDTH_PX
    val bottom = dRect.bottom - BORDER_WIDTH_PX - if (showAlphaPanel) (panelSpacingPx + alphaPanelHeightPx) else 0
    val right = dRect.right - BORDER_WIDTH_PX
    hueRect = Rect(left, top, right, bottom)
  }

  private fun setUpAlphaRect() {
    if (!showAlphaPanel) return
    val dRect = drawingRect
    val left = dRect.left + BORDER_WIDTH_PX
    val top = dRect.bottom - alphaPanelHeightPx + BORDER_WIDTH_PX
    val bottom = dRect.bottom - BORDER_WIDTH_PX
    val right = dRect.right - BORDER_WIDTH_PX
    alphaRect = Rect(left, top, right, bottom)

    alphaPatternDrawable = AlphaPatternDrawable(DrawingUtils.dpToPx(context, 4f)).apply {
      setBounds(alphaRect!!.left, alphaRect!!.top, alphaRect!!.right, alphaRect!!.bottom)
    }
  }

  fun setOnColorChangedListener(listener: OnColorChangedListener?) {
    onColorChangedListener = listener
  }

  fun getColor(): Int = Color.HSVToColor(alpha, floatArrayOf(hue, sat, colorVal))

  fun setColor(color: Int) {
    setColor(color, false)
  }

  fun setColor(color: Int, callback: Boolean) {
    val a = Color.alpha(color)
    val r = Color.red(color)
    val b = Color.blue(color)
    val g = Color.green(color)

    val hsv = FloatArray(3)
    Color.RGBToHSV(r, g, b, hsv)

    alpha = a
    hue = hsv[0]
    sat = hsv[1]
    colorVal = hsv[2]

    if (callback && onColorChangedListener != null) {
      onColorChangedListener?.onColorChanged(Color.HSVToColor(alpha, floatArrayOf(hue, sat, colorVal)))
    }
    invalidate()
  }

  fun setAlphaSliderVisible(visible: Boolean) {
    if (showAlphaPanel != visible) {
      showAlphaPanel = visible
      valShader = null
      satShader = null
      alphaShader = null
      hueBackgroundCache = null
      satValBackgroundCache = null
      requestLayout()
    }
  }

  fun getSliderTrackerColor(): Int = sliderTrackerColor

  fun setSliderTrackerColor(color: Int) {
    sliderTrackerColor = color
    hueAlphaTrackerPaint.color = sliderTrackerColor
    invalidate()
  }

  fun getBorderColor(): Int = borderColor

  fun setBorderColor(color: Int) {
    borderColor = color
    invalidate()
  }

  fun setAlphaSliderText(res: Int) {
    setAlphaSliderText(context.getString(res))
  }

  fun getAlphaSliderText(): String? = alphaSliderText

  fun setAlphaSliderText(text: String?) {
    alphaSliderText = text
    invalidate()
  }

  interface OnColorChangedListener {
    fun onColorChanged(newColor: Int)
  }

  private class BitmapCache {
    var canvas: Canvas? = null
    var bitmap: Bitmap? = null
    var value = 0f
  }

  companion object {
    private const val DEFAULT_BORDER_COLOR = 0xFF6E6E6E.toInt()
    private const val DEFAULT_SLIDER_COLOR = 0xFFBDBDBD.toInt()

    private const val HUE_PANEL_WDITH_DP = 30
    private const val ALPHA_PANEL_HEIGH_DP = 20
    private const val PANEL_SPACING_DP = 10
    private const val CIRCLE_TRACKER_RADIUS_DP = 5
    private const val SLIDER_TRACKER_SIZE_DP = 4
    private const val SLIDER_TRACKER_OFFSET_DP = 2

    private const val BORDER_WIDTH_PX = 1
  }
}
