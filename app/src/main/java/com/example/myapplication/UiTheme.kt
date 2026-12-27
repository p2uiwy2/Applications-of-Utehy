package com.example.myapplication

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout

/**
 * Attio Minimalist design tokens for Light & Dark modes.
 * Light: bg #F7F7F8, card #FFFFFF, border ~6% black (#0F000000)
 * Dark:  bg #0A0A0C, card #161618, border ~8% white (#14FFFFFF)
 */
object AttioTheme {
    // Accent colors matching mockup
    val blue = Color.parseColor("#2F6FED")
    val royalBlue = Color.parseColor("#3B82F6")
    val orange = Color.parseColor("#F97316")
    val sky = Color.parseColor("#0EA5E9")
    val purple = Color.parseColor("#8B5CF6")
    val teal = Color.parseColor("#0D9488")
    val red = Color.parseColor("#DC2626")

    fun bg(dark: Boolean): Int = Color.parseColor(if (dark) "#0A0A0C" else "#F7F7F8")
    fun surface(dark: Boolean): Int = Color.parseColor(if (dark) "#161618" else "#FFFFFF")
    fun surfaceElevated(dark: Boolean): Int = Color.parseColor(if (dark) "#1E1E22" else "#FFFFFF")
    fun border(dark: Boolean): Int = Color.parseColor(if (dark) "#14FFFFFF" else "#0F000000")
    fun divider(dark: Boolean): Int = Color.parseColor(if (dark) "#12FFFFFF" else "#0D000000")
    fun ink(dark: Boolean): Int = Color.parseColor(if (dark) "#F5F5F7" else "#111114")
    fun muted(dark: Boolean): Int = Color.parseColor(if (dark) "#9898A0" else "#6B7280")
    fun subtle(dark: Boolean): Int = Color.parseColor(if (dark) "#6E6E77" else "#9CA3AF")
    fun pillBg(dark: Boolean): Int = Color.parseColor(if (dark) "#1F1F23" else "#ECECEE")
    fun logoBg(dark: Boolean): Int = Color.parseColor(if (dark) "#FFFFFF" else "#111114")
    fun logoInk(dark: Boolean): Int = Color.parseColor(if (dark) "#111114" else "#FFFFFF")

    // Liquid Glass floating bottom nav
    fun glassBg(dark: Boolean): Int = Color.parseColor(if (dark) "#DE1A1A1E" else "#EBF7F7F9")
    fun glassBorder(dark: Boolean): Int = Color.parseColor(if (dark) "#24FFFFFF" else "#1A000000")
    fun glassActivePill(dark: Boolean): Int = Color.parseColor(if (dark) "#26FFFFFF" else "#14000000")
    fun ripple(dark: Boolean): Int = Color.parseColor(if (dark) "#22FFFFFF" else "#12000000")

    fun softTint(dark: Boolean, lightHex: String, darkHex: String): Int =
        Color.parseColor(if (dark) darkHex else lightHex)

    fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    fun cardDrawable(ctx: Context, dark: Boolean, radiusDp: Int = 16): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = dp(ctx, radiusDp).toFloat()
            setColor(surface(dark))
            setStroke(dp(ctx, 1).coerceAtLeast(1), border(dark))
        }

    fun cardRipple(ctx: Context, dark: Boolean, radiusDp: Int = 16): RippleDrawable {
        val content = cardDrawable(ctx, dark, radiusDp)
        val mask = GradientDrawable().apply {
            cornerRadius = dp(ctx, radiusDp).toFloat()
            setColor(Color.WHITE)
        }
        return RippleDrawable(ColorStateList.valueOf(ripple(dark)), content, mask)
    }

    fun pillDrawable(ctx: Context, fill: Int, stroke: Int = Color.TRANSPARENT, radiusDp: Int = 20): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = dp(ctx, radiusDp).toFloat()
            setColor(fill)
            if (stroke != Color.TRANSPARENT) {
                setStroke(dp(ctx, 1).coerceAtLeast(1), stroke)
            }
        }

    fun rowRipple(ctx: Context, dark: Boolean, topRound: Boolean, bottomRound: Boolean, radiusDp: Int = 16): RippleDrawable {
        val r = dp(ctx, radiusDp).toFloat()
        val radii = floatArrayOf(
            if (topRound) r else 0f, if (topRound) r else 0f,
            if (topRound) r else 0f, if (topRound) r else 0f,
            if (bottomRound) r else 0f, if (bottomRound) r else 0f,
            if (bottomRound) r else 0f, if (bottomRound) r else 0f
        )
        val mask = GradientDrawable().apply {
            cornerRadii = radii
            setColor(Color.WHITE)
        }
        return RippleDrawable(ColorStateList.valueOf(ripple(dark)), null, mask)
    }

    fun squircleIcon(
        ctx: Context,
        iconRes: Int,
        bgColor: Int,
        iconTint: Int = Color.WHITE,
        sizeDp: Int = 30,
        iconSizeDp: Int = 16,
        radiusDp: Int = 9
    ): FrameLayout {
        val box = FrameLayout(ctx).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(ctx, radiusDp).toFloat()
                setColor(bgColor)
            }
            layoutParams = LinearLayout.LayoutParams(dp(ctx, sizeDp), dp(ctx, sizeDp))
        }
        val iv = ImageView(ctx).apply {
            setImageResource(iconRes)
            setColorFilter(iconTint)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        val ivLp = FrameLayout.LayoutParams(dp(ctx, iconSizeDp), dp(ctx, iconSizeDp), Gravity.CENTER)
        box.addView(iv, ivLp)
        return box
    }

    fun hairlineDivider(ctx: Context, dark: Boolean, marginStartDp: Int = 56): View = View(ctx).apply {
        setBackgroundColor(divider(dark))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(ctx, 1).coerceAtLeast(1)
        ).apply {
            leftMargin = dp(ctx, marginStartDp)
        }
    }
}
