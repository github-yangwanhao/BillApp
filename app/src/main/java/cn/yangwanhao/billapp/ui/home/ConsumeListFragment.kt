package cn.yangwanhao.billapp.ui.home

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import cn.yangwanhao.billapp.common.DateUtil
import cn.yangwanhao.billapp.databinding.FragmentBillListBinding
import cn.yangwanhao.billapp.ui.adapter.BillListAdapter
import cn.yangwanhao.billapp.ui.home.add.AddExpenseDialogFragment

class ConsumeListFragment : Fragment() {

    private var _binding: FragmentBillListBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: BillListAdapter

    companion object {
        fun newInstance(): ConsumeListFragment {
            return ConsumeListFragment()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBillListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val layoutManager = LinearLayoutManager(context)
        binding.recyclerView.layoutManager = layoutManager

        // 🔥 创建 Adapter
        adapter = BillListAdapter(
            onItemClick = { bill -> showBillDetail(bill) },
            onItemLongClick = { bill -> showDeleteConfirm(bill) }
        )
        binding.recyclerView.adapter = adapter

        // 🔥 初始显示空状态（避免数据加载前空白）
        showEmptyState(true)

        // 🔥 监听数据变化
        (parentFragment as? HomeFragment)?.let { homeFragment ->
            homeFragment.consumeViewModel.adapterItems.observe(viewLifecycleOwner) { items ->
                // 安全处理：如果 items 为 null，当作空列表
                val safeItems = items ?: emptyList()
                adapter.submitList(safeItems)
                binding.swipeRefreshLayout.isRefreshing = false

                // 🔥 控制空状态显示
                showEmptyState(safeItems.isEmpty())
            }
        }

        // 🔥 下拉刷新
        binding.swipeRefreshLayout.setOnRefreshListener {
            (parentFragment as? HomeFragment)?.refreshConsume()
        }

        // 🔥 滚动加载更多
        binding.recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                super.onScrolled(recyclerView, dx, dy)
                if (dy > 0) {
                    val totalItemCount = layoutManager.itemCount
                    val lastVisibleItem = layoutManager.findLastVisibleItemPosition()
                    if (lastVisibleItem >= totalItemCount - 3) {
                        (parentFragment as? HomeFragment)?.loadMoreConsume()
                    }
                }
                // 🆕 获取吸顶月份
                val firstVisible = layoutManager.findFirstVisibleItemPosition()
                if (firstVisible != RecyclerView.NO_POSITION) {
                    val item = adapter.currentItems().getOrNull(firstVisible)
                    if (item is BillListAdapter.BillItem) {
                        // 直接用 displayDate / 100 得到月份
                        (parentFragment as? HomeFragment)?.onConsumeScrollMonthChanged(item.displayDate / 100)
                    } else if (item is BillListAdapter.DayHeader) {
                        (parentFragment as? HomeFragment)?.onConsumeScrollMonthChanged(item.displayDate / 100)
                    }
                }
            }
        })
    }

    // ============================================================
    //  空状态控制
    // ============================================================
    private fun showEmptyState(isEmpty: Boolean) {
        if (isEmpty) {
            binding.emptyView.visibility = View.VISIBLE
            binding.recyclerView.visibility = View.GONE
        } else {
            binding.emptyView.visibility = View.GONE
            binding.recyclerView.visibility = View.VISIBLE
        }
    }

    // ============================================================
    //  点击查看详情（含编辑按钮）
    // ============================================================
    @SuppressLint("DefaultLocale")
    private fun showBillDetail(bill: BillListAdapter.BillItem) {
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
                showEditDialog(bill.id)
            }
            .show()
    }

    private fun showEditDialog(billId: Long) {
        val dialog = AddExpenseDialogFragment.newInstanceForEdit(billId)
        dialog.setOnSaveSuccessListener {
            (parentFragment as? HomeFragment)?.refreshConsume()
        }
        dialog.show(parentFragmentManager, "EditExpenseDialog")
    }

    // ============================================================
    //  长按删除
    // ============================================================
    @SuppressLint("DefaultLocale")
    private fun showDeleteConfirm(bill: BillListAdapter.BillItem) {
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
        
        确定要删除这笔账单吗？""".trimIndent()

        AlertDialog.Builder(requireContext())
            .setTitle("⚠️ 删除确认")
            .setMessage(message)
            .setPositiveButton("删除") { _, _ ->
                (parentFragment as? HomeFragment)?.deleteConsumeBill(bill.id)
            }
            .setNegativeButton("取消", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}