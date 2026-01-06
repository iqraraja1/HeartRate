package com.example.widgets.helpers

import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.viewpager2.widget.ViewPager2
import com.example.widgets.R

class FadeScalePageTransformer : ViewPager2.PageTransformer {
    override fun transformPage(page: View, position: Float) {

        val image = page.findViewById<ImageView>(R.id.customFaceView)
        val textView = page.findViewById<TextView>(R.id.tvTitleMood)

        // ⭐ Keep image fixed (counter movement)
        image.translationX = -position * page.width

        // ⭐ Animate text slightly
        //        text.translationX = position * page.width * 0.5f


    }
}