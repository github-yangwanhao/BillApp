package cn.yangwanhao.billapp.ui.dialog

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.content.Context
import android.os.Bundle
import android.util.TypedValue
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import cn.yangwanhao.billapp.R
import cn.yangwanhao.billapp.ui.widget.WheelView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import java.util.Calendar

class CustomDatePickerDialog(
    context: Context,
    private val maxDate: Calendar? = null,  // 最大可选日期，null表示不限制
    private val onDateSelected: (year: Int, month: Int, day: Int) -> Unit
) : BottomSheetDialog(context) {

    private val calendar = Calendar.getInstance()
    private val currentYear = calendar.get(Calendar.YEAR)
    private val currentMonth = calendar.get(Calendar.MONTH)
    private val currentDay = calendar.get(Calendar.DAY_OF_MONTH)

    // 当前显示的月份
    private var displayYear = currentYear
    private var displayMonth = currentMonth

    // 选中的日期（默认为今天）
    private var selectedYear = currentYear
    private var selectedMonth = currentMonth
    private var selectedDay = currentDay

    // 用于月份切换动画
    private var isAnimating = false

    // ========== 🔥 滚轮相关 ==========
    /** 当前是否处于滚轮模式 */
    private var isWheelMode = false

    /** 年份最小值（默认 2000，够用了） */
    private val minYear = 2000

    private lateinit var wheelYear: WheelView
    private lateinit var wheelMonth: WheelView
    private lateinit var wheelDay: WheelView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.dialog_custom_date_picker)

        // 设置宽度为 match_parent
        window?.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT
        )

        // 默认展开底部抽屉
        behavior.state = BottomSheetBehavior.STATE_EXPANDED

        // 🔥 禁止整块弹窗被上下拖动/下拉关闭
        // 关窗只能通过"取消"/"确定"/点击外部区域
        behavior.isHideable = false
        behavior.isDraggable = false

        initViews()
        initWheelPickers()
        renderCalendar()
        updateArrowIcon()
    }

    // ============================================================
    // 初始化：日历模式
    // ============================================================

    private fun initViews() {
        // 上一月
        findViewById<TextView>(R.id.tvPrevMonth)?.setOnClickListener {
            if (isAnimating) return@setOnClickListener
            isAnimating = true
            animateOut {
                displayMonth--
                if (displayMonth < 0) {
                    displayMonth = 11
                    displayYear--
                }
                renderCalendar()
                animateIn { isAnimating = false }
            }
        }

        // 下一月
        findViewById<TextView>(R.id.tvNextMonth)?.setOnClickListener {
            if (isAnimating) return@setOnClickListener

            // 计算下一个月
            var newYear = displayYear
            var newMonth = displayMonth + 1
            if (newMonth > 11) {
                newMonth = 0
                newYear++
            }

            // 检查是否超过最大日期所在月份
            if (maxDate != null) {
                val maxYear = maxDate.get(Calendar.YEAR)
                val maxMonth = maxDate.get(Calendar.MONTH)
                if (newYear > maxYear || (newYear == maxYear && newMonth > maxMonth)) {
                    Toast.makeText(context, "不能选择未来的月份", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
            }

            isAnimating = true
            animateOut {
                displayYear = newYear
                displayMonth = newMonth
                renderCalendar()
                animateIn { isAnimating = false }
            }
        }

        // 🔥 点击中间年月标题：切换日历 / 滚轮
        findViewById<LinearLayout>(R.id.llYearMonthHeader)?.setOnClickListener {
            togglePickerMode()
        }

        findViewById<TextView>(R.id.btnCancel)?.setOnClickListener {
            dismiss()
        }

        findViewById<TextView>(R.id.btnConfirm)?.setOnClickListener {
            // 🔥 滚轮模式下，可能在超边界时未 clamp，这里统一兜底
            var y = selectedYear
            var m = selectedMonth
            var d = selectedDay
            if (maxDate != null) {
                val picked = Calendar.getInstance().apply {
                    set(y, m, d, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                if (picked.after(maxDate)) {
                    y = maxDate.get(Calendar.YEAR)
                    m = maxDate.get(Calendar.MONTH)
                    d = maxDate.get(Calendar.DAY_OF_MONTH)
                }
            }
            onDateSelected(y, m + 1, d)
            dismiss()
        }
    }

    // ============================================================
    // 初始化：滚轮模式
    // ============================================================

    private fun initWheelPickers() {
        wheelYear = findViewById(R.id.wheelYear)!!
        wheelMonth = findViewById(R.id.wheelMonth)!!
        wheelDay = findViewById(R.id.wheelDay)!!

        // ---- 初始化数据 ----
        val maxYear = maxDate?.get(Calendar.YEAR) ?: currentYear
        val years = (minYear..maxYear).map { "${it}年" }
        val months = (1..12).map { "${it}月" }
        val days = getDayList(selectedYear, selectedMonth)

        wheelYear.setData(years, selectedYear - minYear)
        wheelMonth.setData(months, selectedMonth)
        wheelDay.setData(days, selectedDay - 1)

        // ---- 联动 ----
        wheelYear.setOnValueChangedListener { idx ->
            selectedYear = minYear + idx
            displayYear = selectedYear
            refreshDays()
            syncHeaderFromWheel()
        }
        wheelMonth.setOnValueChangedListener { idx ->
            selectedMonth = idx
            displayMonth = idx
            refreshDays()
            syncHeaderFromWheel()
        }
        wheelDay.setOnValueChangedListener { idx ->
            selectedDay = idx + 1
        }
    }

    /**
     * 年月变化后重算天数列表（2 月 28/29、4 月 30 等）
     */
    private fun refreshDays() {
        val days = getDayList(selectedYear, selectedMonth)
        val keepDay = selectedDay.coerceIn(1, days.size)
        selectedDay = keepDay
        wheelDay.updateData(days, keepDay - 1)
    }

    private fun getDayList(year: Int, month0: Int): List<String> {
        val n = getDaysInMonth(year, month0)
        return (1..n).map { "${it}日" }
    }

    private fun getDaysInMonth(year: Int, month0: Int): Int {
        val c = Calendar.getInstance()
        c.set(year, month0, 1)
        return c.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    /**
     * 🔥 切换日历 / 滚轮模式
     */
    private fun togglePickerMode() {
        isWheelMode = !isWheelMode
        val calendarContainer = findViewById<LinearLayout>(R.id.calendarContainer)
        val wheelContainer = findViewById<android.widget.FrameLayout>(R.id.wheelContainer)

        if (isWheelMode) {
            // 切到滚轮：把当前 selected 值同步进去
            val maxYear = maxDate?.get(Calendar.YEAR) ?: currentYear
            val years = (minYear..maxYear).map { "${it}年" }
            val months = (1..12).map { "${it}月" }
            val days = getDayList(selectedYear, selectedMonth)

            wheelYear.setData(years, selectedYear - minYear)
            wheelMonth.setData(months, selectedMonth)
            wheelDay.setData(days, selectedDay - 1)

            calendarContainer?.visibility = LinearLayout.GONE
            wheelContainer?.visibility = android.widget.FrameLayout.VISIBLE
        } else {
            // 切回日历：把滚轮的值反映到日历
            displayYear = selectedYear
            displayMonth = selectedMonth
            renderCalendar()

            wheelContainer?.visibility = android.widget.FrameLayout.GONE
            calendarContainer?.visibility = LinearLayout.VISIBLE
        }

        updateArrowIcon()
    }

    /**
     * 箭头方向：日历模式朝下，滚轮模式朝上（旋转 180°）
     */
    private fun updateArrowIcon() {
        findViewById<ImageView>(R.id.ivSwitchArrow)?.rotation =
            if (isWheelMode) 180f else 0f
    }

    /**
     * 滚轮滚动时，让顶部的"2026年9月"跟着变
     */
    private fun syncHeaderFromWheel() {
        findViewById<TextView>(R.id.tvYearMonth)?.text =
            "${selectedYear}年${selectedMonth + 1}月"
    }

    /**
     * 向左滑出动画（切换上一月时使用）
     */
    private fun animateOut(onComplete: () -> Unit) {
        val grid = findViewById<GridLayout>(R.id.glDays)
        if (grid == null) {
            onComplete()
            return
        }
        val animator = android.animation.ObjectAnimator.ofFloat(
            grid,
            "translationX",
            0f,
            -grid.width.toFloat()
        ).apply {
            duration = 250
            interpolator = DecelerateInterpolator()
        }
        animator.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                onComplete()
            }
        })
        animator.start()
    }

    /**
     * 向右滑入动画（切换下一月时使用）
     * 使用 grid.post 确保视图已测量完成，width 不为 0
     */
    private fun animateIn(onComplete: () -> Unit) {
        val grid = findViewById<GridLayout>(R.id.glDays)
        if (grid == null) {
            onComplete()
            return
        }
        grid.post {
            grid.translationX = grid.width.toFloat()
            val animator = android.animation.ObjectAnimator.ofFloat(
                grid,
                "translationX",
                grid.width.toFloat(),
                0f
            ).apply {
                duration = 250
                interpolator = DecelerateInterpolator()
            }
            animator.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    onComplete()
                }
            })
            animator.start()
        }
    }

    private fun renderCalendar() {
        // 更新年月标题
        findViewById<TextView>(R.id.tvYearMonth)?.text =
            "${displayYear}年${displayMonth + 1}月"

        val grid = findViewById<GridLayout>(R.id.glDays)
        grid?.removeAllViews()
        grid?.translationX = 0f

        // 获取当月第一天是星期几（1=星期一，7=星期日）
        val firstDayCalendar = Calendar.getInstance().apply {
            set(displayYear, displayMonth, 1)
        }
        val firstDayOfWeek = firstDayCalendar.get(Calendar.DAY_OF_WEEK)
        val firstDayInChina = if (firstDayOfWeek == Calendar.SUNDAY) 7 else firstDayOfWeek - 1

        val daysInMonth = firstDayCalendar.getActualMaximum(Calendar.DAY_OF_MONTH)

        // 填充空白格（禁用）
        for (i in 1 until firstDayInChina) {
            val emptyView = createDayView("", isToday = false, isSelected = false, isDisabled = true)
            grid?.addView(emptyView)
        }

        // 填充日期
        for (day in 1..daysInMonth) {
            val isToday = displayYear == currentYear &&
                    displayMonth == currentMonth &&
                    day == currentDay

            val isSelected = displayYear == selectedYear &&
                    displayMonth == selectedMonth &&
                    day == selectedDay

            // 判断是否超过最大日期
            val isDisabled = maxDate?.let { max ->
                val cal = Calendar.getInstance().apply {
                    set(displayYear, displayMonth, day)
                }
                cal.after(max)
            } ?: false

            val dayView = createDayView(day.toString(), isToday, isSelected, isDisabled)
            if (!isDisabled) {
                val position = day
                dayView.setOnClickListener {
                    selectedYear = displayYear
                    selectedMonth = displayMonth
                    selectedDay = position
                    renderCalendar()
                }
            }
            grid?.addView(dayView)
        }

        // 🆕 补齐尾部空白格子，强制保持 6 行高度，彻底解决切换月份时 UI 上下跳动的问题
        val totalCells = 6 * 7 // 42 个格子
        val occupiedCells = (firstDayInChina - 1) + daysInMonth
        val emptyTrailing = totalCells - occupiedCells
        for (i in 0 until emptyTrailing) {
            val emptyView = createDayView("", isToday = false, isSelected = false, isDisabled = true)
            grid?.addView(emptyView)
        }
        grid?.requestLayout()
    }

    private fun createDayView(
        text: String,
        isToday: Boolean = false,
        isSelected: Boolean = false,
        isDisabled: Boolean = false
    ): TextView {
        val dpToPx = { dp: Float ->
            TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, context.resources.displayMetrics
            ).toInt()
        }

        return TextView(context).apply {
            this.text = text
            gravity = android.view.Gravity.CENTER
            textSize = 16f
            includeFontPadding = false
            setPadding(dpToPx(4f), dpToPx(8f), dpToPx(4f), dpToPx(8f))

            layoutParams = GridLayout.LayoutParams().apply {
                width = 0
                height = dpToPx(50f)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                rowSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dpToPx(4f), dpToPx(4f), dpToPx(4f), dpToPx(4f))
            }

            if (isDisabled) {
                // 🆕 如果 text 为空（说明是占位格子），就不设置灰色背景
                if (text.isNotEmpty()) {
                    background = ContextCompat.getDrawable(context, R.drawable.bg_day_disabled)
                    setTextColor(ContextCompat.getColor(context, R.color.day_text_disabled))
                }
                isClickable = false
                isFocusable = false
            } else {
                // ... 原有的选中、今天、普通日期逻辑不变 else {
                background = when {
                    isSelected -> ContextCompat.getDrawable(context, R.drawable.bg_range_start)
                    isToday -> ContextCompat.getDrawable(context, R.drawable.bg_day_today)
                    else -> ContextCompat.getDrawable(context, R.drawable.bg_month_normal)
                }
                setTextColor(
                    when {
                        isSelected -> ContextCompat.getColor(context, android.R.color.white)
                        isToday -> ContextCompat.getColor(context, android.R.color.white)
                        else -> ContextCompat.getColor(context, R.color.day_text_normal)
                    }
                )
                isClickable = true
                isFocusable = true
            }

            contentDescription = if (text.isNotEmpty()) {
                "${displayYear}年${displayMonth + 1}月${text.toInt()}日"
            } else {
                null
            }
        }
    }
}