package com.myslates.launcher

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Full-screen payment-overdue overlay attached on top of the launcher root layout. */
object LockOverlay {
    private const val OVERLAY_TAG = "payment_overdue_lock_overlay"
    private const val SUPPORT_EMAIL = "support@myslates.com"

    fun isShowing(root: FrameLayout): Boolean =
        root.findViewWithTag<View>(OVERLAY_TAG) != null

    fun show(root: FrameLayout) {
        for (i in 0 until root.childCount) {
            val child = root.getChildAt(i)
            if (child.tag != OVERLAY_TAG) {
                child.visibility = View.GONE
            }
        }

        val existing = root.findViewWithTag<View>(OVERLAY_TAG)
        if (existing != null) {
            existing.visibility = View.VISIBLE
            existing.bringToFront()
            return
        }

        val overlay = buildOverlayView(root.context)
        root.addView(
            overlay,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        overlay.bringToFront()
    }

    fun hide(root: FrameLayout, restoreUi: () -> Unit) {
        root.findViewWithTag<View>(OVERLAY_TAG)?.let { root.removeView(it) }
        restoreUi()
    }

    private fun buildOverlayView(ctx: Context): LinearLayout {
        val density = ctx.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        return LinearLayout(ctx).apply {
            tag = OVERLAY_TAG
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#FF121212"))
            setPadding(dp(32), dp(48), dp(32), dp(48))
            isClickable = true
            isFocusable = true
            isFocusableInTouchMode = true
            elevation = dp(1000).toFloat()
            setOnTouchListener { _, _ -> true }

            addView(ImageView(ctx).apply {
                setImageResource(android.R.drawable.ic_lock_lock)
                setColorFilter(Color.parseColor("#FFFFB74D"))
                layoutParams = LinearLayout.LayoutParams(dp(72), dp(72)).apply {
                    bottomMargin = dp(24)
                }
            })

            addView(TextView(ctx).apply {
                text = "Tablet Locked"
                textSize = 26f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(16) }
            })

            addView(TextView(ctx).apply {
                text = "Payment overdue. Please contact support to unlock this tablet."
                textSize = 18f
                setTextColor(Color.parseColor("#FFE0E0E0"))
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(20) }
            })

            addView(TextView(ctx).apply {
                text = SUPPORT_EMAIL
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#FF80CBC4"))
                gravity = Gravity.CENTER
            })
        }
    }
}
