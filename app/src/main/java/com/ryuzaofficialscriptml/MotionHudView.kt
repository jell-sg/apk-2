package com.ryuzaofficialscriptml

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.Matrix
import android.os.SystemClock
import android.view.View
import android.animation.ValueAnimator

/** Decorative motion never determines operational status. Callers provide real progress/results. */
class MotionHudView(context: Context, private val quality: () -> String, private val themeAccent: () -> Int) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val path = Path()
    private val sweepMatrix = Matrix()
    private var sweepColor = 0
    private var sweep: SweepGradient? = null
    private var mode = "shield"
    private var target = -1
    private var displayed = 0f
    private var state = "idle"
    private var lastFrame = 0L
    private var resultAt = 0L
    private var angle = 0f
    private fun moving() = quality() != "Lite" && ValueAnimator.areAnimatorsEnabled()
    fun configure(kind: String, status: String = "idle", progress: Int? = null) {
        if (mode != kind || state != status) { resultAt = SystemClock.elapsedRealtime(); if (status == "running" && state != "running") displayed = 0f }
        mode = kind; state = status; target = progress?.coerceIn(0, 100) ?: -1
        if (status == "success") { target = 100; displayed = 100f }
        if (!moving()) displayed = target.coerceAtLeast(0).toFloat()
        invalidate()
    }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); lastFrame = 0L; invalidate() }
    override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(visibility); if (visibility == VISIBLE) { lastFrame = 0L; invalidate() } }
    override fun onVisibilityChanged(changedView: View, visibility: Int) { super.onVisibilityChanged(changedView, visibility); if (visibility == VISIBLE) { lastFrame = 0L; invalidate() } }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val now = SystemClock.elapsedRealtime()
        val dt = if (lastFrame == 0L) 0f else (now - lastFrame).coerceIn(0L, 80L).toFloat()
        lastFrame = now
        val animate = moving()
        if (animate) angle = (angle + dt * 0.035f) % 360f
        if (target >= 0) displayed = if (!animate || state == "success") target.toFloat() else displayed + (target - displayed) * (dt / 160f).coerceIn(0f, 1f)
        val radius = minOf(width, height) * 0.38f
        if (radius <= 0f) return
        val accent = if (state == "error") Color.rgb(255,145,153) else themeAccent()
        val low = Color.rgb(16+Color.red(accent)/14, 20+Color.green(accent)/14, 25+Color.blue(accent)/14)
        val line = Color.rgb(28+Color.red(accent)/5, 32+Color.green(accent)/5, 38+Color.blue(accent)/5)
        canvas.save(); canvas.translate(width / 2f, height / 2f)
        paint.style = Paint.Style.FILL; paint.color = low; canvas.drawCircle(0f,0f,radius * .78f,paint)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = radius * .035f; paint.color = line
        canvas.drawCircle(0f,0f,radius,paint); canvas.drawCircle(0f,0f,radius*.81f,paint)
        for (i in 0 until 36) {
            canvas.save(); canvas.rotate(i * 10f); paint.color = if (i % 3 == 0) accent else line
            canvas.drawLine(0f,-radius*1.08f,0f,-radius*(if(i%3==0)1.15f else 1.11f),paint); canvas.restore()
        }
        rect.set(-radius,-radius,radius,radius); paint.strokeWidth = radius*.085f; paint.strokeCap = Paint.Cap.ROUND; paint.color = accent
        if (mode == "progress" && target >= 0) {
            if (sweep == null || sweepColor != accent) {
                sweepColor=accent
                val dim=Color.rgb(Color.red(accent)*2/5,Color.green(accent)*2/5,Color.blue(accent)*2/5)
                sweep=SweepGradient(0f,0f,intArrayOf(dim,accent,accent),floatArrayOf(0f,.45f,1f))
            }
            sweepMatrix.reset(); sweepMatrix.setRotate(-90f); sweep?.setLocalMatrix(sweepMatrix)
            if(state!="error") paint.shader=sweep
            canvas.drawArc(rect,-90f,displayed*3.6f,false,paint)
            paint.shader=null
        }
        else if (state != "success" && state != "error") canvas.drawArc(rect,if(animate) angle-90f else -90f,96f,false,paint)
        else if (state == "success") canvas.drawCircle(0f,0f,radius,paint)
        if (mode == "radar") {
            paint.strokeWidth=radius*.025f; paint.color=line; canvas.drawCircle(0f,0f,radius*.52f,paint); canvas.drawLine(-radius*.72f,0f,radius*.72f,0f,paint); canvas.drawLine(0f,-radius*.72f,0f,radius*.72f,paint)
            if (state == "running") { paint.color=accent; canvas.save(); canvas.rotate(angle); canvas.drawLine(0f,0f,0f,-radius*.73f,paint); canvas.restore() }
        }
        paint.strokeWidth=radius*.075f; paint.color=accent; paint.strokeJoin=Paint.Join.ROUND; path.reset()
        if (state == "error") { canvas.drawLine(0f,-radius*.4f,0f,radius*.12f,paint); paint.style=Paint.Style.FILL; canvas.drawCircle(0f,radius*.38f,radius*.045f,paint) }
        else if (state == "success") { path.moveTo(-radius*.35f,0f); path.lineTo(-radius*.08f,radius*.27f); path.lineTo(radius*.4f,-radius*.32f); canvas.drawPath(path,paint) }
        else if (mode == "shield") { path.moveTo(0f,-radius*.53f); path.lineTo(radius*.43f,-radius*.32f); path.lineTo(radius*.36f,radius*.23f); path.lineTo(0f,radius*.55f); path.lineTo(-radius*.36f,radius*.23f); path.lineTo(-radius*.43f,-radius*.32f); path.close(); canvas.drawPath(path,paint); path.reset(); path.moveTo(-radius*.18f,0f);path.lineTo(-radius*.03f,radius*.16f);path.lineTo(radius*.23f,-radius*.16f);canvas.drawPath(path,paint) }
        else if (mode == "progress") { paint.style=Paint.Style.FILL; paint.textAlign=Paint.Align.CENTER; paint.textSize=radius*.47f; paint.typeface=android.graphics.Typeface.DEFAULT_BOLD; canvas.drawText(if(target<0) "…" else "$target%",0f,radius*.16f,paint) }
        else if (mode != "radar") { path.moveTo(radius*.10f,-radius*.53f); path.lineTo(-radius*.35f,radius*.08f); path.lineTo(0f,radius*.08f); path.lineTo(-radius*.10f,radius*.53f); path.lineTo(radius*.36f,-radius*.08f);path.lineTo(0f,-radius*.08f); path.close(); canvas.drawPath(path,paint) }
        val burst = (now-resultAt)/700f
        if (state == "success" && quality() == "Ultra" && animate && burst in 0f..1f) {
            paint.style=Paint.Style.FILL; paint.color=Color.argb(((1f-burst)*190).toInt(),Color.red(accent),Color.green(accent),Color.blue(accent))
            for (i in 0 until 8) { canvas.save();canvas.rotate(i*45f);canvas.drawCircle(0f,-radius*(.8f+burst*.35f),radius*.035f,paint);canvas.restore() }
        }
        canvas.restore(); paint.strokeCap=Paint.Cap.BUTT
        val settling = target >= 0 && kotlin.math.abs(displayed-target)>0.3f
        val looping = (state == "running" && (mode != "progress" || target < 0)) || (state == "idle" && mode != "progress")
        if (animate && isShown && windowVisibility == VISIBLE && isAttachedToWindow && (looping || settling || (state=="success" && quality()=="Ultra" && burst<1f))) postInvalidateDelayed(if(quality()=="Ultra") 16L else 33L)
    }
}
