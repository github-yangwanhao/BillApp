package cn.yangwanhao.billapp.ui.search

import android.annotation.SuppressLint
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import cn.yangwanhao.billapp.R
import cn.yangwanhao.billapp.utils.AvatarHelper
import cn.yangwanhao.billapp.utils.CategoryIconHelper

class FilterGridAdapter(
    private val isIncome: Boolean,
    private val isChannel: Boolean,
    private val onItemSelected: (Int?) -> Unit // 回调选中的 ID
) : RecyclerView.Adapter<FilterGridAdapter.ViewHolder>() {

    // 假数据类
    data class FilterItem(val id: Int, val name: String)

    private val items = mutableListOf<FilterItem>()
    private var selectedId: Int? = null

    // 当前选中的 ID
    fun getSelectedId() = selectedId

    @SuppressLint("NotifyDataSetChanged")
    fun submitList(newItems: List<FilterItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    @SuppressLint("NotifyDataSetChanged")
    fun clearSelection() {
        selectedId = null
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_filter_grid, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position], selectedId == items[position].id)
    }

    override fun getItemCount(): Int = items.size

    // 在 ViewHolder 里声明根布局
    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val llItemRoot: View = itemView.findViewById(R.id.llItemRoot) // 🆕
        private val flIconBg: View = itemView.findViewById(R.id.flIconBg)
        private val ivIcon: ImageView = itemView.findViewById(R.id.ivIcon)
        private val tvIconChar: TextView = itemView.findViewById(R.id.tvIconChar)
        private val tvName: TextView = itemView.findViewById(R.id.tvName)

        @SuppressLint("SetTextI18n")
        fun bind(item: FilterItem, isSelected: Boolean) {
            tvName.text = item.name

            // 1. 设置图标（保持原逻辑）
            val hasBuiltin = when {
                isChannel -> CategoryIconHelper.hasBuiltinChannelIcon(item.name)
                isIncome -> CategoryIconHelper.hasBuiltinIncomeIcon(item.name)
                else -> CategoryIconHelper.hasBuiltinBillListIcon(item.name)
            }
            var color = 0
            if (hasBuiltin) {
                val iconData = when {
                    isChannel -> CategoryIconHelper.getChannelIcon(item.name)
                    isIncome -> CategoryIconHelper.getIncomeIcon(item.name)
                    else -> CategoryIconHelper.getBillListIcon(item.name)
                }
                ivIcon.setImageResource(iconData.first)
                ivIcon.visibility = View.VISIBLE
                tvIconChar.visibility = View.GONE
                color = iconData.second
            } else {
                ivIcon.visibility = View.GONE
                tvIconChar.visibility = View.VISIBLE
                tvIconChar.text = AvatarHelper.firstCharOf(item.name)
                color = AvatarHelper.colorFor(item.name)
            }
            val bg = (flIconBg.background?.mutate() as? GradientDrawable)
            bg?.setColor(color)
            flIconBg.background = bg

            // 2. 🆕 设置整个卡片的选中状态
            if (isSelected) {
                llItemRoot.setBackgroundResource(R.drawable.bg_filter_item_selected)
                tvName.setTextColor(ContextCompat.getColor(itemView.context, R.color.pub_primary))
                tvName.setTypeface(null, android.graphics.Typeface.BOLD)
            } else {
                llItemRoot.setBackgroundResource(R.drawable.bg_filter_item_normal)
                tvName.setTextColor(0xFF495057.toInt())
                tvName.setTypeface(null, android.graphics.Typeface.NORMAL)
            }

            // 3. 点击事件
            itemView.setOnClickListener {
                selectedId = if (selectedId == item.id) null else item.id
                notifyDataSetChanged()
                onItemSelected(selectedId)
            }
        }
    }
}