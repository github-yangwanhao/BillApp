package cn.yangwanhao.billapp.ui.search

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import cn.yangwanhao.billapp.R
import cn.yangwanhao.billapp.common.Constant
import cn.yangwanhao.billapp.common.MoneyUtil
import cn.yangwanhao.billapp.database.BillDatabase
import cn.yangwanhao.billapp.databinding.FragmentFilterBottomSheetBinding
import cn.yangwanhao.billapp.repository.DictRepository
import cn.yangwanhao.billapp.ui.dialog.CustomDatePickerDialog
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FilterBottomSheetFragment : BottomSheetDialogFragment() {

    private var _binding: FragmentFilterBottomSheetBinding? = null
    private val binding get() = _binding!!

    private var isExpense: Boolean = true
    private lateinit var categoryAdapter: FilterGridAdapter
    private lateinit var channelAdapter: FilterGridAdapter

    private var startDateInt: Int? = null
    private var endDateInt: Int? = null

    // 回调给外部的 SearchFragment
    var onFilterApplied: ((SearchFilter) -> Unit)? = null

    companion object {
        fun newInstance(isExpense: Boolean): FilterBottomSheetFragment {
            val fragment = FilterBottomSheetFragment()
            val args = Bundle()
            args.putBoolean("isExpense", isExpense)
            fragment.arguments = args
            return fragment
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentFilterBottomSheetBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        isExpense = arguments?.getBoolean("isExpense") ?: true

        initViews()
        setupRecyclerViews()
        loadRealData() // 去掉了假数据，开始读数据库
        setupListeners()
    }

    private fun initViews() {
        binding.llChannelSection.visibility = if (isExpense) View.VISIBLE else View.GONE
    }

    private fun setupRecyclerViews() {
        categoryAdapter = FilterGridAdapter(isIncome = !isExpense, isChannel = false) { _ -> }
        binding.rvCategory.layoutManager = GridLayoutManager(requireContext(), 4)
        binding.rvCategory.adapter = categoryAdapter

        channelAdapter = FilterGridAdapter(isIncome = false, isChannel = true) { _ -> }
        binding.rvChannel.layoutManager = GridLayoutManager(requireContext(), 4)
        binding.rvChannel.adapter = channelAdapter
    }

    // 🆕 从数据库加载真实字典
    private fun loadRealData() {
        val dictRepo = DictRepository(BillDatabase.getDatabase(requireContext()).dictDao())
        viewLifecycleOwner.lifecycleScope.launch {
            val categoryKey = if (isExpense) Constant.DICT_KEY_CONSUME_CATEGORY else Constant.DICT_KEY_INCOME_CATEGORY
            val channelKey = Constant.DICT_KEY_PAY_CHANNEL

            val data = withContext(Dispatchers.IO) {
                val cats = dictRepo.getAllByKey(categoryKey)
                val chans = if (isExpense) dictRepo.getAllByKey(channelKey) else emptyList()
                Pair(cats, chans)
            }

            val catItems = data.first.map { FilterGridAdapter.FilterItem(it.id.toInt(), it.dictValue) }
            categoryAdapter.submitList(catItems)

            if (isExpense) {
                val chanItems = data.second.map { FilterGridAdapter.FilterItem(it.id.toInt(), it.dictValue) }
                channelAdapter.submitList(chanItems)
            }
        }
    }

    private fun setupListeners() {
        binding.btnClose.setOnClickListener { dismiss() }

        binding.tvStartDate.setOnClickListener {
            CustomDatePickerDialog(requireContext()) { y, m, d ->
                startDateInt = y * 10000 + m * 100 + d
                binding.tvStartDate.text = String.format("%04d-%02d-%02d", y, m, d)
                binding.tvStartDate.setTextColor(0xFF1C1C1E.toInt())
            }.show()
        }

        binding.tvEndDate.setOnClickListener {
            CustomDatePickerDialog(requireContext()) { y, m, d ->
                endDateInt = y * 10000 + m * 100 + d
                binding.tvEndDate.text = String.format("%04d-%02d-%02d", y, m, d)
                binding.tvEndDate.setTextColor(0xFF1C1C1E.toInt())
            }.show()
        }

        setupAmountInputFilter(binding.etMinAmount)
        setupAmountInputFilter(binding.etMaxAmount)

        binding.btnReset.setOnClickListener {
            startDateInt = null
            endDateInt = null
            binding.tvStartDate.text = "开始日期"
            binding.tvStartDate.setTextColor(0xFFADB5BD.toInt())
            binding.tvEndDate.text = "结束日期"
            binding.tvEndDate.setTextColor(0xFFADB5BD.toInt())
            binding.etMinAmount.setText("")
            binding.etMaxAmount.setText("")
            categoryAdapter.clearSelection()
            if (isExpense) channelAdapter.clearSelection()
        }

        binding.btnConfirm.setOnClickListener {
            val minStr = binding.etMinAmount.text.toString()
            val maxStr = binding.etMaxAmount.text.toString()
            val minAmount = if (minStr.isNotEmpty()) MoneyUtil.yuanStrToFen(minStr) else null
            val maxAmount = if (maxStr.isNotEmpty()) MoneyUtil.yuanStrToFen(maxStr) else null

            val filter = SearchFilter(
                startDate = startDateInt,
                endDate = endDateInt,
                minAmount = minAmount,
                maxAmount = maxAmount,
                categoryId = categoryAdapter.getSelectedId(),
                channelId = if (isExpense) channelAdapter.getSelectedId() else null
            )
            onFilterApplied?.invoke(filter)
            dismiss()
        }
    }

    private fun setupAmountInputFilter(editText: android.widget.EditText) {
        editText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val text = s.toString()
                if (text.startsWith(".")) {
                    editText.setText("0$text")
                    editText.setSelection(editText.text.length)
                }
            }
        })
    }

    override fun onStart() {
        super.onStart()
        val dialog = dialog as? com.google.android.material.bottomsheet.BottomSheetDialog
        dialog?.behavior?.apply {
            state = BottomSheetBehavior.STATE_EXPANDED
            skipCollapsed = true
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}