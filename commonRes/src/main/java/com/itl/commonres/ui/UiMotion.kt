package com.itl.commonres.ui

import android.animation.ValueAnimator
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.TextView
import android.view.animation.PathInterpolator

/**
 * Small, reusable motion helpers for the Utilify design system.
 * Every animation respects the system "Remove animations" setting,
 * because ViewPropertyAnimator and ValueAnimator are scaled by it.
 */
object UiMotion {

    private const val STAGGER_MS = 70L
    private const val ENTER_MS = 420L

    /**
     * Fades and lifts the given views into place one after another.
     * Hidden (GONE) views are skipped so the rhythm stays even.
     */
    @JvmStatic
    @JvmOverloads
    fun staggerIn(views: List<View>, startDelay: Long = 0L, lift: Float = 36f) {
        var index = 0
        views.forEach { view ->
            if (view.visibility == View.GONE) return@forEach
            view.alpha = 0f
            view.translationY = lift
            view.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(startDelay + index * STAGGER_MS)
                .setDuration(ENTER_MS)
                .setInterpolator(PathInterpolator(0.4f, 0f, 0.2f, 1f))
                .start()
            index++
        }
    }

    /** Pops a view in with a slight overshoot (badges, icons). */
    @JvmStatic
    @JvmOverloads
    fun popIn(view: View, startDelay: Long = 0L) {
        view.alpha = 0f
        view.scaleX = 0.6f
        view.scaleY = 0.6f
        view.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setStartDelay(startDelay)
            .setDuration(450L)
            .setInterpolator(OvershootInterpolator(1.6f))
            .start()
    }

    /** Counts a number up from 0, formatting each frame with [format]. */
    @JvmStatic
    @JvmOverloads
    fun countUp(
        textView: TextView,
        to: Float,
        durationMs: Long = 900L,
        format: (Float) -> String = { it.toInt().toString() }
    ) {
        ValueAnimator.ofFloat(0f, to).apply {
            duration = durationMs
            interpolator = DecelerateInterpolator()
            addUpdateListener { textView.text = format(it.animatedValue as Float) }
            start()
        }
    }

    /** Gentle, endless "breathing" scale to draw the eye (call stop on the returned animator). */
    @JvmStatic
    fun pulse(view: View): ValueAnimator =
        ValueAnimator.ofFloat(1f, 1.06f).apply {
            duration = 1400L
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            interpolator = PathInterpolator(0.4f, 0f, 0.2f, 1f)
            addUpdateListener {
                val s = it.animatedValue as Float
                view.scaleX = s
                view.scaleY = s
            }
            start()
        }
}
