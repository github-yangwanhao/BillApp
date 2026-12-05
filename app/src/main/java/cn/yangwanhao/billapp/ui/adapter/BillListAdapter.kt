package cn.yangwanhao.billapp.ui.adapter

import android.annotation.SuppressLint
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import cn.yangwanhao.billapp.R
import cn.yangwanhao.billapp.utils.AvatarHelper
import cn.yangwanhao.billapp.utils.CategoryIconHelper
import java.util.Calendar

class BillListAdapter(
    private val onItemClick: (BillItem) -> Unit,
    private val onItemLongClick: (BillItem) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        const val TYPE_DAY_HEADER = 0
        const val TYPE_BILL_ITEM = 1
        const val TYPE_LOADING = 2
    }

    private val items = mutableListOf<Any>()

    var searchKeyword: String = ""
        set(value) {
            field = value
            notifyDataSetChanged()
        }

    @SuppressLint("NotifyDataSetChanged")
    fun submitList(newItems: List<Any>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int {
        return when (items[position]) {
            is DayHeader -> TYPE_DAY_HEADER
            is BillItem -> TYPE_BILL_ITEM
            is LoadingPlaceholder -> TYPE_LOADING
            else -> TYPE_DAY_HEADER
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_DAY_HEADER -> DayHeaderViewHolder(inflater.inflate(R.layout.item_day_header, parent, false))
            TYPE_BILL_ITEM -> BillItemViewHolder(inflater.inflate(R.layout.item_bill, parent, false))
            TYPE_LOADING -> LoadingViewHolder(inflater.inflate(R.layout.item_loading, parent, false))
            else -> throw IllegalArgumentException("Unknown view type")
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items[position]) {
            is DayHeader -> (holder as DayHeaderViewHolder).bind(item)
            is BillItem -> {
                val billHolder = holder as BillItemViewHolder
                billHolder.bind(item, searchKeyword, onItemClick, onItemLongClick)

                // 🔥 联合判断是否同一天（必须用 displayDate 判断才能合并月初账单）
                val currentDisplayDate = item.displayDate
                val prevItem = if (position > 0) items[position - 1] else null
                val nextItem = if (position < items.size - 1) items[position + 1] else null

                val isFirstInDay = prevItem == null || prevItem is DayHeader || (prevItem is BillItem && prevItem.displayDate != currentDisplayDate)
                val isLastInDay = nextItem == null || nextItem is DayHeader || nextItem is LoadingPlaceholder || (nextItem is BillItem && nextItem.displayDate != currentDisplayDate)

                billHolder.setCardStyle(isFirstInDay, isLastInDay)
            }
            is LoadingPlaceholder -> (holder as LoadingViewHolder).bind(item)
        }
    }

    override fun getItemCount(): Int = items.size
    fun currentItems(): List<Any> = items.toList()

    // 确保字段名和下面一致
    data class DayHeader(
        val displayDate: Int, // yyyyMMdd
        val billMonth: Int,
        val total: Int,
        val isIncome: Boolean
    )

    data class BillItem(
        val id: Long,
        val categoryName: String,
        val channelName: String,
        val amount: Int,
        val isIncome: Boolean,
        val remark: String = "",
        val payDate: Int,
        val billMonth: Int,
        val displayDate: Int, // 🆕 加上这个字段
        var isFirstInDay: Boolean = false
    )

    data class LoadingPlaceholder(val isLoading: Boolean)

    class DayHeaderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvDayDate: TextView = itemView.findViewById(R.id.tvDayDate)
        private val tvDayTotal: TextView = itemView.findViewById(R.id.tvDayTotal)

        @SuppressLint("DefaultLocale")
        fun bind(header: DayHeader) {
            // 🔥 直接从 displayDate 里拆出年月日，最稳妥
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

    class BillItemViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val txIconContainer: View = itemView.findViewById(R.id.txIconContainer)
        private val txIcon: ImageView = itemView.findViewById(R.id.txIcon)
        private val tvIconChar: TextView = itemView.findViewById(R.id.tvIconChar)
        private val tvCategory: TextView = itemView.findViewById(R.id.tvCategory)
        private val tvInstallmentTag: TextView = itemView.findViewById(R.id.tvInstallmentTag) // 🆕
        private val tvChannel: TextView = itemView.findViewById(R.id.tvChannel)
        private val tvDate: TextView = itemView.findViewById(R.id.tvDate)
        private val tvRemark: TextView = itemView.findViewById(R.id.tvRemark)
        private val tvAmount: TextView = itemView.findViewById(R.id.tvAmount)
        private val divider: View = itemView.findViewById(R.id.divider)

        @SuppressLint("DefaultLocale", "SetTextI18n")
        fun bind(
            bill: BillItem,
            keyword: String,
            onItemClick: (BillItem) -> Unit,
            onItemLongClick: (BillItem) -> Unit
        ) {
            val hasBuiltin = CategoryIconHelper.hasBuiltinBillListIcon(bill.categoryName)
            if (hasBuiltin) {
                val iconData = CategoryIconHelper.getBillListIcon(bill.categoryName)
                txIcon.setImageResource(iconData.first)
                txIcon.visibility = View.VISIBLE
                tvIconChar.visibility = View.GONE
                setContainerColor(iconData.second)
            } else {
                txIcon.visibility = View.GONE
                tvIconChar.visibility = View.VISIBLE
                tvIconChar.text = AvatarHelper.firstCharOf(bill.categoryName)
                setContainerColor(AvatarHelper.colorFor(bill.categoryName))
            }

            tvCategory.text = highlightKeyword(bill.categoryName, keyword)

            // 🆕 判断是否分期跨月
            val isCrossMonth = bill.billMonth != bill.payDate / 100
            if (isCrossMonth) {
                tvInstallmentTag.visibility = View.VISIBLE
                tvInstallmentTag.text = "${bill.billMonth % 100}月分摊"
            } else {
                tvInstallmentTag.visibility = View.GONE
            }

            tvChannel.text = bill.channelName
            tvChannel.visibility = if (bill.channelName.isNullOrEmpty() || bill.channelName == "—") View.GONE else View.VISIBLE

            if (bill.payDate > 0) {
                tvDate.visibility = View.VISIBLE
                val month = (bill.payDate % 10000) / 100
                val day = bill.payDate % 100
                tvDate.text = String.format("%02d-%02d", month, day)
            } else {
                tvDate.visibility = View.GONE
            }

            if (bill.remark.isEmpty()) {
                tvRemark.visibility = View.GONE
            } else {
                tvRemark.visibility = View.VISIBLE
                tvRemark.text = highlightKeyword(bill.remark, keyword)
            }

            val yuan = bill.amount / 100.0
            val amountStr = String.format("%.2f", yuan)
            if (bill.isIncome) {
                tvAmount.text = "+¥$amountStr"
                tvAmount.setTextColor(0xFF51CF66.toInt())
            } else {
                tvAmount.text = "-¥$amountStr"
                tvAmount.setTextColor(0xFFFA5252.toInt())
            }

            itemView.setOnClickListener { onItemClick(bill) }
            itemView.setOnLongClickListener { onItemLongClick(bill); true }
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
            val bg = (txIconContainer.background?.mutate() as? GradientDrawable) ?: return
            bg.setColor(color)
            txIconContainer.background = bg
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

        fun bind(placeholder: LoadingPlaceholder) {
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