package com.truthdare.spinthebottle.ui.helper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.core.content.res.ResourcesCompat

class ShapeClickOverlay @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private var bitmap: Bitmap? = null
    var onShapeClick: (() -> Unit)? = null
    private var backgroundResId: Int = 0

    override fun setBackgroundResource(resId: Int) {
        backgroundResId = resId
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0 && backgroundResId != 0) {
            bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val drawable = ResourcesCompat.getDrawable(resources, backgroundResId, null)
            drawable?.setBounds(0, 0, w, h)
            drawable?.draw(Canvas(bitmap!!))
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            val x = event.x.toInt()
            val y = event.y.toInt()
            if (x >= 0 && x < width && y >= 0 && y < height) {
                bitmap?.let {
                    val pixel = it.getPixel(x, y)
                    val alpha = android.graphics.Color.alpha(pixel)
                    if (alpha > 0) {
                        onShapeClick?.invoke()
                        return true
                    }
                }
            }
            return false
        }
        return super.onTouchEvent(event)
    }
}