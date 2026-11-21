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
import cn.yangwanhao.billapp.dto.ChannelSum
import cn.yangwanhao.billapp.utils.AvatarHelper
import cn.yangwanhao.billapp.utils.CategoryIconHelper

class ChannelRankAdapter(
    private val onItemClick: (ChannelSum) -> Unit
) : RecyclerView.Adapter<ChannelRankAdapter.ViewHolder>() {

    private val items = mutableListOf<ChannelSum>()
    private var maxTotal = 1
    private var sumTotal = 1

    @SuppressLint("NotifyDataSetChanged")
    fun submitList(newItems: List<ChannelSum>) {
        items.clear()
        items.addAll(newItems)
        maxTotal = (newItems.maxOfOrNull { it.total } ?: 1).coerceAtLeast(1)
        // 总和，用于计算真实占比
        sumTotal = (newItems.sumOf { it.total }).coerceAtLeast(1)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_category_rank, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position], maxTotal, sumTotal, onItemClick)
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

        @SuppressLint("DefaultLocale")
        fun bind(
            item: ChannelSum,
            maxTotal: Int,
            sumTotal: Int,
            onItemClick: (ChannelSum) -> Unit
        ) {
            // 🔥 头像：有内置 → 图标；无内置 → 首字 + 稳定色
            val hasBuiltin = CategoryIconHelper.hasBuiltinChannelIcon(item.channelName)

            val finalColor: Int
            if (hasBuiltin) {
                val iconData = CategoryIconHelper.getChannelIcon(item.channelName)
                ivIcon.setImageResource(iconData.first)
                ivIcon.visibility = View.VISIBLE
                tvIconChar.visibility = View.GONE
                finalColor = iconData.second
            } else {
                ivIcon.visibility = View.GONE
                tvIconChar.visibility = View.VISIBLE
                tvIconChar.text = AvatarHelper.firstCharOf(item.channelName)
                finalColor = AvatarHelper.colorFor(item.channelName)
            }
            (ivIconContainer.background?.mutate() as? GradientDrawable)?.apply {
                setColor(finalColor)
                ivIconContainer.background = this
            }

            tvName.text = item.channelName
            tvAmount.text = "¥${String.format("%,.2f", item.total / 100.0)}"
            tvAmount.setTextColor(0xFF1C1C1E.toInt())

            // 进度条宽度：相对最大值（第一名满格）
            val barPct = (item.total.toFloat() / maxTotal * 100).toInt()
            // 文字百分比：相对总和（真实占比）
            val textPct = (item.total.toFloat() / sumTotal * 100).toInt()
            tvPercent.text = "$textPct%"

            vProgressFill.post {
                val parentWidth = (vProgressFill.parent as? View)?.width ?: 0
                vProgressFill.layoutParams = vProgressFill.layoutParams.apply {
                    width = (parentWidth * barPct / 100f).toInt()
                }
            }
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