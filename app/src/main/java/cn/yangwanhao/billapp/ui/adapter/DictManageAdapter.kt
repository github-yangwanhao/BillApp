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
import cn.yangwanhao.billapp.common.Constant
import cn.yangwanhao.billapp.entity.Dict
import cn.yangwanhao.billapp.utils.AvatarHelper
import cn.yangwanhao.billapp.utils.CategoryIconHelper

class DictManageAdapter(
    private val onMenuClick: (Dict) -> Unit
) : RecyclerView.Adapter<DictManageAdapter.ViewHolder>() {

    private val items = mutableListOf<Dict>()

    @SuppressLint("NotifyDataSetChanged")
    fun submitList(newItems: List<Dict>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    /**
     * 拖拽移动：交换列表中的两项并通知刷新
     * 标准的 moveItem 实现，处理向上/向下拖两种情况
     */
    fun moveItem(fromPosition: Int, toPosition: Int) {
        if (fromPosition < toPosition) {
            for (i in fromPosition until toPosition) {
                java.util.Collections.swap(items, i, i + 1)
            }
        } else {
            for (i in fromPosition downTo toPosition + 1) {
                java.util.Collections.swap(items, i, i - 1)
            }
        }
        notifyItemMoved(fromPosition, toPosition)
    }

    /** 获取当前列表（拖拽结束后传给 ViewModel 保存） */
    fun currentItems(): List<Dict> = items.toList()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_dict_manage, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position], onMenuClick)
    }

    override fun getItemCount(): Int = items.size

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val avatarContainer: View = itemView.findViewById(R.id.avatarContainer)
        private val ivAvatarIcon: ImageView = itemView.findViewById(R.id.ivAvatarIcon)
        private val tvAvatarChar: TextView = itemView.findViewById(R.id.tvAvatarChar)
        private val tvName: TextView = itemView.findViewById(R.id.tvName)
        private val tvStatus: TextView = itemView.findViewById(R.id.tvStatus)
        private val tvMenu: TextView = itemView.findViewById(R.id.tvMenu)

        @SuppressLint("SetTextI18n")
        fun bind(item: Dict, onMenuClick: (Dict) -> Unit) {
            // 🔥 根据字典类型 + 名称，判断是否有内置图标
            val hasBuiltin = when (item.dictKey) {
                Constant.DICT_KEY_CONSUME_CATEGORY ->
                    CategoryIconHelper.hasBuiltinBillListIcon(item.dictValue)
                Constant.DICT_KEY_INCOME_CATEGORY ->
                    CategoryIconHelper.hasBuiltinIncomeIcon(item.dictValue)
                Constant.DICT_KEY_PAY_CHANNEL ->
                    CategoryIconHelper.hasBuiltinChannelIcon(item.dictValue)
                else -> false  // 备注类：一律首字
            }

            if (hasBuiltin) {
                // 取内置图标 + 对应色
                val iconData = when (item.dictKey) {
                    Constant.DICT_KEY_INCOME_CATEGORY ->
                        CategoryIconHelper.getIncomeIcon(item.dictValue)
                    Constant.DICT_KEY_PAY_CHANNEL ->
                        CategoryIconHelper.getChannelIcon(item.dictValue)
                    else ->
                        CategoryIconHelper.getBillListIcon(item.dictValue)
                }
                ivAvatarIcon.setImageResource(iconData.first)
                ivAvatarIcon.visibility = View.VISIBLE
                tvAvatarChar.visibility = View.GONE
                setContainerColor(avatarContainer, iconData.second)
            } else {
                // 首字兜底 + hash 稳定色
                ivAvatarIcon.visibility = View.GONE
                tvAvatarChar.visibility = View.VISIBLE
                tvAvatarChar.text = AvatarHelper.firstCharOf(item.dictValue)
                setContainerColor(avatarContainer, AvatarHelper.colorFor(item.dictValue))
            }

            // 名称
            tvName.text = item.dictValue

            // 状态
            val enabled = item.status == "1"
            tvStatus.text = if (enabled) "启用" else "已停用"
            tvStatus.setTextColor(
                if (enabled) 0xFF40C057.toInt() else 0xFF868E96.toInt()
            )

            // 菜单
            tvMenu.setOnClickListener { onMenuClick(item) }
        }

        /** 给容器换背景色（mutate 避免多行共享 drawable 串色） */
        private fun setContainerColor(container: View, color: Int) {
            val bg = (container.background?.mutate() as? GradientDrawable) ?: return
            bg.setColor(color)
            container.background = bg
        }
    }
}