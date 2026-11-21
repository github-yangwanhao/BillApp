package cn.yangwanhao.billapp.ui.profile.dict

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import cn.yangwanhao.billapp.R
import cn.yangwanhao.billapp.databinding.FragmentDictManageBinding
import cn.yangwanhao.billapp.ui.adapter.DictManageAdapter
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import cn.yangwanhao.billapp.entity.Dict
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class DictManageFragment : Fragment() {

    private var _binding: FragmentDictManageBinding? = null
    private val binding get() = _binding!!

    private val viewModel: DictManageViewModel by viewModels()
    private lateinit var adapter: DictManageAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDictManageBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // 🆕 修复全屏页面被系统导航栏遮挡的问题
        ViewCompat.setOnApplyWindowInsetsListener(binding.rvDictList) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            // 保留原来的 8dp padding，再加上系统导航栏的高度
            val originalPaddingBottom = (8 * resources.displayMetrics.density).toInt()
            v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, originalPaddingBottom + bars.bottom)
            insets
        }

        // 列表
        adapter = DictManageAdapter(
            onMenuClick = { item -> showActionMenu(item) }
        )
        binding.rvDictList.layoutManager = LinearLayoutManager(requireContext())
        binding.rvDictList.adapter = adapter

        // 🆕 拖拽排序
        attachDragSort()

        // 返回按钮
        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        // 5 个 Tab 点击
        binding.tabConsumeCategory.setOnClickListener { viewModel.setTab(DictTab.CONSUME_CATEGORY) }
        binding.tabIncomeCategory.setOnClickListener { viewModel.setTab(DictTab.INCOME_CATEGORY) }
        binding.tabPayChannel.setOnClickListener { viewModel.setTab(DictTab.PAY_CHANNEL) }
        binding.tabConsumeRemark.setOnClickListener { viewModel.setTab(DictTab.CONSUME_REMARK) }
        binding.tabIncomeRemark.setOnClickListener { viewModel.setTab(DictTab.INCOME_REMARK) }

        // 新增按钮
        binding.btnAdd.setOnClickListener {
            val state = viewModel.uiState.value ?: return@setOnClickListener
            val dialog = DictEditDialogFragment.newInstanceForCreate(
                dictKey = state.currentTab.key,
                typeLabel = state.currentTab.label
            )
            dialog.onSaved = { viewModel.refresh() }
            dialog.show(childFragmentManager, "DictEditCreate")
        }

        // 观察状态
        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            renderTabs(state.currentTab)
            adapter.submitList(state.items)

            val isEmpty = state.items.isEmpty()
            binding.emptyView.visibility = if (isEmpty) View.VISIBLE else View.GONE
            binding.rvDictList.visibility = if (isEmpty) View.GONE else View.VISIBLE
        }
    }

    /** 高亮当前 Tab */
    private fun renderTabs(current: DictTab) {
        val tabs = mapOf(
            DictTab.CONSUME_CATEGORY to binding.tabConsumeCategory,
            DictTab.INCOME_CATEGORY to binding.tabIncomeCategory,
            DictTab.PAY_CHANNEL to binding.tabPayChannel,
            DictTab.CONSUME_REMARK to binding.tabConsumeRemark,
            DictTab.INCOME_REMARK to binding.tabIncomeRemark
        )
        tabs.forEach { (tab, view) ->
            if (tab == current) {
                view.setBackgroundResource(R.drawable.bg_tab_selected)
                view.setTextColor(ContextCompat.getColor(requireContext(), R.color.pub_primary))
            } else {
                view.background = null
                view.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.pub_nav_icon_inactive)
                )
            }
        }
    }

    /**
     * 🆕 挂载拖拽排序
     * 长按整项开始拖拽，松手后保存顺序
     */
    private fun attachDragSort() {
        var isDragging = false

        val callback = object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP or ItemTouchHelper.DOWN,
            0  // 不支持左右滑删除
        ) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean {
                val from = viewHolder.bindingAdapterPosition
                val to = target.bindingAdapterPosition
                if (from == RecyclerView.NO_POSITION || to == RecyclerView.NO_POSITION) return false
                adapter.moveItem(from, to)
                return true
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                // 不使用滑动删除
            }

            override fun onSelectedChanged(viewHolder: RecyclerView.ViewHolder?, actionState: Int) {
                super.onSelectedChanged(viewHolder, actionState)
                when (actionState) {
                    ItemTouchHelper.ACTION_STATE_DRAG -> {
                        isDragging = true
                        // 拖拽中给个视觉反馈（半透明）
                        viewHolder?.itemView?.alpha = 0.6f
                    }
                    ItemTouchHelper.ACTION_STATE_IDLE -> {
                        if (isDragging) {
                            isDragging = false
                            viewHolder?.itemView?.alpha = 1f
                            // 🔥 拖拽结束，保存顺序
                            viewModel.saveSortOrder(adapter.currentItems())
                        }
                    }
                }
            }

            override fun clearView(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder
            ) {
                super.clearView(recyclerView, viewHolder)
                // 恢复透明度（保险，避免某些情况 onSelectedChanged 没触发）
                viewHolder.itemView.alpha = 1f
            }
        }

        ItemTouchHelper(callback).attachToRecyclerView(binding.rvDictList)
    }

    /** 弹出 ⋮ 操作菜单 */
    private fun showActionMenu(item: Dict) {
        val state = viewModel.uiState.value ?: return
        val toggleLabel = if (item.status == "1") "停用" else "启用"
        val options = arrayOf("编辑", toggleLabel, "删除")

        AlertDialog.Builder(requireContext())
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showEditDialog(item, state.currentTab.label)
                    1 -> {
                        viewModel.toggleStatus(item)
                        Toast.makeText(requireContext(), "已$toggleLabel", Toast.LENGTH_SHORT).show()
                    }
                    2 -> handleDeleteClick(item, state.currentTab.label)
                }
            }
            .show()
    }

    /** 🆕 删除入口：先查引用，再决定弹哪个对话框 */
    private fun handleDeleteClick(item: Dict, typeLabel: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            val count = viewModel.countReference(item)
            if (count > 0) {
                showCannotDeleteDialog(item, count)
            } else {
                showDeleteConfirmDialog(item, typeLabel)
            }
        }
    }

    /** 🆕 有引用：无法删除，引导停用 */
    private fun showCannotDeleteDialog(item: Dict, count: Int) {
        AlertDialog.Builder(requireContext())
            .setTitle("⚠️ 无法删除")
            .setMessage(
                "「${item.dictValue}」下还有 $count 笔账单。\n\n" +
                        "建议将其停用，停用后：\n" +
                        "· 记账时不再出现在选择列表\n" +
                        "· 历史账单展示不受影响"
            )
            .setPositiveButton("停用") { _, _ ->
                viewModel.toggleStatus(item)
                Toast.makeText(requireContext(), "已停用", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    /** 🆕 无引用：二次确认后删除 */
    private fun showDeleteConfirmDialog(item: Dict, typeLabel: String) {
        AlertDialog.Builder(requireContext())
            .setTitle("⚠️ 删除确认")
            .setMessage("确定删除$typeLabel「${item.dictValue}」吗？\n此操作不可恢复。")
            .setPositiveButton("删除") { _, _ ->
                viewModel.deleteDict(item)
                Toast.makeText(requireContext(), "已删除", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    /** 打开编辑对话框 */
    private fun showEditDialog(item: Dict, typeLabel: String) {
        val dialog = DictEditDialogFragment.newInstanceForEdit(item, typeLabel)
        dialog.onSaved = { viewModel.refresh() }
        dialog.show(childFragmentManager, "DictEditEdit")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}