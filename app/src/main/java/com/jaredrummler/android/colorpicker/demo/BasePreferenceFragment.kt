package com.jaredrummler.android.colorpicker.demo

import android.annotation.SuppressLint
import android.os.Build
import android.view.View
import android.view.ViewGroup
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceGroupAdapter
import androidx.preference.PreferenceScreen
import androidx.preference.PreferenceViewHolder
import androidx.recyclerview.widget.RecyclerView

abstract class BasePreferenceFragment : PreferenceFragmentCompat() {

  override fun onCreateAdapter(preferenceScreen: PreferenceScreen): RecyclerView.Adapter<*> {
    return object : PreferenceGroupAdapter(preferenceScreen) {
      @SuppressLint("RestrictedApi")
      override fun onBindViewHolder(holder: PreferenceViewHolder, position: Int) {
        super.onBindViewHolder(holder, position)
        val preference = getItem(position)
        if (preference is PreferenceCategory) {
          setZeroPaddingToLayoutChildren(holder.itemView)
        } else {
          val iconFrame = holder.itemView.findViewById<View>(android.R.id.icon_frame)
          iconFrame?.visibility = if (preference?.icon == null) View.GONE else View.VISIBLE
        }
      }
    }
  }

  private fun setZeroPaddingToLayoutChildren(view: View) {
    if (view !is ViewGroup) return
    val childCount = view.childCount
    for (i in 0 until childCount) {
      setZeroPaddingToLayoutChildren(view.getChildAt(i))
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
        view.setPaddingRelative(0, view.paddingTop, view.paddingEnd, view.paddingBottom)
      } else {
        view.setPadding(0, view.paddingTop, view.paddingRight, view.paddingBottom)
      }
    }
  }
}
