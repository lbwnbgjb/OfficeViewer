package com.creeper.docviewer.view

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.widget.ViewPager2
import com.creeper.docviewer.R
import com.creeper.docviewer.TabPagerAdapter
import com.qmdeve.liquidglass.widget.LiquidGlassView

/**
 * 自封装液态玻璃 Tab 栏组件
 *
 * 内部包含三层：
 * 1. LiquidGlassView — 毛玻璃背景底板
 * 2. MyElasticLiquidGlassView — 弹性液态玻璃指示器
 * 3. LinearLayout — Tab 文字层（透明背景）
 *
 * 使用方式：
 * ```xml
 * <com.creeper.docviewer.view.LiquidTabLayout
 *     android:id="@+id/liquidTabLayout"
 *     android:layout_width="match_parent"
 *     android:layout_height="80dp"
 *     app:lt_tabCount="2"
 *     app:lt_tabTitles="首页,我的"
 *     app:lt_tabDrawable0="@drawable/ic_home"
 *     app:lt_tabDrawable1="@drawable/ic_profile" />
 * ```
 *
 * ```kotlin
 * binding.liquidTabLayout.attachToViewPager(viewPager)
 * binding.liquidTabLayout.setOnTabSelectedListener { position -> ... }
 * ```
 *
 * 注意：需要 Android 13+ (API 33) 才能渲染液态玻璃效果，低版本显示半透明底板兜底。
 */
class LiquidTabLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    // ========================
    // 可配置属性（从 XML 读取）
    // ========================
    private var tabCount: Int = 2
    private var tabTitles: Array<String> = arrayOf("Tab 1", "Tab 2")

    private var selectedTextColor: Int = Color.WHITE
    private var unselectedTextColor: Int = Color.argb(153, 255, 255, 255) // 60% white
    private var textSizeSp: Float = 14f

    // 指示器参数
    private var indicatorCornerRadiusDp: Float = 18f
    private var indicatorBlurRadius: Float = 30f
    private var indicatorRefractionHeightDp: Float = 8f
    private var indicatorDispersion: Float = 0.8f
    private var indicatorTintAlpha: Float = 0.2f

    // 底板参数
    private var barCornerRadiusDp: Float = 66f
    private var barBlurRadius: Float = 20f
    private var barRefractionHeightDp: Float = 8f
    private var barTintAlpha: Float = 0.15f

    // ========================
    // 内部视图
    // ========================
    private val glassBackground: LiquidGlassView
    private val indicator: MyElasticLiquidGlassView
    private val tabContainer: LinearLayout
    private val tabIconViews = mutableListOf<ImageView>()
    private val tabLabelViews = mutableListOf<TextView>()

    // ========================
    // 状态
    // ========================
    private var selectedPosition: Int = 0
    private var viewPager: ViewPager2? = null
    private var onTabSelectedListener: ((Int) -> Unit)? = null
    private var tabDrawableIds: IntArray = IntArray(0)
    private var glassSource: android.view.ViewGroup? = null

    init {
        // 解析 XML 自定义属性
        context.obtainStyledAttributes(attrs, R.styleable.LiquidTabLayout).apply {
            tabCount = getInt(R.styleable.LiquidTabLayout_lt_tabCount, 2)

            getString(R.styleable.LiquidTabLayout_lt_tabTitles)?.let { titles ->
                tabTitles = titles.split(",").map { it.trim() }.toTypedArray()
                tabCount = tabTitles.size.coerceAtLeast(tabCount)
            }

            selectedTextColor = getColor(R.styleable.LiquidTabLayout_lt_selectedTextColor, Color.WHITE)
            unselectedTextColor = getColor(
                R.styleable.LiquidTabLayout_lt_unselectedTextColor,
                Color.argb(153, 255, 255, 255)
            )
            textSizeSp = getDimension(
                R.styleable.LiquidTabLayout_lt_textSize, 14f * density
            ) / density

            indicatorCornerRadiusDp = getDimension(R.styleable.LiquidTabLayout_lt_indicatorCornerRadius, 18f * density) / density
            indicatorBlurRadius = getFloat(R.styleable.LiquidTabLayout_lt_indicatorBlurRadius, 12f)
            indicatorRefractionHeightDp = getDimension(R.styleable.LiquidTabLayout_lt_indicatorRefractionHeight, 8f * density) / density
            indicatorDispersion = getFloat(R.styleable.LiquidTabLayout_lt_indicatorDispersion, 0.8f)
            indicatorTintAlpha = getFloat(R.styleable.LiquidTabLayout_lt_indicatorTintAlpha, 0.2f)

            barCornerRadiusDp = getDimension(R.styleable.LiquidTabLayout_lt_barCornerRadius, 24f * density) / density
            barBlurRadius = getFloat(R.styleable.LiquidTabLayout_lt_barBlurRadius, 20f)
            barRefractionHeightDp = getDimension(R.styleable.LiquidTabLayout_lt_barRefractionHeight, 8f * density) / density
            barTintAlpha = getFloat(R.styleable.LiquidTabLayout_lt_barTintAlpha, 0.15f)

            // 读取 Tab drawable 图标
            val drawableStyleables = intArrayOf(
                R.styleable.LiquidTabLayout_lt_tabDrawable0,
                R.styleable.LiquidTabLayout_lt_tabDrawable1,
                R.styleable.LiquidTabLayout_lt_tabDrawable2,
                R.styleable.LiquidTabLayout_lt_tabDrawable3,
                R.styleable.LiquidTabLayout_lt_tabDrawable4,
                R.styleable.LiquidTabLayout_lt_tabDrawable5
            )
            tabDrawableIds = IntArray(drawableStyleables.size) { getResourceId(drawableStyleables[it], 0) }

            recycle()
        }

        // 构建三层视图
        glassBackground = createGlassBackground()
        indicator = createIndicator()
        tabContainer = createTabContainer()

        addView(glassBackground)
        addView(indicator)
        addView(tabContainer)

        // 低版本兜底：液态玻璃不可用，使用半透明背景
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            glassBackground.setBackgroundColor(Color.argb(100, 30, 30, 30))
        }

        // 应用 XML 中声明的 Tab 图标
        applyDrawables()
    }

    // ========================
    // 视图构建
    // ========================

    private fun createGlassBackground(): LiquidGlassView {
        return LiquidGlassView(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                setCornerRadius(barCornerRadiusDp * density)
                setBlurRadius(barBlurRadius)
                setRefractionHeight(barRefractionHeightDp * density)
                setTintAlpha(barTintAlpha)
                setTintColorRed(0f)
                setTintColorGreen(0f)
                setTintColorBlue(0f)
            }
        }
    }

    private fun createIndicator(): MyElasticLiquidGlassView {
        return MyElasticLiquidGlassView(context).apply {
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT).apply {
                topMargin = (5f * density).toInt()
                leftMargin = (5f * density).toInt()
                rightMargin = (5f * density).toInt()
                bottomMargin = (5f * density).toInt()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                setCornerRadius(barCornerRadiusDp * density) // 与背景板曲率相同
                setBlurRadius(indicatorBlurRadius)
                setRefractionHeight(indicatorRefractionHeightDp * density)
                setDispersion(indicatorDispersion)
                setTintAlpha(indicatorTintAlpha)
                setTintColorRed(1f)
                setTintColorGreen(1f)
                setTintColorBlue(1f)
            }
        }
    }

    private fun createTabContainer(): LinearLayout {
        return LinearLayout(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER

            for (i in 0 until tabCount) {
                val title = if (i < tabTitles.size) tabTitles[i] else "Tab ${i + 1}"

                // 图标（默认隐藏，applyDrawables 时按需显示）
                val iconView = ImageView(context).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    visibility = GONE
                }
                tabIconViews.add(iconView)

                // 文字
                val labelView = TextView(context).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    text = title
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
                    setTextColor(if (i == 0) selectedTextColor else unselectedTextColor)
                }
                tabLabelViews.add(labelView)

                // 每个 Tab = 垂直布局（图标 + 文字），居中排列
                val tabLayout = LinearLayout(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    addView(iconView)
                    addView(labelView)
                    setOnClickListener { selectTab(i, animate = true) }
                }
                addView(tabLayout)
            }
        }
    }

    // ========================
    // 公开 API
    // ========================

    /**
     * 绑定 ViewPager2，自动设置适配器并监听页面切换。
     * 调用此方法后 Tab 与页面完全联动：点击切换 + 手势滑动 + 指示器跟手。
     */
    fun attachToViewPager(vp: ViewPager2) {
        viewPager = vp

        // 自动设置适配器（如果 ViewPager 还没有适配器）
        if (vp.adapter == null) {
            vp.adapter = TabPagerAdapter(context as FragmentActivity)
        }

        // 绑定液态玻璃采样源：优先使用外部指定的采样源，否则回退到 ViewPager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val source = glassSource ?: vp
            glassBackground.bind(source)
            indicator.bind(source)
        }

        // 监听页面滚动：驱动指示器跟手 + 更新选中态
        vp.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {
                val fromX = getIndicatorTargetX(position)
                val toX = getIndicatorTargetX((position + 1).coerceAtMost(tabCount - 1))
                val interpolatedX = fromX + (toX - fromX) * positionOffset

                val offsetRatio = if (positionOffset > 0f && positionOffset < 1f) {
                    (positionOffset - 0.5f) * 2f
                } else {
                    0f
                }

                indicator.offsetRatio = offsetRatio
                indicator.moveTo(interpolatedX)
            }

            override fun onPageSelected(position: Int) {
                selectedPosition = position
                updateTabStyles()
                onTabSelectedListener?.invoke(position)
            }
        })

        // 布局完成后初始化指示器位置和宽度（减去水平 margin，确保 指示器宽+左右间距=Tab宽）
        post {
            val lp = indicator.layoutParams as LayoutParams
            val hMargin = lp.leftMargin + lp.rightMargin
            val indicatorWidth = width / tabCount - hMargin
            indicator.layoutParams = lp.apply {
                width = indicatorWidth
            }
            indicator.post {
                indicator.baseWidth = indicatorWidth.toFloat()
                indicator.jumpTo(getIndicatorTargetX(0))
                updateTabStyles()
            }
        }
    }

    /** 设置 Tab 选中监听器 */
    fun setOnTabSelectedListener(listener: (Int) -> Unit) {
        onTabSelectedListener = listener
    }

    /** 设置液态玻璃采样源（需在 attachToViewPager 之前调用） */
    fun setGlassSource(view: android.view.ViewGroup) {
        glassSource = view
    }

    /** 选中指定 Tab（带动画） */
    fun selectTab(position: Int, animate: Boolean = true) {
        if (position < 0 || position >= tabCount) return
        selectedPosition = position
        viewPager?.setCurrentItem(position, animate)
        updateTabStyles()
        onTabSelectedListener?.invoke(position)
    }

    /** 动态修改 Tab 标题 */
    fun setTabTitles(titles: Array<String>) {
        tabTitles = titles
        tabCount = titles.size.coerceAtLeast(tabCount)
        updateTabTexts()
    }

    /**
     * 动态设置每个 Tab 的图标 drawable（显示在文字上方）。
     * 也可通过 XML 属性 lt_tabDrawable0..5 声明。
     * 传 0 表示该 Tab 无图标。
     */
    fun setTabDrawables(@androidx.annotation.DrawableRes vararg drawableIds: Int) {
        tabDrawableIds = drawableIds
        applyDrawables()
    }

    /** 获取当前选中的 Tab 位置 */
    fun getSelectedPosition(): Int = selectedPosition

    // ========================
    // 内部方法
    // ========================

    /** 计算指示器在指定 Tab 位置的目标 translationX（考虑 margin 偏移） */
    private fun getIndicatorTargetX(position: Int): Float {
        if (position < 0 || position >= tabCount) return 0f
        val totalWidth = width.toFloat()
        val tabWidth = totalWidth / tabCount
        val tabCenter = (position + 0.5f) * tabWidth
        val indicatorWidth = indicator.width.toFloat().takeIf { it > 0 } ?: tabWidth
        // translationX 相对于 laid-out position (marginLeft)，需要减去 marginLeft 补偿
        val marginLeft = (indicator.layoutParams as? LayoutParams)?.leftMargin?.toFloat() ?: 0f
        return tabCenter - indicatorWidth / 2f - marginLeft
    }

    /** 更新所有 Tab 的选中/未选中样式 + 图标 tint */
    private fun updateTabStyles() {
        tabLabelViews.forEachIndexed { index, label ->
            val selected = index == selectedPosition
            label.setTextColor(if (selected) selectedTextColor else unselectedTextColor)
            label.typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        tabIconViews.forEachIndexed { index, icon ->
            val selected = index == selectedPosition
            icon.setColorFilter(if (selected) selectedTextColor else unselectedTextColor)
        }
    }

    /** 为 Tab 应用 drawable 图标（ImageView，精确控制尺寸和间距） */
    private fun applyDrawables() {
        val iconSizePx = (24f * density).toInt()
        tabIconViews.forEachIndexed { index, iconView ->
            if (index < tabDrawableIds.size && tabDrawableIds[index] != 0) {
                iconView.setImageResource(tabDrawableIds[index])
                iconView.layoutParams = iconView.layoutParams.apply {
                    width = iconSizePx
                    height = iconSizePx
                }
                iconView.visibility = VISIBLE
            } else {
                iconView.visibility = GONE
            }
        }
        updateTabStyles() // 应用 tint
    }

    /** 更新 Tab 文字内容 */
    private fun updateTabTexts() {
        tabLabelViews.forEachIndexed { index, label ->
            label.text = if (index < tabTitles.size) tabTitles[index] else "Tab ${index + 1}"
        }
    }

    private val Float.dp: Float get() = this * density
    private val density: Float get() = resources.displayMetrics.density
}
