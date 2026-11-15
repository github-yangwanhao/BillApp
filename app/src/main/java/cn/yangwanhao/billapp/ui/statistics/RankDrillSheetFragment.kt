package cn.yangwanhao.billapp.ui.statistics

import android.annotation.SuppressLint
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import cn.yangwanhao.billapp.databinding.FragmentRankDrillSheetBinding
import cn.yangwanhao.billapp.dto.DrillItem
import cn.yangwanhao.billapp.ui.adapter.DrillListAdapter
import cn.yangwanhao.billapp.utils.CategoryIconHelper
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class RankDrillSheetFragment : BottomSheetDialogFragment() {

    companion object {
        private const val ARG_CATEGORY_ID = "categoryId"
        private const val ARG_CATEGORY_NAME = "categoryName"
        private const val ARG_IS_INCOME = "isIncome"
        private const val ARG_IS_CHANNEL = "isChannel"     // 🆕 渠道模式开关
        private const val ARG_PERIOD_TEXT = "periodText"
        private const val ARG_START = "start"
        private const val ARG_END = "end"

        /** 分类下钻（原样保留） */
        fun newInstance(
            categoryId: Int,
            categoryName: String,
            isIncome: Boolean,
            periodText: String,
            start: Int,
            end: Int
        ): RankDrillSheetFragment {
            val f = RankDrillSheetFragment()
            f.arguments = Bundle().apply {
                putInt(ARG_CATEGORY_ID, categoryId)
                putString(ARG_CATEGORY_NAME, categoryName)
                putBoolean(ARG_IS_INCOME, isIncome)
                putBoolean(ARG_IS_CHANNEL, false)
                putString(ARG_PERIOD_TEXT, periodText)
                putInt(ARG_START, start)
                putInt(ARG_END, end)
            }
            return f
        }

        /** 🆕 渠道下钻（新增） */
        fun newInstanceForChannel(
            channelId: Int,
            channelName: String,
            periodText: String,
            start: Int,
            end: Int
        ): RankDrillSheetFragment {
            val f = RankDrillSheetFragment()
            f.arguments = Bundle().apply {
                putInt(ARG_CATEGORY_ID, channelId)        // 复用同一个 key，语义变成 channelId
                putString(ARG_CATEGORY_NAME, channelName)
                putBoolean(ARG_IS_INCOME, false)          // 渠道只有支出
                putBoolean(ARG_IS_CHANNEL, true)
                putString(ARG_PERIOD_TEXT, periodText)
                putInt(ARG_START, start)
                putInt(ARG_END, end)
            }
            return f
        }
    }

    private var _binding: FragmentRankDrillSheetBinding? = null
    private val binding get() = _binding!!

    private val viewModel: DrillSheetViewModel by viewModels()
    private val adapter = DrillListAdapter()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRankDrillSheetBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val args = requireArguments()
        val targetId = args.getInt(ARG_CATEGORY_ID)       // 分类 ID 或渠道 ID
        val targetName = args.getString(ARG_CATEGORY_NAME) ?: ""
        val isIncome = args.getBoolean(ARG_IS_INCOME)
        val isChannel = args.getBoolean(ARG_IS_CHANNEL, false)   // 🆕 兼容旧调用
        val periodText = args.getString(ARG_PERIOD_TEXT) ?: ""
        val start = args.getInt(ARG_START)
        val end = args.getInt(ARG_END)

        // 🔥 头部图标：渠道 → 渠道图标，收入 → 收入分类图标，支出 → 支出分类图标
        val iconData = when {
            isChannel -> CategoryIconHelper.getChannelIcon(targetName)
            isIncome -> CategoryIconHelper.getIncomeIcon(targetName)
            else -> CategoryIconHelper.getBillListIcon(targetName)
        }
        binding.ivSheetIcon.setImageResource(iconData.first)
        (binding.ivSheetIcon.background as? GradientDrawable)?.setColor(iconData.second)

        binding.tvSheetName.text = targetName

        // 列表
        binding.rvDrillList.layoutManager = LinearLayoutManager(requireContext())
        binding.rvDrillList.adapter = adapter

        // 关闭
        binding.btnSheetClose.setOnClickListener { dismiss() }

        // 🔥 数据加载：渠道 / 分类分两条分支
        if (isChannel) {
            viewModel.loadChannelDrillList(targetId, start, end)
        } else {
            viewModel.loadDrillList(targetId, start, end, isIncome)
        }
        viewModel.items.observe(viewLifecycleOwner) { list ->
            adapter.submitList(list)
            renderMetaAndTotal(periodText, list)
        }
    }

    @SuppressLint("SetTextI18n", "DefaultLocale")
    private fun renderMetaAndTotal(periodText: String, list: List<DrillItem>) {
        binding.tvSheetMeta.text = "$periodText · 共 ${list.size} 笔"
        val total = list.sumOf { it.amount }
        binding.tvSheetTotal.text = "¥${String.format("%,.2f", total / 100.0)}"
    }

    override fun onStart() {
        super.onStart()
        // 让 BottomSheet 默认展开到 70% 高度
        val dialog = dialog as? com.google.android.material.bottomsheet.BottomSheetDialog
        dialog?.behavior?.apply {
            state = com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED
            peekHeight = (resources.displayMetrics.heightPixels * 0.5).toInt()
            maxHeight = (resources.displayMetrics.heightPixels * 0.7).toInt()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}