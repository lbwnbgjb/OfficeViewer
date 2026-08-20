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
 * ElasticIndicatorView
 *
 * 弹性液态玻璃指示器（LiquidTabLayout 内部使用）
 *
 * 特性：
 * 1. Spring 动画 + 边界自动 clamp
 * 2. scaleX 拉伸后自动修正可移动范围
 * 3. 支持 offsetRatio 驱动弹性拉伸
 * 4. 内部自动处理 bind 时机和尺寸安全
 */
class ElasticIndicatorView @JvmOverloads constructor(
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
     * -1：向左拉伸最大
     *  0：无拉伸
     * +1：向右拉伸最大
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

        // 保持视觉圆角一致：半径随拉伸缩放
        val radius = (baseWidth / 2f) / stretch
        setCornerRadius(radius)

        // scale 改变后，必须重新约束位置
        clampTranslationIfNeeded()
    }

    /**
     * 根据当前宽度，将 translationX 限制在父容器范围内
     */
    private fun clampTranslationIfNeeded() {
        if (baseWidth <= 0f) return

        val parentWidth = (parent as? View)?.width?.toFloat() ?: return
        val currentWidth = baseWidth * scaleX

        val minX = 0f
        val maxX = parentWidth - currentWidth

        if (translationX < minX || translationX > maxX) {
            translationX = translationX.coerceIn(minX, maxX)
        }
    }

    /**
     * 获取安全的最终位置（对外 + 对内使用）
     */
    fun getClampedTargetX(targetX: Float): Float {
        if (baseWidth <= 0f) return translationX

        val parentWidth = (parent as? View)?.width?.toFloat() ?: return targetX
        val currentWidth = baseWidth * scaleX

        return targetX.coerceIn(0f, (parentWidth - currentWidth).coerceAtLeast(0f))
    }

    // =======================
    // 对外 API
    // =======================

    /** 跟手移动（ViewPager2 回调中使用） */
    fun moveTo(targetX: Float, velocity: Float = 0f) {
        if (baseWidth <= 0f) return
        spring.cancel()
        val finalX = getClampedTargetX(targetX)
        spring.setStartVelocity(velocity)
        spring.animateToFinalPosition(finalX)
    }

    /** 直接跳转（初始化 / 点击 Tab 用） */
    fun jumpTo(targetX: Float) {
        if (baseWidth <= 0f) return
        spring.cancel()
        translationX = getClampedTargetX(targetX)
    }

    /** 安全初始化位置（内部自动 post 确保 View 就绪） */
    fun initPosition(targetX: Float) {
        post {
            jumpTo(targetX)
        }
    }

    // =======================
    // 生命周期
    // =======================
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0 && baseWidth > 0f) {
            updateScale()
        }
    }
}
