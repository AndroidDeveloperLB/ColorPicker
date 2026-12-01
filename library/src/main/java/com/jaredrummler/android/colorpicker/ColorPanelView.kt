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
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Parcelable
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Toast
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import java.util.Locale

open class ColorPanelView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0
) : View(context, attrs, defStyle) {

  private var alphaPattern: Drawable? = null
  private lateinit var borderPaint: Paint
  private lateinit var colorPaint: Paint
  private var alphaPaint: Paint? = null
  private var originalPaint: Paint? = null
  private var drawingRect: Rect? = null
  private var colorRect: Rect? = null
  private var centerRect = RectF()
  private var showOldColor = false

  private var borderWidthPx = 0
  var borderColor: Int = DEFAULT_BORDER_COLOR
    set(value) {
      field = value
      invalidate()
    }
  var color: Int = Color.BLACK
    set(value) {
      field = value
      invalidate()
    }
  @ColorShape
  var shape: Int = ColorShape.CIRCLE
    set(value) {
      field = value
      invalidate()
    }

  init {
    init(context, attrs)
  }

  override fun onSaveInstanceState(): Parcelable {
    return Bundle().apply {
      putParcelable("instanceState", super.onSaveInstanceState())
      putInt("color", color)
    }
  }

  override fun onRestoreInstanceState(state: Parcelable?) {
    var restoredState = state
    if (restoredState is Bundle) {
      color = restoredState.getInt("color")
      restoredState = restoredState.getParcelable("instanceState")
    }
    super.onRestoreInstanceState(restoredState)
  }

  private fun init(context: Context, attrs: AttributeSet?) {
    val a = context.obtainStyledAttributes(attrs, R.styleable.ColorPanelView)
    shape = a.getInt(R.styleable.ColorPanelView_cpv_colorShape, ColorShape.CIRCLE)
    showOldColor = a.getBoolean(R.styleable.ColorPanelView_cpv_showOldColor, false)
    if (showOldColor && shape != ColorShape.CIRCLE) {
      throw IllegalStateException("Color preview is only available in circle mode")
    }
    borderColor = a.getColor(R.styleable.ColorPanelView_cpv_borderColor, DEFAULT_BORDER_COLOR)
    a.recycle()

    if (borderColor == DEFAULT_BORDER_COLOR) {
      val value = TypedValue()
      val typedArray = context.obtainStyledAttributes(value.data, intArrayOf(android.R.attr.textColorSecondary))
      borderColor = typedArray.getColor(0, borderColor)
      typedArray.recycle()
    }
    borderWidthPx = DrawingUtils.dpToPx(context, 1f)
    borderPaint = Paint().apply { isAntiAlias = true }
    colorPaint = Paint().apply { isAntiAlias = true }
    if (showOldColor) {
      originalPaint = Paint()
    }
    if (shape == ColorShape.CIRCLE) {
      val drawable = ContextCompat.getDrawable(context, R.drawable.cpv_alpha) as BitmapDrawable
      val bitmap = drawable.bitmap
      alphaPaint = Paint().apply { isAntiAlias = true }
      val shader = BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
      alphaPaint?.shader = shader
    }
  }

  override fun onDraw(canvas: Canvas) {
    borderPaint.color = borderColor
    colorPaint.color = color
    if (shape == ColorShape.SQUARE) {
      drawingRect?.let { dRect ->
        if (borderWidthPx > 0) {
          canvas.drawRect(dRect, borderPaint)
        }
        alphaPattern?.draw(canvas)
        colorRect?.let { canvas.drawRect(it, colorPaint) }
      }
    } else if (shape == ColorShape.CIRCLE) {
      val outerRadius = measuredWidth / 2f
      val cx = measuredWidth / 2f
      val cy = measuredHeight / 2f
      if (borderWidthPx > 0) {
        canvas.drawCircle(cx, cy, outerRadius, borderPaint)
      }
      if (Color.alpha(color) < 255) {
        alphaPaint?.let { canvas.drawCircle(cx, cy, outerRadius - borderWidthPx, it) }
      }
      if (showOldColor) {
        originalPaint?.let { canvas.drawArc(centerRect, 90f, 180f, true, it) }
        canvas.drawArc(centerRect, 270f, 180f, true, colorPaint)
      } else {
        canvas.drawCircle(cx, cy, outerRadius - borderWidthPx, colorPaint)
      }
    }
  }

  override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
    if (shape == ColorShape.SQUARE) {
      val width = MeasureSpec.getSize(widthMeasureSpec)
      val height = MeasureSpec.getSize(heightMeasureSpec)
      setMeasuredDimension(width, height)
    } else if (shape == ColorShape.CIRCLE) {
      super.onMeasure(widthMeasureSpec, widthMeasureSpec)
      setMeasuredDimension(measuredWidth, measuredWidth)
    } else {
      super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }
  }

  override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
    super.onSizeChanged(w, h, oldw, oldh)
    if (shape == ColorShape.SQUARE || showOldColor) {
      drawingRect = Rect().apply {
        left = paddingLeft
        right = w - paddingRight
        top = paddingTop
        bottom = h - paddingBottom
      }
      if (showOldColor) {
        setUpCenterRect()
      } else {
        setUpColorRect()
      }
    }
  }

  private fun setUpCenterRect() {
    drawingRect?.let { dRect ->
      val left = dRect.left + borderWidthPx
      val top = dRect.top + borderWidthPx
      val bottom = dRect.bottom - borderWidthPx
      val right = dRect.right - borderWidthPx
      centerRect = RectF(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())
    }
  }

  private fun setUpColorRect() {
    drawingRect?.let { dRect ->
      val left = dRect.left + borderWidthPx
      val top = dRect.top + borderWidthPx
      val bottom = dRect.bottom - borderWidthPx
      val right = dRect.right - borderWidthPx
      colorRect = Rect(left, top, right, bottom)
      alphaPattern = AlphaPatternDrawable(DrawingUtils.dpToPx(context, 4f)).apply {
        setBounds(colorRect!!.left, colorRect!!.top, colorRect!!.right, colorRect!!.bottom)
      }
    }
  }

  fun setOriginalColor(@ColorInt color: Int) {
    originalPaint?.color = color
  }

  fun showHint() {
    val screenPos = IntArray(2)
    val displayFrame = Rect()
    getLocationOnScreen(screenPos)
    getWindowVisibleDisplayFrame(displayFrame)
    val context = context
    val width = width
    val height = height
    val midy = screenPos[1] + height / 2
    var referenceX = screenPos[0] + width / 2
    if (ViewCompat.getLayoutDirection(this) == ViewCompat.LAYOUT_DIRECTION_LTR) {
      val screenWidth = context.resources.displayMetrics.widthPixels
      referenceX = screenWidth - referenceX
    }
    val hint = StringBuilder("#")
    if (Color.alpha(color) != 255) {
      hint.append(Integer.toHexString(color).uppercase(Locale.ENGLISH))
    } else {
      hint.append(String.format(Locale.ENGLISH, "%06X", 0xFFFFFF and color).uppercase(Locale.ENGLISH))
    }
    val cheatSheet = Toast.makeText(context, hint.toString(), Toast.LENGTH_SHORT)
    if (midy < displayFrame.height()) {
      cheatSheet.setGravity(Gravity.TOP or GravityCompat.END, referenceX, screenPos[1] + height - displayFrame.top)
    } else {
      cheatSheet.setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, 0, height)
    }
    cheatSheet.show()
  }

  companion object {
    private const val DEFAULT_BORDER_COLOR = 0xFF6E6E6E.toInt()
  }
}
