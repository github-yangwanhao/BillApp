package cn.yangwanhao.billapp.ui.adapter

import android.annotation.SuppressLint
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import cn.yangwanhao.billapp.R
import cn.yangwanhao.billapp.utils.AvatarHelper
import cn.yangwanhao.billapp.utils.CategoryIconHelper
import java.util.Date

class IncomeListAdapter(
    private val onItemClick: (IncomeListItem.IncomeItem) -> Unit,
    private val onItemLongClick: (IncomeListItem.IncomeItem) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val TYPE_MONTH_HEADER = 0
        private const val TYPE_INCOME_ITEM = 1
        private const val TYPE_LOADING = 2
    }

    private val items = mutableListOf<IncomeListItem>()

    // 🔥 搜索关键词
    var searchKeyword: String = ""
        set(value) {
            field = value
            notifyDataSetChanged()
        }

    @SuppressLint("NotifyDataSetChanged")
    fun submitList(newItems: List<IncomeListItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int {
        return when (items[position]) {
            is IncomeListItem.MonthHeader -> TYPE_MONTH_HEADER
            is IncomeListItem.IncomeItem -> TYPE_INCOME_ITEM
            is IncomeListItem.LoadingPlaceholder -> TYPE_LOADING
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_MONTH_HEADER -> {
                val view = inflater.inflate(R.layout.item_income_month_header, parent, false)
                MonthHeaderViewHolder(view)
            }
            TYPE_INCOME_ITEM -> {
                val view = inflater.inflate(R.layout.item_income, parent, false)
                IncomeItemViewHolder(view)
            }
            TYPE_LOADING -> {
                val view = inflater.inflate(R.layout.item_loading, parent, false)
                LoadingViewHolder(view)
            }
            else -> throw IllegalArgumentException("Unknown view type: $viewType")
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items[position]) {
            is IncomeListItem.MonthHeader -> {
                (holder as MonthHeaderViewHolder).bind(item)
            }
            is IncomeListItem.IncomeItem -> {
                val itemHolder = holder as IncomeItemViewHolder
                // 🔥 传入 searchKeyword
                itemHolder.bind(item, searchKeyword, onItemClick, onItemLongClick)

                val isFirstInMonth = position == 0 ||
                        items[position - 1] is IncomeListItem.MonthHeader
                val isLastInMonth = position == items.size - 1 ||
                        items[position + 1] is IncomeListItem.MonthHeader ||
                        items[position + 1] is IncomeListItem.LoadingPlaceholder

                itemHolder.setCardStyle(isFirstInMonth, isLastInMonth)
            }
            is IncomeListItem.LoadingPlaceholder -> {
                (holder as LoadingViewHolder).bind(item)
            }
        }
    }

    override fun getItemCount(): Int = items.size

    // ========== 数据类 ==========

    sealed class IncomeListItem {
        data class MonthHeader(
            val monthInt: Int,
            val totalAmount: Int
        ) : IncomeListItem()

        data class IncomeItem(
            val id: Long,
            val categoryName: String,
            val amount: Int,
            val postDate: Int,
            val billMonth: Int,
            val remark: String,
            val createTime: Date
        ) : IncomeListItem()

        data class LoadingPlaceholder(
            val isLoading: Boolean
        ) : IncomeListItem()
    }

    // ========== MonthHeader ViewHolder ==========

    class MonthHeaderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvMonth: TextView = itemView.findViewById(R.id.tvMonthTitle)
        private val tvTotal: TextView = itemView.findViewById(R.id.tvMonthTotal)

        @SuppressLint("DefaultLocale")
        fun bind(header: IncomeListItem.MonthHeader) {
            val year = header.monthInt / 100
            val month = header.monthInt % 100
            tvMonth.text = String.format("%04d年%02d月", year, month)
            val yuan = header.totalAmount / 100.0
            tvTotal.text = "所属合计 ¥${String.format("%.2f", yuan)}"
        }
    }

    // ========== IncomeItem ViewHolder ==========

    class IncomeItemViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val ivIconContainer: View = itemView.findViewById(R.id.ivIncomeIconContainer)
        private val ivIcon: ImageView = itemView.findViewById(R.id.ivIncomeIcon)
        private val tvIconChar: TextView = itemView.findViewById(R.id.tvIncomeIconChar)
        private val tvCategory: TextView = itemView.findViewById(R.id.tvIncomeCategory)
        private val tvAmount: TextView = itemView.findViewById(R.id.tvIncomeAmount)
        private val tvRemark: TextView = itemView.findViewById(R.id.tvIncomeRemark)
        private val tvDate: TextView = itemView.findViewById(R.id.tvIncomeDate)
        private val tvBelongMonth: TextView = itemView.findViewById(R.id.tvIncomeBelongMonth)
        private val divider: View = itemView.findViewById(R.id.incomeDivider)

        @SuppressLint("DefaultLocale")
        fun bind(
            item: IncomeListItem.IncomeItem,
            keyword: String, // 🔥 接收关键词
            onItemClick: (IncomeListItem.IncomeItem) -> Unit,
            onItemLongClick: (IncomeListItem.IncomeItem) -> Unit
        ) {
            // 头像
            val hasBuiltin = CategoryIconHelper.hasBuiltinIncomeIcon(item.categoryName)
            if (hasBuiltin) {
                val iconData = CategoryIconHelper.getIncomeIcon(item.categoryName)
                ivIcon.setImageResource(iconData.first)
                ivIcon.visibility = View.VISIBLE
                tvIconChar.visibility = View.GONE
                setContainerColor(iconData.second)
            } else {
                ivIcon.visibility = View.GONE
                tvIconChar.visibility = View.VISIBLE
                tvIconChar.text = AvatarHelper.firstCharOf(item.categoryName)
                setContainerColor(AvatarHelper.colorFor(item.categoryName))
            }

            // 🔥 分类名称高亮
            tvCategory.text = highlightKeyword(item.categoryName, keyword)

            // 金额
            val yuan = item.amount / 100.0
            tvAmount.text = "+¥${String.format("%.2f", yuan)}"
            tvAmount.setTextColor(ContextCompat.getColor(itemView.context, R.color.income_green))

            // 入账日期
            val month = (item.postDate % 10000) / 100
            val day = item.postDate % 100
            tvDate.text = String.format("%02d-%02d", month, day)

            // 🔥 备注高亮
            if (item.remark.isEmpty()) {
                tvRemark.visibility = View.GONE
            } else {
                tvRemark.visibility = View.VISIBLE
                tvRemark.text = highlightKeyword(item.remark, keyword)
            }

            // 所属月份标签
            val postMonth = item.postDate / 100
            if (item.billMonth == postMonth) {
                tvBelongMonth.visibility = View.GONE
            } else {
                tvBelongMonth.visibility = View.VISIBLE
                val belongYear = item.billMonth / 100
                val belongMonth = item.billMonth % 100
                tvBelongMonth.text = String.format("所属 %04d年%02d月", belongYear, belongMonth)
            }

            // 点击事件
            itemView.setOnClickListener { onItemClick(item) }
            itemView.setOnLongClickListener {
                onItemLongClick(item)
                true
            }
        }

        /** 🔥 关键词高亮（橙色） */
        private fun highlightKeyword(text: String, keyword: String): CharSequence {
            if (keyword.isEmpty()) return text
            val spannable = android.text.SpannableString(text)
            var startIndex = text.indexOf(keyword, ignoreCase = true)
            while (startIndex >= 0) {
                val endIndex = startIndex + keyword.length
                spannable.setSpan(
                    android.text.style.ForegroundColorSpan(0xFFFF922B.toInt()), // 橙色
                    startIndex,
                    endIndex,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                startIndex = text.indexOf(keyword, startIndex + 1, ignoreCase = true)
            }
            return spannable
        }

        /** 给容器换背景色 */
        private fun setContainerColor(color: Int) {
            val bg = (ivIconContainer.background?.mutate() as? GradientDrawable) ?: return
            bg.setColor(color)
            ivIconContainer.background = bg
        }

        fun setCardStyle(isFirstInMonth: Boolean, isLastInMonth: Boolean) {
            divider.visibility = if (isLastInMonth) View.GONE else View.VISIBLE
            val bgRes = when {
                isFirstInMonth && isLastInMonth -> R.drawable.pub_bill_card_single
                isFirstInMonth -> R.drawable.pub_bill_card_top
                isLastInMonth -> R.drawable.pub_bill_card_bottom
                else -> R.drawable.pub_bill_card_middle
            }
            itemView.setBackgroundResource(bgRes)
        }
    }

    // ========== Loading ViewHolder ==========

    class LoadingViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val progressBar: ProgressBar = itemView.findViewById(R.id.progressBar)
        private val tvText: TextView = itemView.findViewById(R.id.tv_loading_text)

        fun bind(placeholder: IncomeListItem.LoadingPlaceholder) {
            if (placeholder.isLoading) {
                progressBar.visibility = View.VISIBLE
                tvText.text = "加载中..."
            } else {
                progressBar.visibility = View.GONE
                tvText.text = "— 已加载全部 —"
            }
        }
    }
}