package com.lagradost.cloudstream3.utils

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import androidx.preference.PreferenceManager
import com.lagradost.cloudstream3.R

/**
 * Hardware-accelerated Dark Liquid Glass visual helpers for Android 12+ (API 31+)
 * with user-customizable blur intensity and accent glow, plus crisp fallbacks.
 */
object LiquidGlassHelper {

    fun getGlassBlurRadius(context: Context): Int {
        return try {
            PreferenceManager.getDefaultSharedPreferences(context)
                .getInt("glass_blur_intensity_key", 28)
                .coerceIn(0, 60)
        } catch (_: Throwable) {
            28
        }
    }

    fun isRedAccentGlowEnabled(context: Context): Boolean {
        return try {
            PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean("red_accent_glow_key", true)
        } catch (_: Throwable) {
            true
        }
    }

    fun applyRoundedGlassClip(view: View?, radiusDp: Float = 28f) {
        if (view == null) return
        val density = view.resources.displayMetrics.density
        val radiusPx = radiusDp * density
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setRoundRect(0, 0, v.width, v.height, radiusPx)
            }
        }
        view.clipToOutline = true
    }

    fun applyFrostedNavBar(view: View?) {
        if (view == null) return
        val bgRes = if (isRedAccentGlowEnabled(view.context)) {
            R.drawable.liquid_glass_nav_bg
        } else {
            R.drawable.liquid_glass_nav_bg_neutral
        }
        view.setBackgroundResource(bgRes)
        applyRoundedGlassClip(view, 28f)
    }

    fun applyWindowGlassBlur(dialog: Dialog?, blurRadiusPx: Int = -1) {
        val window = dialog?.window ?: return
        val resolvedRadius = if (blurRadiusPx >= 0) blurRadiusPx else getGlassBlurRadius(window.context)
        if (resolvedRadius <= 0) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                val wm = window.windowManager
                if (wm?.isCrossWindowBlurEnabled == true) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    window.attributes = window.attributes.apply {
                        blurBehindRadius = resolvedRadius
                    }
                    window.setBackgroundBlurRadius(resolvedRadius)
                }
            } catch (_: Throwable) {
                // Safe fallback on devices that disable cross-window blur
            }
        }
    }

    fun applyViewRenderBlur(view: View?, radiusPx: Float = 24f) {
        if (view == null) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                view.setRenderEffect(
                    RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
                )
            } catch (_: Throwable) {
                // Safe fallback
            }
        }
    }

    fun clearViewRenderBlur(view: View?) {
        if (view == null) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                view.setRenderEffect(null)
            } catch (_: Throwable) {
            }
        }
    }

    fun translucentGlassColor(): Int = Color.argb(180, 12, 20, 36)
}
