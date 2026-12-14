package com.lagradost.cloudstream3.utils

import android.app.Dialog
import android.graphics.Color
import android.graphics.Outline
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import com.lagradost.cloudstream3.R

/**
 * Hardware-accelerated Dark Liquid Glass visual helpers for Android 12+ (API 31+)
 * with crisp rounded outline clipping and safe fallbacks on older Android releases.
 */
object LiquidGlassHelper {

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
        view.setBackgroundResource(R.drawable.liquid_glass_nav_bg)
        applyRoundedGlassClip(view, 28f)
    }

    fun applyWindowGlassBlur(dialog: Dialog?, blurRadiusPx: Int = 48) {
        val window = dialog?.window ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                val wm = window.windowManager
                if (wm?.isCrossWindowBlurEnabled == true) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    window.attributes = window.attributes.apply {
                        blurBehindRadius = blurRadiusPx
                    }
                    window.setBackgroundBlurRadius(blurRadiusPx)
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
