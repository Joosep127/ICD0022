package com.example.androidgpssportsmap.utils

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import kotlin.math.abs

/** Runs [action] when the user swipes right across this view. */
@SuppressLint("ClickableViewAccessibility")
fun View.onSwipeRight(action: () -> Unit) {
    var startX = 0f
    var startY = 0f

    setOnTouchListener { _, event ->
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.x
                startY = event.y
                true
            }

            MotionEvent.ACTION_UP -> {
                val deltaX = event.x - startX
                val deltaY = event.y - startY
                if (abs(deltaX) > abs(deltaY) && deltaX > 0.5f) action()
                true
            }

            else -> false
        }
    }
}

/** Tapping [handle] shows or hides [panel]. */
fun setupCollapsiblePanel(handle: TextView, panel: View) {
    handle.setOnClickListener {
        val isOpen = panel.visibility == View.VISIBLE
        panel.visibility = if (isOpen) View.GONE else View.VISIBLE
        handle.text = if (isOpen) "⌃" else "⌄"
    }
}
