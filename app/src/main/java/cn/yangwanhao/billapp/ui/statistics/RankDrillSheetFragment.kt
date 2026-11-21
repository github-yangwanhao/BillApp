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
import cn.yangwanhao.billapp.utils.AvatarHelper
import cn.yangwanhao.billapp.utils.CategoryIconHelper
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class RankDrillSheetFragment : BottomSheetDialogFragment() {

    companion object {
        private const val ARG_CATEGORY_ID = "categoryId"
        private const val ARG_CATEGORY_NAME = "categoryName"
        private const val ARG_IS_INCOME = "isIncome"
        private const val ARG_IS_CHANNEL = "isChannel"
        private const val ARG_PERIOD_TEXT = "periodText"
        private const val ARG_START = "start"
        private const val ARG_END = "end"

        /** 分类下钻 */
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

        /** 渠道下钻 */
        fun newInstanceForChannel(
            channelId: Int,
            channelName: String,
            periodText: String,
            start: Int,
            end: Int
        ): RankDrillSheetFragment {
            val f = RankDrillSheetFragment()
            f.arguments = Bundle().apply {
                putInt(ARG_CATEGORY_ID, channelId)
                putString(ARG_CATEGORY_NAME, channelName)
                putBoolean(ARG_IS_INCOME, false)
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
        val targetId = args.getInt(ARG_CATEGORY_ID)
        val targetName = args.getString(ARG_CATEGORY_NAME) ?: ""
        val isIncome = args.getBoolean(ARG_IS_INCOME)
        val isChannel = args.getBoolean(ARG_IS_CHANNEL, false)
        val periodText = args.getString(ARG_PERIOD_TEXT) ?: ""
        val start = args.getInt(ARG_START)
        val end = args.getInt(ARG_END)

        // 🔥 头部头像：有内置 → 图标；无内置 → 首字 + 稳定色
        val hasBuiltin = when {
            isChannel -> CategoryIconHelper.hasBuiltinChannelIcon(targetName)
            isIncome -> CategoryIconHelper.hasBuiltinIncomeIcon(targetName)
            else -> CategoryIconHelper.hasBuiltinBillListIcon(targetName)
        }

        val finalColor: Int
        if (hasBuiltin) {
            val iconData = when {
                isChannel -> CategoryIconHelper.getChannelIcon(targetName)
                isIncome -> CategoryIconHelper.getIncomeIcon(targetName)
                else -> CategoryIconHelper.getBillListIcon(targetName)
            }
            binding.ivSheetIcon.setImageResource(iconData.first)
            binding.ivSheetIcon.visibility = View.VISIBLE
            binding.tvSheetIconChar.visibility = View.GONE
            finalColor = iconData.second
        } else {
            binding.ivSheetIcon.visibility = View.GONE
            binding.tvSheetIconChar.visibility = View.VISIBLE
            binding.tvSheetIconChar.text = AvatarHelper.firstCharOf(targetName)
            finalColor = AvatarHelper.colorFor(targetName)
        }
        (binding.ivSheetIconContainer.background?.mutate() as? GradientDrawable)?.apply {
            setColor(finalColor)
            binding.ivSheetIconContainer.background = this
        }

        binding.tvSheetName.text = targetName

        // 列表
        binding.rvDrillList.layoutManager = LinearLayoutManager(requireContext())
        binding.rvDrillList.adapter = adapter

        // 关闭
        binding.btnSheetClose.setOnClickListener { dismiss() }

        // 数据加载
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