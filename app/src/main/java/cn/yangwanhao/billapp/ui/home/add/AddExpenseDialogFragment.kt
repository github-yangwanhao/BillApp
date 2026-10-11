package cn.yangwanhao.billapp.ui.home.add

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.core.graphics.toColorInt
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import cn.yangwanhao.billapp.BillApplication
import cn.yangwanhao.billapp.R
import cn.yangwanhao.billapp.common.Constant
import cn.yangwanhao.billapp.common.MoneyUtil
import cn.yangwanhao.billapp.databinding.FragmentAddExpenseBinding
import cn.yangwanhao.billapp.entity.ConsumeBill
import cn.yangwanhao.billapp.entity.Dict
import cn.yangwanhao.billapp.dto.InstallmentBillDto
import cn.yangwanhao.billapp.repository.ConsumeBillRepository
import cn.yangwanhao.billapp.repository.DictRepository
import cn.yangwanhao.billapp.ui.adapter.InstallmentPreviewAdapter
import cn.yangwanhao.billapp.ui.dialog.CustomDatePickerDialog
import cn.yangwanhao.billapp.ui.dialog.MonthRangePickerDialog
import cn.yangwanhao.billapp.utils.InstallmentCalculator
import cn.yangwanhao.billapp.utils.InstallmentResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class AddExpenseDialogFragment : DialogFragment() {

    companion object {
        private const val ARG_BILL_ID = "arg_bill_id"

        /** 🔥 编辑模式入口：传入要编辑的账单 ID */
        fun newInstanceForEdit(billId: Long): AddExpenseDialogFragment {
            return AddExpenseDialogFragment().apply {
                arguments = Bundle().apply {
                    putLong(ARG_BILL_ID, billId)
                }
            }
        }
    }

    private var _binding: FragmentAddExpenseBinding? = null
    private val binding get() = _binding!!

    private lateinit var dictRepository: DictRepository
    private lateinit var consumeBillRepository: ConsumeBillRepository

    private var categoryList: List<Dict> = emptyList()
    private var channelList: List<Dict> = emptyList()
    private var remarkList: List<Dict> = emptyList()
    private var selectedCategory: Dict? = null
    private var selectedChannel: Dict? = null

    private val calendar = Calendar.getInstance()
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    // 占位文本常量
    private val normalRemarkText = "请输入或选择备注"
    private val installmentRemarkText = "请输入或选择备注模板"

    // 分期适配器（行内编辑）
    private val installmentPreviewAdapter = InstallmentPreviewAdapter { position, newRemark ->
        currentInstallmentResult?.bills?.get(position)?.remark = newRemark
    }
    private var currentInstallmentResult: InstallmentResult? = null

    private var onSaveSuccess: (() -> Unit)? = null

    // ========== 🔥 编辑模式相关字段 ==========
    /** 要编辑的账单 ID（null 表示新增） */
    private val editingBillId: Long?
        get() = arguments?.getLong(ARG_BILL_ID, -1L)?.takeIf { it > 0 }

    /** 是否是编辑模式 */
    private val isEditMode: Boolean
        get() = editingBillId != null

    /** 编辑模式：原始账单（update 时用来保留不可改的字段） */
    private var originalBill: ConsumeBill? = null

    // ============================================================
    // 生命周期
    // ============================================================

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAddExpenseBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val app = requireContext().applicationContext as BillApplication
        dictRepository = app.dictRepository
        consumeBillRepository = app.consumeBillRepository

        initViews()
        loadDataFromDatabase()
        setupListeners()
        setupInstallmentPreview()
        setupBatchRemark()

        if (isEditMode) {
            // 🔥 编辑模式：标题改成"编辑账单"，UI 由 loadBillForEdit 决定
            binding.tvTitle.text = "编辑账单"
        } else {
            // 新增模式：默认常规模式
            switchToNormalMode()
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        dialog.window?.requestFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.WHITE))
        dialog.window?.setGravity(Gravity.TOP)
        dialog.window?.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT
        )
        return dialog
    }

    override fun onStart() {
        super.onStart()
        // 再次确保全屏（部分机型需要在 onStart 里再设一次）
        dialog?.window?.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    // ============================================================
    // 初始化
    // ============================================================

    private fun initViews() {
        // 🔥 编辑模式不初始化"默认常规模式"（否则会覆盖预填数据）
        if (!isEditMode) {
            selectNormalMode()
        }

        binding.etDate.setText(dateFormat.format(calendar.time))
        binding.etMonthRangePicker.setText("请选择")

        // 消费金额：初始"0"，点击清空，失焦恢复"0"
        binding.etAmount.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                if (binding.etAmount.text.toString() == "0") {
                    binding.etAmount.text?.clear()
                }
            } else {
                if (binding.etAmount.text.isNullOrEmpty()) {
                    binding.etAmount.setText("0")
                }
            }
        }

        // 备注输入框：初始占位文本，点击清空，失焦为空恢复
        binding.etRemark.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                if (binding.etRemark.text.toString() == normalRemarkText) {
                    binding.etRemark.text?.clear()
                }
            } else {
                if (binding.etRemark.text.isNullOrEmpty()) {
                    binding.etRemark.setText(normalRemarkText)
                }
            }
        }

        // 备注模板输入框：类似处理
        binding.etRemarkTemplate.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                if (binding.etRemarkTemplate.text.toString() == installmentRemarkText) {
                    binding.etRemarkTemplate.text?.clear()
                }
            } else {
                if (binding.etRemarkTemplate.text.isNullOrEmpty()) {
                    binding.etRemarkTemplate.setText(installmentRemarkText)
                }
            }
        }
    }

    private fun loadDataFromDatabase() {
        lifecycleScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    Triple(
                        dictRepository.getAllDictValue(Constant.DICT_KEY_CONSUME_CATEGORY),
                        dictRepository.getAllDictValue(Constant.DICT_KEY_PAY_CHANNEL),
                        dictRepository.getAllDictValue(Constant.DICT_KEY_CONSUME_REMARK)
                    )
                }
                categoryList = result.first
                channelList = result.second
                remarkList = result.third

                if (isEditMode) {
                    // 🔥 编辑模式：加载原账单并预填
                    loadBillForEdit()
                } else {
                    // 新增模式：默认选中第一个分类和渠道
                    if (categoryList.isNotEmpty()) {
                        selectedCategory = categoryList[0]
                        binding.etCategory.setText(categoryList[0].dictValue)
                    }
                    if (channelList.isNotEmpty()) {
                        selectedChannel = channelList[0]
                        binding.etPayChannel.setText(channelList[0].dictValue)
                    }
                }

                loadRemarkTags()
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(requireContext(), "加载数据失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /**
     * 🔥 编辑模式：从数据库加载账单，预填 UI
     *
     * - 常规账单：预填所有字段，隐藏"常规/分期"切换
     * - 分期账单：只预填金额和备注，隐藏日期/分类/渠道/切换
     */
    private suspend fun loadBillForEdit() {
        val id = editingBillId ?: return
        val bill = withContext(Dispatchers.IO) {
            consumeBillRepository.getBillById(id)
        }
        if (bill == null) {
            Toast.makeText(requireContext(), "账单不存在或已被删除", Toast.LENGTH_SHORT).show()
            dismiss()
            return
        }
        originalBill = bill

        // 隐藏"常规/分期"切换（编辑时不允许改类型）
        binding.modeSwitchContainer.visibility = View.GONE

        // 金额和备注：两种账单都要预填
        binding.etAmount.setText(MoneyUtil.fenToYuanStr(bill.amount))
        binding.etRemark.setText(bill.remark)

        if (bill.billKind == "INSTALLMENT") {
            // ===== 分期账单：只允许改金额和备注 =====
            // 内部状态对齐（防止误判，虽然 saveBill 已提前分支）
            binding.btnInstallmentMode.isSelected = true
            binding.btnNormalMode.isSelected = false

            binding.dateLayout.visibility = View.GONE
            binding.categoryLayout.visibility = View.GONE
            binding.payChannelLayout.visibility = View.GONE
            binding.installmentParams.visibility = View.GONE
            binding.llRemarkTemplate.visibility = View.GONE
            binding.rvInstallmentPreview.visibility = View.GONE
            binding.tvInstallmentCountHint.visibility = View.GONE
            binding.remarkLayout.visibility = View.VISIBLE
        } else {
            // ===== 常规账单：预填所有字段 =====
            binding.btnNormalMode.isSelected = true
            binding.btnInstallmentMode.isSelected = false

            binding.dateLayout.visibility = View.VISIBLE
            binding.categoryLayout.visibility = View.VISIBLE
            binding.payChannelLayout.visibility = View.VISIBLE
            binding.remarkLayout.visibility = View.VISIBLE
            binding.installmentParams.visibility = View.GONE
            binding.llRemarkTemplate.visibility = View.GONE
            binding.rvInstallmentPreview.visibility = View.GONE
            binding.tvInstallmentCountHint.visibility = View.GONE

            // 日期：yyyyMMdd → "yyyy-MM-dd"
            val s = bill.payDate.toString().padStart(8, '0')
            binding.etDate.setText("${s.substring(0, 4)}-${s.substring(4, 6)}-${s.substring(6, 8)}")

            // 分类
            val category = categoryList.find { it.id.toInt() == bill.categoryId }
            if (category != null) {
                selectedCategory = category
                binding.etCategory.setText(category.dictValue)
            }

            // 支付方式
            val channel = channelList.find { it.id.toInt() == bill.payChannelId }
            if (channel != null) {
                selectedChannel = channel
                binding.etPayChannel.setText(channel.dictValue)
            }
        }
    }

    // ============================================================
    // 监听器
    // ============================================================

    private fun setupListeners() {
        binding.tvCancel.setOnClickListener { dismiss() }
        binding.tvClose.setOnClickListener { dismiss() }
        binding.tvSave.setOnClickListener { saveBill() }
        // 🔥 绑定到整张卡片（父布局），点击任意位置都能触发
        binding.dateLayout.setOnClickListener { showDatePicker() }
        binding.categoryLayout.setOnClickListener { showCategoryPicker() }
        binding.payChannelLayout.setOnClickListener { showPayChannelPicker() }

        // 分期月份范围选择（点击弹出对话框）
        binding.llMonthRangePicker.setOnClickListener {
            if (!binding.btnInstallmentMode.isSelected) {
                Toast.makeText(requireContext(), "请先切换到分期模式", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            showMonthRangePicker()
        }

        // 金额变化时自动更新分期预览
        binding.etAmount.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                if (binding.btnInstallmentMode.isSelected) {
                    updateInstallmentPreviewFromCurrentState()
                }
            }
        })

        binding.btnNormalMode.setOnClickListener { selectNormalMode() }
        binding.btnInstallmentMode.setOnClickListener { selectInstallmentMode() }
    }

    // ============================================================
    // 分期相关（保持原有逻辑）
    // ============================================================

    private fun showMonthRangePicker() {
        val dialog = MonthRangePickerDialog(requireContext())
        dialog.setOnConfirmListener { sYear, sMonth, eYear, eMonth ->
            val displayText = "${sYear}年${sMonth}月 → ${eYear}年${eMonth}月"
            binding.etMonthRangePicker.setText(displayText)
            updateInstallmentPreviewFromCurrentState()
        }
        dialog.show()
    }

    private fun updateInstallmentPreviewFromCurrentState() {
        if (!binding.btnInstallmentMode.isSelected) return

        val rangeText = binding.etMonthRangePicker.text.toString()
        if (rangeText == "请选择" || rangeText.isEmpty()) {
            binding.rvInstallmentPreview.visibility = View.GONE
            binding.tvInstallmentCountHint.visibility = View.GONE
            return
        }

        val pattern = Regex("""(\d{4})年(\d{1,2})月 → (\d{4})年(\d{1,2})月""")
        val matchResult = pattern.find(rangeText)
        if (matchResult == null) {
            binding.rvInstallmentPreview.visibility = View.GONE
            binding.tvInstallmentCountHint.visibility = View.GONE
            return
        }

        val startYear = matchResult.groupValues[1].toInt()
        val startMonth = matchResult.groupValues[2].toInt()
        val endYear = matchResult.groupValues[3].toInt()
        val endMonth = matchResult.groupValues[4].toInt()

        val amountText = binding.etAmount.text.toString().trim()
        val totalAmount = (amountText.toDoubleOrNull() ?: 0.0) * 100
        if (totalAmount <= 0) {
            binding.rvInstallmentPreview.visibility = View.GONE
            binding.tvInstallmentCountHint.visibility = View.GONE
            return
        }

        val baseRemark = binding.etRemark.text.toString().trim()

        try {
            val result = InstallmentCalculator.calculateByYearMonth(
                totalAmount = totalAmount.toInt(),
                startYear = startYear,
                startMonth = startMonth,
                endYear = endYear,
                endMonth = endMonth,
                baseRemark = baseRemark
            )

            // 自动应用模板（如果模板不为空）
            val template = binding.etRemarkTemplate.text.toString().trim()
            if (template.isNotEmpty() && template != installmentRemarkText) {
                result.bills.forEachIndexed { index, bill ->
                    bill.remark = "$template（第${index + 1}期）"
                }
            }

            currentInstallmentResult = result
            installmentPreviewAdapter.submitList(result.bills)
            binding.rvInstallmentPreview.visibility = View.VISIBLE
            binding.tvInstallmentCountHint.visibility = View.VISIBLE
            binding.tvInstallmentCountHint.text = "共 ${result.installmentCount} 期"
        } catch (e: Exception) {
            e.printStackTrace()
            binding.rvInstallmentPreview.visibility = View.GONE
            binding.tvInstallmentCountHint.visibility = View.GONE
        }
    }

    // 批量备注功能
    private fun setupBatchRemark() {
        binding.btnApplyToAll.setOnClickListener {
            val template = binding.etRemarkTemplate.text.toString().trim()
            if (template.isEmpty() || template == installmentRemarkText) {
                Toast.makeText(requireContext(), "请先输入有效的备注模板", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val result = currentInstallmentResult
            if (result == null || result.bills.isEmpty()) {
                Toast.makeText(requireContext(), "请先计算分期账单", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            result.bills.forEachIndexed { index, bill ->
                bill.remark = "$template（第${index + 1}期）"
            }

            installmentPreviewAdapter.refreshData(result.bills)
            Toast.makeText(requireContext(), "已应用到 ${result.bills.size} 期", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupInstallmentPreview() {
        binding.rvInstallmentPreview.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = installmentPreviewAdapter
        }
    }

    private fun switchToNormalMode() {
        binding.dateLayout.visibility = View.VISIBLE
        binding.categoryLayout.visibility = View.VISIBLE
        binding.payChannelLayout.visibility = View.VISIBLE
        binding.installmentParams.visibility = View.GONE
        binding.rvInstallmentPreview.visibility = View.GONE
        binding.tvInstallmentCountHint.visibility = View.GONE
        binding.remarkLayout.visibility = View.VISIBLE
        binding.llRemarkTemplate.visibility = View.GONE
        binding.etRemark.setText(normalRemarkText)
        currentInstallmentResult = null
    }

    private fun switchToInstallmentMode() {
        binding.dateLayout.visibility = View.GONE
        binding.installmentParams.visibility = View.VISIBLE
        binding.remarkLayout.visibility = View.GONE
        binding.llRemarkTemplate.visibility = View.VISIBLE
        binding.etRemarkTemplate.setText(installmentRemarkText)
        if (binding.etMonthRangePicker.text.toString() != "请选择") {
            updateInstallmentPreviewFromCurrentState()
        }
    }

    // ============================================================
    // 金额校验
    // ============================================================

    private fun validateAmount(amountText: String): Int? {
        val trimmed = amountText.trim()
        if (trimmed.isEmpty() || trimmed == "0" || trimmed == "0.0" || trimmed == "0.00") {
            Toast.makeText(requireContext(), "请输入金额", Toast.LENGTH_SHORT).show()
            return null
        }
        // 小数位校验（最多两位）
        if (trimmed.contains(".")) {
            val decimalPart = trimmed.substringAfter(".")
            if (decimalPart.length > 2) {
                Toast.makeText(requireContext(), "金额最多保留两位小数", Toast.LENGTH_SHORT).show()
                return null
            }
        }
        // 🔥 用 MoneyUtil 走 BigDecimal，避免浮点误差
        val amountFen = MoneyUtil.yuanStrToFen(trimmed)
        if (amountFen == null || amountFen <= 0) {
            Toast.makeText(requireContext(), "请输入有效的金额", Toast.LENGTH_SHORT).show()
            return null
        }
        return amountFen
    }

    // ============================================================
    // 保存（新增 + 编辑统一入口）
    // ============================================================

    private fun saveBill() {
        // 🔥 编辑模式走独立分支
        if (isEditMode) {
            saveEditedBill()
            return
        }

        // 以下是新增模式的原有逻辑
        installmentPreviewAdapter.exitEditing()

        if (binding.btnNormalMode.isSelected) {
            saveNormalBill()
        } else {
            saveInstallmentBills()
        }
    }

    private fun saveNormalBill() {
        val amountText = binding.etAmount.text.toString()
        val amountFen = validateAmount(amountText) ?: return

        if (selectedCategory == null) {
            Toast.makeText(requireContext(), "请选择分类", Toast.LENGTH_SHORT).show()
            return
        }
        if (selectedChannel == null) {
            Toast.makeText(requireContext(), "请选择支付方式", Toast.LENGTH_SHORT).show()
            return
        }

        val dateStr = binding.etDate.text.toString()
        val payDate = dateStr.replace("-", "").toIntOrNull()
        if (payDate == null || payDate < 20200101) {
            Toast.makeText(requireContext(), "日期无效", Toast.LENGTH_SHORT).show()
            return
        }
        val billMonth = payDate / 100
        val remark = binding.etRemark.text.toString().trim()
        if (!isRemarkValid(remark)) {
            Toast.makeText(requireContext(), "请输入备注", Toast.LENGTH_SHORT).show()
            return
        }
        val currentTime = Date()

        val bill = ConsumeBill(
            amount = amountFen,
            categoryId = selectedCategory!!.id.toInt(),
            payChannelId = selectedChannel!!.id.toInt(),
            payDate = payDate,
            billMonth = billMonth,
            remark = remark,
            billKind = "NORMAL",
            importFileId = null,
            createTime = currentTime,
            updateTime = currentTime
        )

        lifecycleScope.launch {
            try {
                consumeBillRepository.addBill(bill)
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "保存成功", Toast.LENGTH_SHORT).show()
                    onSaveSuccess?.invoke()
                    dismiss()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "保存失败：${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun saveInstallmentBills() {
        val amountText = binding.etAmount.text.toString()
        val totalAmountFen = validateAmount(amountText) ?: return

        val result = currentInstallmentResult
        if (result == null || result.bills.isEmpty()) {
            Toast.makeText(requireContext(), "请先选择分期月份范围", Toast.LENGTH_SHORT).show()
            return
        }

        if (totalAmountFen != result.totalAmount) {
            Toast.makeText(requireContext(), "总金额已变更，请重新计算分期", Toast.LENGTH_SHORT).show()
            return
        }

        if (selectedCategory == null) {
            Toast.makeText(requireContext(), "请选择分类", Toast.LENGTH_SHORT).show()
            return
        }
        if (selectedChannel == null) {
            Toast.makeText(requireContext(), "请选择支付方式", Toast.LENGTH_SHORT).show()
            return
        }

        for (bill in result.bills) {
            if (!isRemarkValid(bill.remark)) {
                Toast.makeText(requireContext(), "第${bill.installmentIndex}期备注不能为空", Toast.LENGTH_SHORT).show()
                return
            }
        }

        val today = dateFormat.format(Calendar.getInstance().time).replace("-", "").toInt()
        val currentTime = Date()

        val bills = result.bills.map { installment ->
            ConsumeBill(
                amount = installment.amount,
                categoryId = selectedCategory!!.id.toInt(),
                payChannelId = selectedChannel!!.id.toInt(),
                payDate = today,
                billMonth = installment.billMonth,
                remark = installment.remark,
                billKind = "INSTALLMENT",
                importFileId = null,
                createTime = currentTime,
                updateTime = currentTime
            )
        }

        lifecycleScope.launch {
            try {
                consumeBillRepository.insertAll(bills)
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "分期账单保存成功（${bills.size}期）", Toast.LENGTH_SHORT).show()
                    onSaveSuccess?.invoke()
                    dismiss()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "保存失败：${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // ============================================================
    // 🔥 编辑模式：保存
    // ============================================================

    /**
     * 编辑模式：保存修改
     *
     * - 常规账单：所有字段可改
     * - 分期账单：只改金额和备注，其他字段沿用原值
     */
    private fun saveEditedBill() {
        val bill = originalBill ?: return

        // 金额：两种账单都必须有效
        val amountFen = validateAmount(binding.etAmount.text.toString()) ?: return

        if (bill.billKind == "INSTALLMENT") {
            // ===== 分期账单：只改金额和备注 =====
            val remark = binding.etRemark.text.toString().trim()
            if (!isRemarkValid(remark)) {
                Toast.makeText(requireContext(), "请输入备注", Toast.LENGTH_SHORT).show()
                return
            }

            val updated = bill.copy(
                amount = amountFen,
                remark = remark,
                updateTime = Date()
            )
            doUpdate(updated)
        } else {
            // ===== 常规账单：所有字段可改 =====
            val category = selectedCategory
            if (category == null) {
                Toast.makeText(requireContext(), "请选择分类", Toast.LENGTH_SHORT).show()
                return
            }
            val channel = selectedChannel
            if (channel == null) {
                Toast.makeText(requireContext(), "请选择支付方式", Toast.LENGTH_SHORT).show()
                return
            }

            val dateStr = binding.etDate.text.toString()
            val payDate = dateStr.replace("-", "").toIntOrNull()
            if (payDate == null || payDate < 20200101) {
                Toast.makeText(requireContext(), "日期无效", Toast.LENGTH_SHORT).show()
                return
            }
            val billMonth = payDate / 100

            val remark = binding.etRemark.text.toString().trim()
            if (!isRemarkValid(remark)) {
                Toast.makeText(requireContext(), "请输入备注", Toast.LENGTH_SHORT).show()
                return
            }

            val updated = bill.copy(
                amount = amountFen,
                categoryId = category.id.toInt(),
                payChannelId = channel.id.toInt(),
                payDate = payDate,
                billMonth = billMonth,
                remark = remark,
                updateTime = Date()
            )
            doUpdate(updated)
        }
    }

    /** 统一执行更新 + 回调 */
    private fun doUpdate(bill: ConsumeBill) {
        lifecycleScope.launch {
            try {
                consumeBillRepository.updateBill(bill)
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "已保存修改", Toast.LENGTH_SHORT).show()
                    onSaveSuccess?.invoke()
                    dismiss()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "保存失败：${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // ============================================================
    // 弹窗选择器（分类/渠道/日期）
    // ============================================================

    private fun showCategoryPicker() {
        if (categoryList.isEmpty()) {
            Toast.makeText(requireContext(), "暂无分类数据", Toast.LENGTH_SHORT).show()
            return
        }
        val names = categoryList.map { it.dictValue }.toTypedArray()
        AlertDialog.Builder(requireContext())
            .setTitle("选择分类")
            .setItems(names) { _, which ->
                selectedCategory = categoryList[which]
                binding.etCategory.setText(categoryList[which].dictValue)
            }
            .show()
    }

    private fun showPayChannelPicker() {
        if (channelList.isEmpty()) {
            Toast.makeText(requireContext(), "暂无支付方式数据", Toast.LENGTH_SHORT).show()
            return
        }
        val names = channelList.map { it.dictValue }.toTypedArray()
        AlertDialog.Builder(requireContext())
            .setTitle("选择支付方式")
            .setItems(names) { _, which ->
                selectedChannel = channelList[which]
                binding.etPayChannel.setText(channelList[which].dictValue)
            }
            .show()
    }

    // 自定义日期选择器
    private fun showDatePicker() {
        val dialog = CustomDatePickerDialog(requireContext()) { year, month, day ->
            calendar.set(year, month - 1, day)
            binding.etDate.setText(dateFormat.format(calendar.time))
        }
        dialog.show()
    }

    // 备注快捷标签
    private fun loadRemarkTags() {
        binding.llRemarkTags.removeAllViews()
        if (remarkList.isEmpty()) return

        for (remark in remarkList) {
            val tagView = layoutInflater.inflate(R.layout.item_remark_tag, binding.llRemarkTags, false) as TextView
            tagView.text = remark.dictValue
            tagView.setOnClickListener {
                binding.etRemark.setText(remark.dictValue)
                binding.etRemarkTemplate.setText(remark.dictValue)
                if (binding.btnInstallmentMode.isSelected) {
                    updateInstallmentPreviewFromCurrentState()
                }
            }
            binding.llRemarkTags.addView(tagView)
        }
    }

    // ============================================================
    // 对外接口
    // ============================================================

    fun setOnSaveSuccessListener(listener: () -> Unit) {
        onSaveSuccess = listener
    }

    // ============================================================
    // 模式切换按钮样式
    // ============================================================

    private fun selectNormalMode() {
        binding.btnNormalMode.isSelected = true
        binding.btnInstallmentMode.isSelected = false
        binding.btnNormalMode.backgroundTintList = ColorStateList.valueOf("#E8E8E8".toColorInt())
        binding.btnNormalMode.setTextColor("#333333".toColorInt())
        binding.btnInstallmentMode.backgroundTintList = ColorStateList.valueOf(Color.WHITE)
        binding.btnInstallmentMode.setTextColor("#999999".toColorInt())
        switchToNormalMode()
    }

    private fun selectInstallmentMode() {
        binding.btnInstallmentMode.isSelected = true
        binding.btnNormalMode.isSelected = false
        binding.btnInstallmentMode.backgroundTintList = ColorStateList.valueOf("#E8E8E8".toColorInt())
        binding.btnInstallmentMode.setTextColor("#333333".toColorInt())
        binding.btnNormalMode.backgroundTintList = ColorStateList.valueOf(Color.WHITE)
        binding.btnNormalMode.setTextColor("#999999".toColorInt())
        switchToInstallmentMode()
    }

    /**
     * 校验备注是否有效（非空、非仅空白、非默认占位）
     */
    private fun isRemarkValid(remark: String): Boolean {
        val trimmed = remark.trim()
        return trimmed.isNotEmpty() &&
                trimmed != normalRemarkText &&
                trimmed != installmentRemarkText
    }
}