package com.ryuzaofficialscriptml

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.View
import kotlin.math.sin

/** Decorative accent ribbon. No background tasks or simulated engine state. */
internal class AuroraView(context: Context, private val accent: () -> Int, private val quality: () -> String) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val wave = Path()
    override fun onAttachedToWindow() { super.onAttachedToWindow(); invalidate() }
    override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(visibility); if (visibility == VISIBLE) invalidate() }
    override fun onVisibilityChanged(changedView: View, visibility: Int) { super.onVisibilityChanged(changedView, visibility); if (visibility == VISIBLE) invalidate() }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return
        val animate = quality() != "Lite" && ValueAnimator.areAnimatorsEnabled()
        val t = if (animate) (SystemClock.elapsedRealtime() % 12000L) / 12000f * 6.283185f else 0f
        val w = width.toFloat(); val h = height.toFloat(); val c = accent()
        fun color(alpha: Int) = Color.argb(alpha, Color.red(c), Color.green(c), Color.blue(c))
        for (i in 0..2) {
            val offset = sin(t + i * .65f) * h * .055f
            wave.reset(); wave.moveTo(-w*.1f, h*(.82f+i*.07f)+offset)
            wave.cubicTo(w*.26f,h*.99f+offset,w*.45f,h*.19f+offset,w*1.08f,h*(.38f+i*.085f)+offset)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = h*(.065f-i*.012f)
            paint.shader = LinearGradient(0f,h,w,0f,intArrayOf(color(0),color(38+i*14),color(135-i*20),color(0)),null,Shader.TileMode.CLAMP)
            canvas.drawPath(wave,paint)
        }
        paint.shader=null; paint.style=Paint.Style.FILL
        for(i in 0..5) {
            paint.color=color(40+i*10)
            val x=w*(.56f+i*.073f); val y=h*(.2f+(i%3)*.19f)+sin(t+i)*h*.035f
            canvas.drawCircle(x,y,resources.displayMetrics.density*(1f+i%2),paint)
        }
        if (animate && isAttachedToWindow && isShown && windowVisibility == VISIBLE && hasWindowFocus()) postInvalidateDelayed(if (quality()=="Ultra") 16L else 50L)
    }
    override fun onWindowFocusChanged(hasWindowFocus: Boolean) { super.onWindowFocusChanged(hasWindowFocus); if (hasWindowFocus) invalidate() }
}
