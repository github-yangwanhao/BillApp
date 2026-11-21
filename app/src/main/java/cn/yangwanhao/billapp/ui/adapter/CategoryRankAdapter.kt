package cn.yangwanhao.billapp.ui.adapter

import android.annotation.SuppressLint
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import cn.yangwanhao.billapp.R
import cn.yangwanhao.billapp.dto.CategorySum
import cn.yangwanhao.billapp.utils.AvatarHelper
import cn.yangwanhao.billapp.utils.CategoryIconHelper

class CategoryRankAdapter(
    private val isIncome: Boolean,
    private val onItemClick: (CategorySum) -> Unit
) : RecyclerView.Adapter<CategoryRankAdapter.ViewHolder>() {

    private val items = mutableListOf<CategorySum>()
    private var maxTotal = 1
    private var sumTotal = 1

    @SuppressLint("NotifyDataSetChanged")
    fun submitList(newItems: List<CategorySum>) {
        items.clear()
        items.addAll(newItems)
        maxTotal = (newItems.maxOfOrNull { it.total } ?: 1).coerceAtLeast(1)
        sumTotal = (newItems.sumOf { it.total }).coerceAtLeast(1)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_category_rank, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position], isIncome, maxTotal, sumTotal, onItemClick)
    }

    override fun getItemCount(): Int = items.size

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val ivIconContainer: View = itemView.findViewById(R.id.ivRankIconContainer)
        private val ivIcon: ImageView = itemView.findViewById(R.id.ivRankIcon)
        private val tvIconChar: TextView = itemView.findViewById(R.id.tvRankIconChar)
        private val tvName: TextView = itemView.findViewById(R.id.tvRankName)
        private val tvAmount: TextView = itemView.findViewById(R.id.tvRankAmount)
        private val vProgressFill: View = itemView.findViewById(R.id.vProgressFill)
        private val tvPercent: TextView = itemView.findViewById(R.id.tvRankPercent)

        @SuppressLint("DefaultLocale", "SetTextI18n")
        fun bind(
            item: CategorySum,
            isIncome: Boolean,
            maxTotal: Int,
            sumTotal: Int,
            onItemClick: (CategorySum) -> Unit
        ) {
            // 🔥 头像：有内置 → 图标；无内置 → 首字 + 稳定色
            val hasBuiltin = if (isIncome) {
                CategoryIconHelper.hasBuiltinIncomeIcon(item.categoryName)
            } else {
                CategoryIconHelper.hasBuiltinBillListIcon(item.categoryName)
            }

            val finalColor: Int
            if (hasBuiltin) {
                val iconData = if (isIncome) {
                    CategoryIconHelper.getIncomeIcon(item.categoryName)
                } else {
                    CategoryIconHelper.getBillListIcon(item.categoryName)
                }
                ivIcon.setImageResource(iconData.first)
                ivIcon.visibility = View.VISIBLE
                tvIconChar.visibility = View.GONE
                finalColor = iconData.second
            } else {
                ivIcon.visibility = View.GONE
                tvIconChar.visibility = View.VISIBLE
                tvIconChar.text = AvatarHelper.firstCharOf(item.categoryName)
                finalColor = AvatarHelper.colorFor(item.categoryName)
            }
            // 设置容器背景色（mutate 防串色）
            (ivIconContainer.background?.mutate() as? GradientDrawable)?.apply {
                setColor(finalColor)
                ivIconContainer.background = this
            }

            // 名称
            tvName.text = item.categoryName

            // 金额
            tvAmount.text = "¥${String.format("%,.2f", item.total / 100.0)}"
            tvAmount.setTextColor(if (isIncome) 0xFF2B8A3E.toInt() else 0xFF1C1C1E.toInt())

            // 进度条宽度：相对最大值（视觉排名用，第一名满格）
            val barPct = (item.total.toFloat() / maxTotal * 100).toInt()
            // 文字百分比：相对总和（真实占比）
            val textPct = (item.total.toFloat() / sumTotal * 100).toInt()
            tvPercent.text = "$textPct%"

            // 动态设置进度条宽度（post 保证测量后再设置）
            vProgressFill.post {
                val parentWidth = (vProgressFill.parent as? View)?.width ?: 0
                val targetWidth = (parentWidth * barPct / 100f).toInt()
                val lp = vProgressFill.layoutParams
                lp.width = targetWidth
                vProgressFill.layoutParams = lp
            }
            // 填充色与头像色一致
            (vProgressFill.background as? GradientDrawable)?.setColor(finalColor)
                ?: run {
                    val gd = GradientDrawable().apply {
                        cornerRadius = 3f * itemView.resources.displayMetrics.density
                        setColor(finalColor)
                    }
                    vProgressFill.background = gd
                }

            itemView.setOnClickListener { onItemClick(item) }
        }
    }
}