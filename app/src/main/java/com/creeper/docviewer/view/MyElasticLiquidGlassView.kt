package com.creeper.docviewer.view

import android.content.Context
import android.util.AttributeSet
import android.view.View
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import com.qmdeve.liquidglass.widget.LiquidGlassView
import kotlin.math.abs

/**
 * 弹性液态玻璃指示器
 *
 * 特性：
 * 1. Spring 动画 + 边界自动 clamp
 * 2. scaleX 拉伸后自动修正可移动范围
 * 3. 外部只关心：baseWidth / offsetRatio / moveTo / jumpTo
 */
class MyElasticLiquidGlassView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LiquidGlassView(context, attrs, defStyleAttr) {

    // =======================
    // Spring 动画
    // =======================
    private val spring = SpringAnimation(this, DynamicAnimation.TRANSLATION_X).apply {
        spring = SpringForce().apply {
            dampingRatio = SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY
            stiffness = SpringForce.STIFFNESS_MEDIUM
        }
    }

    // =======================
    // 核心参数
    // =======================

    /** 未拉伸时的宽度（px），必须外部设置 */
    var baseWidth: Float = 0f
        set(value) {
            if (value <= 0f) return
            field = value
            updateScale()
            clampTranslationIfNeeded()
        }

    /**
     * 偏移比例 [-1, 1]
     * -1：向左拉伸
     *  0：无拉伸
     * +1：向右拉伸
     */
    var offsetRatio: Float = 0f
        set(value) {
            field = value.coerceIn(-1f, 1f)
            updateScale()
        }

    // =======================
    // 内部逻辑
    // =======================

    private fun updateScale() {
        if (baseWidth <= 0f) return

        val stretch = 1f + abs(offsetRatio) * 0.35f
        scaleX = stretch

        val radius = (baseWidth / 2f) / stretch
        setCornerRadius(radius)

        // scale 改变后，必须重新约束位置
        clampTranslationIfNeeded()
    }

    /**
     * 根据当前宽度和 margin，将 translationX 限制在父容器范围内
     *
     * translationX 是相对于 laid-out position (parent.left + marginLeft) 的偏移，
     * 因此视觉左边缘 = marginLeft + translationX，
     * 视觉右边缘 = marginLeft + translationX + scaledWidth。
     */
    private fun clampTranslationIfNeeded() {
        if (baseWidth <= 0f) return

        val parentWidth = (parent as? View)?.width?.toFloat() ?: return
        val currentWidth = baseWidth * scaleX
        val lp = layoutParams as? android.widget.FrameLayout.LayoutParams
        val ml = lp?.leftMargin?.toFloat() ?: 0f

        val minX = -ml
        val maxX = parentWidth - ml - currentWidth

        if (translationX < minX || translationX > maxX) {
            translationX = translationX.coerceIn(minX, maxX)
        }
    }

    /**
     * 对外：获取安全的最终位置（考虑 margin）
     */
    private fun getClampedTargetX(targetX: Float): Float {
        if (baseWidth <= 0f) return translationX

        val parentWidth = (parent as? View)?.width?.toFloat() ?: return targetX
        val currentWidth = baseWidth * scaleX
        val lp = layoutParams as? android.widget.FrameLayout.LayoutParams
        val ml = lp?.leftMargin?.toFloat() ?: 0f

        return targetX.coerceIn(-ml, parentWidth - ml - currentWidth)
    }

    // =======================
    // 对外 API（给 MainActivity 用）
    // =======================

    /** 跟手移动（ViewPager2 用） */
    fun moveTo(targetX: Float, velocity: Float = 0f) {
        spring.cancel()
        val finalX = getClampedTargetX(targetX)
        spring.setStartVelocity(velocity)
        spring.animateToFinalPosition(finalX)
    }

    /** 直接跳转（初始化 / 点击 Tab 用） */
    fun jumpTo(targetX: Float) {
        spring.cancel()
        translationX = getClampedTargetX(targetX)
    }

    /** 初始化安全调用 */
    fun initPosition(targetX: Float) {
        post {
            jumpTo(targetX)
        }
    }
}