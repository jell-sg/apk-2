package com.ryuzaofficialscriptml

import android.content.Context
import android.graphics.Rect
import android.view.View
import android.view.ViewTreeObserver

/** Only schedule frames for visible content; resume when scrolling or returning to the window. */
open class VisibleMotionView(context: Context) : View(context) {
    private val visibleBounds = Rect()
    private var wasVisible = false
    private var observed: ViewTreeObserver? = null
    private val scrollListener = ViewTreeObserver.OnScrollChangedListener {
        val visible = motionVisible()
        if (visible && !wasVisible) invalidate()
        wasVisible = visible
    }
    protected fun motionVisible(): Boolean = isAttachedToWindow && isShown &&
        windowVisibility == VISIBLE && hasWindowFocus() && getLocalVisibleRect(visibleBounds) && !visibleBounds.isEmpty
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        observed = viewTreeObserver.also { it.addOnScrollChangedListener(scrollListener) }
        wasVisible = motionVisible()
        invalidate()
    }
    override fun onDetachedFromWindow() {
        observed?.let { if (it.isAlive) it.removeOnScrollChangedListener(scrollListener) }
        observed = null
        wasVisible = false
        super.onDetachedFromWindow()
    }
    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        wasVisible = motionVisible()
        if (hasWindowFocus) invalidate()
    }
}
