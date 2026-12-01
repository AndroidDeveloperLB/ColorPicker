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

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable

/**
 * This drawable will draw a simple white and gray chessboard pattern.
 * It's the pattern you will often see as a background behind a partly transparent image in many applications.
 */
internal class AlphaPatternDrawable(private var rectangleSize: Int = 10) : Drawable() {

  private val paint = Paint()
  private val paintWhite = Paint().apply { color = 0xFFFFFFFF.toInt() }
  private val paintGray = Paint().apply { color = 0xFFCBCBCB.toInt() }

  private var numRectanglesHorizontal = 0
  private var numRectanglesVertical = 0

  private var bitmap: Bitmap? = null

  override fun draw(canvas: Canvas) {
    bitmap?.let {
      if (!it.isRecycled) {
        canvas.drawBitmap(it, null, bounds, paint)
      }
    }
  }

  @Suppress("DEPRECATION")
  override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

  override fun setAlpha(alpha: Int) {
    throw UnsupportedOperationException("Alpha is not supported by this drawable.")
  }

  override fun setColorFilter(cf: ColorFilter?) {
    throw UnsupportedOperationException("ColorFilter is not supported by this drawable.")
  }

  override fun onBoundsChange(bounds: Rect) {
    super.onBoundsChange(bounds)
    val height = bounds.height()
    val width = bounds.width()
    numRectanglesHorizontal = Math.ceil((width.toFloat() / rectangleSize).toDouble()).toInt()
    numRectanglesVertical = Math.ceil((height.toFloat() / rectangleSize).toDouble()).toInt()
    generatePatternBitmap()
  }

  private fun generatePatternBitmap() {
    val width = bounds.width()
    val height = bounds.height()
    if (width <= 0 || height <= 0) {
      return
    }

    bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap!!)

    val r = Rect()
    var verticalStartWhite = true
    for (i in 0..numRectanglesVertical) {
      var isWhite = verticalStartWhite
      for (j in 0..numRectanglesHorizontal) {
        r.top = i * rectangleSize
        r.left = j * rectangleSize
        r.bottom = r.top + rectangleSize
        r.right = r.left + rectangleSize
        canvas.drawRect(r, if (isWhite) paintWhite else paintGray)
        isWhite = !isWhite
      }
      verticalStartWhite = !verticalStartWhite
    }
  }
}
