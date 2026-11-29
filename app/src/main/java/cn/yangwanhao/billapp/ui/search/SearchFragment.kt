package cn.yangwanhao.billapp.ui.search

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import cn.yangwanhao.billapp.R
import cn.yangwanhao.billapp.common.DateUtil
import cn.yangwanhao.billapp.databinding.FragmentSearchBinding
import cn.yangwanhao.billapp.ui.adapter.BillListAdapter
import cn.yangwanhao.billapp.ui.adapter.IncomeListAdapter
import cn.yangwanhao.billapp.ui.home.add.AddExpenseDialogFragment
import cn.yangwanhao.billapp.ui.home.add.IncomeAddDialogFragment

class SearchFragment : Fragment() {

    private var _binding: FragmentSearchBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SearchViewModel by viewModels()

    private lateinit var expenseAdapter: BillListAdapter
    private lateinit var incomeAdapter: IncomeListAdapter

    private var isExpense = true
    private var currentFilter = SearchFilter()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSearchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerViews()
        setupSearchBox()
        setupTabs()
        setupListeners()
        setupObservers()

        updateTabUI()
        triggerSearch()
    }

    private fun setupRecyclerViews() {
        // 🆕 支出点击和长按
        expenseAdapter = BillListAdapter(
            onItemClick = { item -> showExpenseDetail(item) },
            onItemLongClick = { item -> showExpenseDeleteConfirm(item) }
        )
        binding.rvSearchExpense.layoutManager = LinearLayoutManager(requireContext())
        binding.rvSearchExpense.adapter = expenseAdapter

        // 🆕 收入点击和长按
        incomeAdapter = IncomeListAdapter(
            onItemClick = { item -> showIncomeDetail(item) },
            onItemLongClick = { item -> showIncomeDeleteConfirm(item) }
        )
        binding.rvSearchIncome.layoutManager = LinearLayoutManager(requireContext())
        binding.rvSearchIncome.adapter = incomeAdapter
    }

    private fun setupListeners() {
        binding.swipeRefresh.setOnRefreshListener {
            triggerSearch()
        }

        viewModel.isRefreshing.observe(viewLifecycleOwner) { isRefreshing ->
            binding.swipeRefresh.isRefreshing = isRefreshing
        }

        binding.rvSearchExpense.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy > 0) {
                    val layoutManager = recyclerView.layoutManager as LinearLayoutManager
                    if (layoutManager.findLastVisibleItemPosition() >= layoutManager.itemCount - 3) {
                        viewModel.loadNextPage()
                    }
                }
            }
        })

        binding.rvSearchIncome.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy > 0) {
                    val layoutManager = recyclerView.layoutManager as LinearLayoutManager
                    if (layoutManager.findLastVisibleItemPosition() >= layoutManager.itemCount - 3) {
                        viewModel.loadNextPage()
                    }
                }
            }
        })
    }

    private fun setupSearchBox() {
        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        binding.etSearch.doAfterTextChanged { text ->
            val keyword = text?.toString()?.trim().orEmpty()
            binding.btnClear.visibility = if (keyword.isEmpty()) View.GONE else View.VISIBLE
            triggerSearch()
        }

        binding.btnClear.setOnClickListener {
            binding.etSearch.setText("")
            hideKeyboard()
        }

        binding.etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard()
                true
            } else false
        }
    }

    private fun setupTabs() {
        binding.tabSearchExpense.setOnClickListener {
            if (isExpense) return@setOnClickListener
            isExpense = true
            updateTabUI()
            viewModel.setExpenseType(true)
            triggerSearch()
        }
        binding.tabSearchIncome.setOnClickListener {
            if (!isExpense) return@setOnClickListener
            isExpense = false
            updateTabUI()
            viewModel.setExpenseType(false)
            triggerSearch()
        }

        binding.btnFilter.setOnClickListener {
            val filterSheet = FilterBottomSheetFragment.newInstance(isExpense)
            filterSheet.onFilterApplied = { filter ->
                currentFilter = filter
                triggerSearch()
            }
            filterSheet.show(childFragmentManager, "AdvancedFilter")
        }
    }

    private fun updateTabUI() {
        if (isExpense) {
            binding.tabSearchExpense.setBackgroundResource(R.drawable.bg_tab_white_selected)
            binding.tabSearchExpense.setTextColor(0xFF2D6A4F.toInt())
            binding.tabSearchIncome.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            binding.tabSearchIncome.setTextColor(0xFF868E96.toInt())

            binding.rvSearchExpense.visibility = View.VISIBLE
            binding.rvSearchIncome.visibility = View.GONE
        } else {
            binding.tabSearchExpense.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            binding.tabSearchExpense.setTextColor(0xFF868E96.toInt())
            binding.tabSearchIncome.setBackgroundResource(R.drawable.bg_tab_white_selected)
            binding.tabSearchIncome.setTextColor(0xFF2D6A4F.toInt())

            binding.rvSearchExpense.visibility = View.GONE
            binding.rvSearchIncome.visibility = View.VISIBLE
        }
    }

    private fun setupObservers() {
        viewModel.expenseResults.observe(viewLifecycleOwner) { list ->
            expenseAdapter.submitList(list)
            if (isExpense) {
                val isRealEmpty = list.isEmpty() || (list.size == 1 && list[0] is BillListAdapter.LoadingPlaceholder)
                showEmptyState(isRealEmpty, "没有找到相关支出记录")
            }
        }

        viewModel.incomeResults.observe(viewLifecycleOwner) { list ->
            incomeAdapter.submitList(list)
            if (!isExpense) {
                val isRealEmpty = list.isEmpty() || (list.size == 1 && list[0] is IncomeListAdapter.IncomeListItem.LoadingPlaceholder)
                showEmptyState(isRealEmpty, "没有找到相关收入记录")
            }
        }
    }

    private fun triggerSearch() {
        val keyword = binding.etSearch.text?.toString()?.trim().orEmpty()
        expenseAdapter.searchKeyword = keyword
        incomeAdapter.searchKeyword = keyword
        viewModel.doSearch(keyword, currentFilter)
    }

    private fun showEmptyState(isEmpty: Boolean, text: String) {
        if (isEmpty) {
            binding.emptyView.visibility = View.VISIBLE
            binding.rvSearchExpense.visibility = View.GONE
            binding.rvSearchIncome.visibility = View.GONE
            binding.tvEmptyText.text = text
        } else {
            binding.emptyView.visibility = View.GONE
            if (isExpense) binding.rvSearchExpense.visibility = View.VISIBLE
            else binding.rvSearchIncome.visibility = View.VISIBLE
        }
    }

    private fun hideKeyboard() {
        val imm = requireContext().getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
        imm.hideSoftInputFromWindow(binding.etSearch.windowToken, 0)
    }

    // ============================================================
    // 🆕 支出：详情 / 编辑 / 删除
    // ============================================================

    @SuppressLint("DefaultLocale")
    private fun showExpenseDetail(bill: BillListAdapter.BillItem) {
        val dateStr = DateUtil.dateIntToDisplay(bill.payDate)
        val amountYuan = bill.amount / 100.0
        val amountStr = String.format("%.2f", amountYuan)
        val sign = if (bill.isIncome) "+" else "-"
        val channel = if (bill.isIncome) "—" else bill.channelName
        val remark = bill.remark.ifEmpty { "无" }

        val message = """
            日期：$dateStr
            分类：${bill.categoryName}
            渠道：$channel
            金额：$sign¥$amountStr
            备注：$remark
        """.trimIndent()

        AlertDialog.Builder(requireContext())
            .setTitle("账单详情")
            .setMessage(message)
            .setPositiveButton("确定", null)
            .setNegativeButton("编辑") { _, _ ->
                showExpenseEditDialog(bill.id)
            }
            .show()
    }

    private fun showExpenseEditDialog(billId: Long) {
        val dialog = AddExpenseDialogFragment.newInstanceForEdit(billId)
        dialog.setOnSaveSuccessListener {
            // 编辑成功后重新查询当前列表
            triggerSearch()
        }
        dialog.show(childFragmentManager, "EditExpenseDialog")
    }

    @SuppressLint("DefaultLocale")
    private fun showExpenseDeleteConfirm(bill: BillListAdapter.BillItem) {
        val dateStr = DateUtil.dateIntToDisplay(bill.payDate)
        val amountYuan = bill.amount / 100.0
        val amountStr = String.format("%.2f", amountYuan)
        val sign = if (bill.isIncome) "+" else "-"
        val remark = bill.remark.ifEmpty { "无" }

        val message = """
            日期：$dateStr
            分类：${bill.categoryName}
            渠道：${bill.channelName}
            金额：$sign¥$amountStr
            备注：$remark
            
            确定要删除这笔账单吗？
        """.trimIndent()

        AlertDialog.Builder(requireContext())
            .setTitle("⚠️ 删除确认")
            .setMessage(message)
            .setPositiveButton("删除") { _, _ ->
                viewModel.deleteExpenseBill(bill.id) {
                    triggerSearch() // 删除成功后重新查询
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    // ============================================================
    // 🆕 收入：详情 / 编辑 / 删除
    // ============================================================

    @SuppressLint("DefaultLocale")
    private fun showIncomeDetail(item: IncomeListAdapter.IncomeListItem.IncomeItem) {
        val dateStr = DateUtil.dateIntToDisplay(item.postDate)
        val belongMonthStr = DateUtil.monthIntToDisplay(item.billMonth)
        val amountStr = String.format("%.2f", item.amount / 100.0)
        val remark = item.remark.ifEmpty { "无" }

        val message = """
            入账日期：$dateStr
            所属月份：$belongMonthStr
            分类：${item.categoryName}
            金额：+¥$amountStr
            备注：$remark
        """.trimIndent()

        AlertDialog.Builder(requireContext())
            .setTitle("收入详情")
            .setMessage(message)
            .setPositiveButton("确定", null)
            .setNegativeButton("编辑") { _, _ ->
                showIncomeEditDialog(item.id)
            }
            .show()
    }

    private fun showIncomeEditDialog(billId: Long) {
        val dialog = IncomeAddDialogFragment.newInstanceForEdit(billId)
        dialog.setOnSaveSuccessListener {
            // 编辑成功后重新查询当前列表
            triggerSearch()
        }
        dialog.show(childFragmentManager, "EditIncomeDialog")
    }

    @SuppressLint("DefaultLocale")
    private fun showIncomeDeleteConfirm(item: IncomeListAdapter.IncomeListItem.IncomeItem) {
        val dateStr = DateUtil.dateIntToDisplay(item.postDate)
        val amountStr = String.format("%.2f", item.amount / 100.0)
        val remark = item.remark.ifEmpty { "无" }

        val message = """
            入账日期：$dateStr
            分类：${item.categoryName}
            金额：+¥$amountStr
            备注：$remark
            
            确定要删除这笔收入吗？
        """.trimIndent()

        AlertDialog.Builder(requireContext())
            .setTitle("⚠️ 删除确认")
            .setMessage(message)
            .setPositiveButton("删除") { _, _ ->
                viewModel.deleteIncomeBill(item.id) {
                    triggerSearch() // 删除成功后重新查询
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}