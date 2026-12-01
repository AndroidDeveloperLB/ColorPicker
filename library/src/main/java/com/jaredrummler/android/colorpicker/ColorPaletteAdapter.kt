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
import android.graphics.Color
import android.graphics.PorterDuff
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import androidx.core.graphics.ColorUtils

internal class ColorPaletteAdapter(
    val listener: OnColorSelectedListener,
    val colors: IntArray,
    var selectedPosition: Int,
    @ColorShape var colorShape: Int
) : BaseAdapter() {

  override fun getCount(): Int = colors.size

  override fun getItem(position: Int): Any = colors[position]

  override fun getItemId(position: Int): Long = position.toLong()

  override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
    val holder: ViewHolder
    val view: View
    if (convertView == null) {
      holder = ViewHolder(parent.context)
      view = holder.view
    } else {
      view = convertView
      holder = view.tag as ViewHolder
    }
    holder.setup(position)
    return view
  }

  fun selectNone() {
    selectedPosition = -1
    notifyDataSetChanged()
  }

  interface OnColorSelectedListener {
    fun onColorSelected(color: Int)
  }

  inner class ViewHolder(context: Context) {
    val view: View
    val colorPanelView: ColorPanelView
    val imageView: ImageView
    val originalBorderColor: Int

    init {
      val layoutResId = if (colorShape == ColorShape.SQUARE) {
        R.layout.cpv_color_item_square
      } else {
        R.layout.cpv_color_item_circle
      }
      view = View.inflate(context, layoutResId, null)
      colorPanelView = view.findViewById(R.id.cpv_color_panel_view)
      imageView = view.findViewById(R.id.cpv_color_image_view)
      originalBorderColor = colorPanelView.borderColor
      view.tag = this
    }

    fun setup(position: Int) {
      val color = colors[position]
      val alpha = Color.alpha(color)
      colorPanelView.color = color
      imageView.setImageResource(if (selectedPosition == position) R.drawable.cpv_preset_checked else 0)
      if (alpha != 255) {
        if (alpha <= ColorPickerDialog.ALPHA_THRESHOLD) {
          colorPanelView.borderColor = color or 0xFF000000.toInt()
          imageView.setColorFilter(Color.BLACK, PorterDuff.Mode.SRC_IN)
        } else {
          colorPanelView.borderColor = originalBorderColor
          imageView.setColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
        }
      } else {
        setColorFilter(position)
      }
      setOnClickListener(position)
    }

    private fun setOnClickListener(position: Int) {
      colorPanelView.setOnClickListener {
        if (selectedPosition != position) {
          selectedPosition = position
          notifyDataSetChanged()
        }
        listener.onColorSelected(colors[position])
      }
      colorPanelView.setOnLongClickListener {
        colorPanelView.showHint()
        true
      }
    }

    private fun setColorFilter(position: Int) {
      if (position == selectedPosition && ColorUtils.calculateLuminance(colors[position]) >= 0.65) {
        imageView.setColorFilter(Color.BLACK, PorterDuff.Mode.SRC_IN)
      } else {
        imageView.setColorFilter(null)
      }
    }
  }
}
