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
import java.util.Calendar
import java.util.Date

class IncomeListAdapter(
    private val onItemClick: (IncomeListItem.IncomeItem) -> Unit,
    private val onItemLongClick: (IncomeListItem.IncomeItem) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val TYPE_DAY_HEADER = 0
        private const val TYPE_INCOME_ITEM = 1
        private const val TYPE_LOADING = 2
    }

    private val items = mutableListOf<IncomeListItem>()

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
            is IncomeListItem.DayHeader -> TYPE_DAY_HEADER
            is IncomeListItem.IncomeItem -> TYPE_INCOME_ITEM
            is IncomeListItem.LoadingPlaceholder -> TYPE_LOADING
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_DAY_HEADER -> DayHeaderViewHolder(inflater.inflate(R.layout.item_day_header, parent, false))
            TYPE_INCOME_ITEM -> IncomeItemViewHolder(inflater.inflate(R.layout.item_income, parent, false))
            TYPE_LOADING -> LoadingViewHolder(inflater.inflate(R.layout.item_loading, parent, false))
            else -> throw IllegalArgumentException("Unknown view type: $viewType")
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items[position]) {
            is IncomeListItem.DayHeader -> (holder as DayHeaderViewHolder).bind(item)
            is IncomeListItem.IncomeItem -> {
                val itemHolder = holder as IncomeItemViewHolder
                itemHolder.bind(item, searchKeyword, onItemClick, onItemLongClick)

                // 🔥 联合判断（基于 displayDate）
                val currentDisplayDate = item.displayDate
                val prevItem = if (position > 0) items[position - 1] else null
                val nextItem = if (position < items.size - 1) items[position + 1] else null

                val isFirstInDay = prevItem == null || prevItem is IncomeListItem.DayHeader || (prevItem is IncomeListItem.IncomeItem && prevItem.displayDate != currentDisplayDate)
                val isLastInDay = nextItem == null || nextItem is IncomeListItem.DayHeader || nextItem is IncomeListItem.LoadingPlaceholder || (nextItem is IncomeListItem.IncomeItem && nextItem.displayDate != currentDisplayDate)

                itemHolder.setCardStyle(isFirstInDay, isLastInDay)
            }
            is IncomeListItem.LoadingPlaceholder -> (holder as LoadingViewHolder).bind(item)
        }
    }

    override fun getItemCount(): Int = items.size
    fun currentItems(): List<IncomeListItem> = items.toList()

    sealed class IncomeListItem {
        data class DayHeader(
            val displayDate: Int,
            val billMonth: Int,
            val total: Int,
            val isIncome: Boolean
        ) : IncomeListItem()

        data class IncomeItem(
            val id: Long,
            val categoryName: String,
            val amount: Int,
            val postDate: Int,
            val billMonth: Int,
            val displayDate: Int, // 🆕 加上这个字段
            val remark: String,
            val createTime: Date
        ) : IncomeListItem()

        data class LoadingPlaceholder(
            val isLoading: Boolean
        ) : IncomeListItem()
    }

    class DayHeaderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvDayDate: TextView = itemView.findViewById(R.id.tvDayDate)
        private val tvDayTotal: TextView = itemView.findViewById(R.id.tvDayTotal)

        @SuppressLint("DefaultLocale")
        fun bind(header: IncomeListItem.DayHeader) {
            val year = header.displayDate / 10000
            val month = (header.displayDate % 10000) / 100
            val day = header.displayDate % 100

            val dateCal = Calendar.getInstance().apply { set(year, month - 1, day) }
            val weekDays = arrayOf("日", "一", "二", "三", "四", "五", "六")
            val weekStr = "星期" + weekDays[dateCal.get(Calendar.DAY_OF_WEEK) - 1]

            tvDayDate.text = String.format("%04d-%02d-%02d %s", year, month, day, weekStr)

            val sign = if (header.isIncome) "共收入" else "共支出"
            tvDayTotal.text = "$sign ${String.format("%,.2f", header.total / 100.0)} 元"
        }
    }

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
            keyword: String,
            onItemClick: (IncomeListItem.IncomeItem) -> Unit,
            onItemLongClick: (IncomeListItem.IncomeItem) -> Unit
        ) {
            // ... (头部图标渲染、名称高亮、金额渲染保持不变) ...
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

            tvCategory.text = highlightKeyword(item.categoryName, keyword)

            val yuan = item.amount / 100.0
            tvAmount.text = "+¥${String.format("%.2f", yuan)}"
            tvAmount.setTextColor(ContextCompat.getColor(itemView.context, R.color.income_green))

            // 内部小字保留真实到账日
            val month = (item.postDate % 10000) / 100
            val day = item.postDate % 100
            tvDate.text = String.format("%02d-%02d", month, day)

            if (item.remark.isEmpty()) {
                tvRemark.visibility = View.GONE
            } else {
                tvRemark.visibility = View.VISIBLE
                tvRemark.text = highlightKeyword(item.remark, keyword)
            }

            // 🆕 收入的分摊标签直接复用原本的 tvIncomeBelongMonth
            val isCrossMonth = item.billMonth != item.postDate / 100
            if (!isCrossMonth) {
                tvBelongMonth.visibility = View.GONE
            } else {
                tvBelongMonth.visibility = View.VISIBLE
                val belongYear = item.billMonth / 100
                val belongMonth = item.billMonth % 100
                tvBelongMonth.text = String.format("所属 %04d年%02d月", belongYear, belongMonth)
            }

            itemView.setOnClickListener { onItemClick(item) }
            itemView.setOnLongClickListener { onItemLongClick(item); true }
        }

        private fun highlightKeyword(text: String, keyword: String): CharSequence {
            if (keyword.isEmpty()) return text
            val spannable = android.text.SpannableString(text)
            var startIndex = text.indexOf(keyword, ignoreCase = true)
            while (startIndex >= 0) {
                spannable.setSpan(
                    android.text.style.ForegroundColorSpan(0xFFFF922B.toInt()),
                    startIndex, startIndex + keyword.length,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                startIndex = text.indexOf(keyword, startIndex + 1, ignoreCase = true)
            }
            return spannable
        }

        private fun setContainerColor(color: Int) {
            val bg = (ivIconContainer.background?.mutate() as? GradientDrawable) ?: return
            bg.setColor(color)
            ivIconContainer.background = bg
        }

        fun setCardStyle(isFirstInDay: Boolean, isLastInDay: Boolean) {
            divider.visibility = if (isLastInDay) View.GONE else View.VISIBLE
            val bgRes = when {
                isFirstInDay && isLastInDay -> R.drawable.pub_bill_card_single
                isFirstInDay -> R.drawable.pub_bill_card_top
                isLastInDay -> R.drawable.pub_bill_card_bottom
                else -> R.drawable.pub_bill_card_middle
            }
            itemView.setBackgroundResource(bgRes)

            val lp = itemView.layoutParams as RecyclerView.LayoutParams
            lp.bottomMargin = if (isLastInDay) (12 * itemView.context.resources.displayMetrics.density).toInt() else 0
            itemView.layoutParams = lp
        }
    }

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