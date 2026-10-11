package cn.yangwanhao.billapp.ui.widget

import android.content.Context
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView

/**
 * 🔥 自定义滚轮选择器
 *
 * 用 RecyclerView + PagerSnapHelper 实现吸附，不依赖 NumberPicker 的内部实现，
 * 样式完全可控，不受 Android 系统版本影响。
 *
 * 用法：
 *   wheel.setData(listOf("2020年", "2021年", ...), defaultIndex = 6)
 *   wheel.setOnValueChangedListener { index -> ... }
 */
class WheelView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RecyclerView(context, attrs, defStyleAttr) {

    companion object {
        /** 每一行的高度（dp） */
        private const val ITEM_HEIGHT_DP = 48

        /** 可见行数（奇数，保证有中间行） */
        private const val VISIBLE_COUNT = 5

        /** 选中行颜色（橙） */
        private val COLOR_SELECTED = 0xFFFF6B35.toInt()

        /** 非选中行颜色（深灰） */
        private val COLOR_NORMAL = 0xFF333333.toInt()

        /** 选中字号 */
        private const val SIZE_SELECTED = 22f

        /** 非选中字号 */
        private const val SIZE_NORMAL = 19f
    }

    private val itemHeightPx: Int =
        (ITEM_HEIGHT_DP * resources.displayMetrics.density).toInt()

    private val innerAdapter = InnerAdapter()
    private var onValueChanged: ((index: Int) -> Unit)? = null
    private var currentIndex = 0

    init {
        layoutManager = LinearLayoutManager(context, VERTICAL, false)
        adapter = innerAdapter

        // 🔥 上下 padding = 2 行高度，让首尾 item 也能滚到中间
        val padding = itemHeightPx * (VISIBLE_COUNT / 2)
        setPadding(0, padding, 0, padding)
        clipToPadding = false
        overScrollMode = OVER_SCROLL_NEVER
        itemAnimator = null

        // 吸附到中间
        PagerSnapHelper().attachToRecyclerView(this)
        // 🔥 新增：不参与父容器（BottomSheetDialog）的嵌套滚动
        // 否则竖直拖动手势会被 BottomSheet 抢走
        isNestedScrollingEnabled = false

        addOnScrollListener(object : OnScrollListener() {
            override fun onScrollStateChanged(rv: RecyclerView, newState: Int) {
                if (newState == SCROLL_STATE_IDLE) {
                    val centerPos = findCenterPosition()
                    if (centerPos >= 0 && centerPos != currentIndex) {
                        currentIndex = centerPos
                        innerAdapter.selectedIndex = centerPos
                        innerAdapter.notifyDataSetChanged()
                        onValueChanged?.invoke(centerPos)
                    }
                }
            }
        })
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        // 强制高度 = itemHeight * VISIBLE_COUNT，让视图固定高
        val desiredHeight = itemHeightPx * VISIBLE_COUNT
        val h = resolveSize(desiredHeight, heightSpec)
        super.onMeasure(
            widthSpec,
            MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY)
        )
    }

    /**
     * 设置数据（会重置到 defaultIndex）
     */
    fun setData(data: List<String>, defaultIndex: Int = 0) {
        innerAdapter.data = data
        val safe = if (data.isEmpty()) 0 else defaultIndex.coerceIn(0, data.size - 1)
        currentIndex = safe
        innerAdapter.selectedIndex = safe
        innerAdapter.notifyDataSetChanged()
        post {
            (layoutManager as? LinearLayoutManager)
                ?.scrollToPositionWithOffset(safe, 0)
        }
    }

    /**
     * 更新数据但保持索引（用于"年月变化 → 天数变化"的联动）
     */
    fun updateData(data: List<String>, keepIndex: Int) {
        innerAdapter.data = data
        val safe = if (data.isEmpty()) 0 else keepIndex.coerceIn(0, data.size - 1)
        currentIndex = safe
        innerAdapter.selectedIndex = safe
        innerAdapter.notifyDataSetChanged()
        post {
            (layoutManager as? LinearLayoutManager)
                ?.scrollToPositionWithOffset(safe, 0)
        }
    }

    fun setOnValueChangedListener(listener: (index: Int) -> Unit) {
        onValueChanged = listener
    }

    fun getCurrentIndex(): Int = currentIndex

    /**
     * 主动设置选中索引（不会触发 onValueChanged）
     */
    fun setCurrentIndex(index: Int, smooth: Boolean = false) {
        if (index < 0 || index >= innerAdapter.data.size) return
        if (index == currentIndex) return
        currentIndex = index
        innerAdapter.selectedIndex = index
        innerAdapter.notifyDataSetChanged()
        if (smooth) {
            smoothScrollToPosition(index)
        } else {
            (layoutManager as? LinearLayoutManager)?.scrollToPositionWithOffset(index, 0)
        }
    }

    /**
     * 遍历可见 item，找中心 Y 坐标离 RecyclerView 中心最近的 position
     */
    private fun findCenterPosition(): Int {
        val lm = layoutManager as? LinearLayoutManager ?: return -1
        val rvCenter = height / 2
        var bestPos = -1
        var bestDist = Int.MAX_VALUE
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val childCenter = (child.top + child.bottom) / 2
            val dist = Math.abs(childCenter - rvCenter)
            if (dist < bestDist) {
                bestDist = dist
                bestPos = lm.getPosition(child)
            }
        }
        return bestPos
    }

    // ============================================================
    // Adapter
    // ============================================================

    inner class InnerAdapter : Adapter<InnerAdapter.VH>() {
        var data: List<String> = emptyList()
        var selectedIndex: Int = 0

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val tv = TextView(parent.context).apply {
                layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, itemHeightPx)
                gravity = Gravity.CENTER
                includeFontPadding = false
            }
            return VH(tv)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val tv = holder.itemView as TextView
            tv.text = data.getOrElse(position) { "" }
            if (position == selectedIndex) {
                tv.setTextColor(COLOR_SELECTED)
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, SIZE_SELECTED)
                tv.typeface = Typeface.DEFAULT_BOLD
            } else {
                tv.setTextColor(COLOR_NORMAL)
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, SIZE_NORMAL)
                tv.typeface = Typeface.DEFAULT
            }
        }

        override fun getItemCount(): Int = data.size

        inner class VH(itemView: View) : ViewHolder(itemView)
    }
}