package cn.yangwanhao.billapp.ui.search

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import cn.yangwanhao.billapp.common.Constant
import cn.yangwanhao.billapp.database.BillDatabase
import cn.yangwanhao.billapp.repository.ConsumeBillRepository
import cn.yangwanhao.billapp.repository.DictRepository
import cn.yangwanhao.billapp.repository.IncomeBillRepository
import cn.yangwanhao.billapp.ui.adapter.BillListAdapter
import cn.yangwanhao.billapp.ui.adapter.IncomeListAdapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

class SearchViewModel(application: Application) : AndroidViewModel(application) {

    private val db = BillDatabase.getDatabase(application)
    private val consumeRepository = ConsumeBillRepository(db.consumeBillDao())
    private val incomeRepository = IncomeBillRepository(db.incomeBillDao())
    private val dictRepository = DictRepository(db.dictDao())

    var isExpense: Boolean = true
        private set

    // 内存字典缓存（解决 N+1 查询）
    private var categoryMap: Map<Int, String> = emptyMap()
    private var channelMap: Map<Int, String> = emptyMap()

    // 当前搜索条件
    private var currentKeyword = ""
    private var currentStart = 0
    private var currentEnd = 999999

    // ========== 分页状态 ==========
    private val pageSize = 20
    private var currentPage = 0
    private var isAllLoaded = false
    private var isLoading = false
    private var isRefreshReady = false // 字典是否加载完毕

    // 原始数据
    private val _rawExpenseBills = mutableListOf<cn.yangwanhao.billapp.entity.ConsumeBill>()
    private val _rawIncomeBills = mutableListOf<cn.yangwanhao.billapp.entity.IncomeBill>()

    // ========== LiveData ==========
    private val _expenseResults = MutableLiveData<List<Any>>(emptyList())
    val expenseResults: LiveData<List<Any>> = _expenseResults

    private val _incomeResults = MutableLiveData<List<IncomeListAdapter.IncomeListItem>>(emptyList())
    val incomeResults: LiveData<List<IncomeListAdapter.IncomeListItem>> = _incomeResults

    private val _isEmpty = MutableLiveData<Boolean>(true)
    val isEmpty: LiveData<Boolean> = _isEmpty

    private val _isRefreshing = MutableLiveData<Boolean>(false)
    val isRefreshing: LiveData<Boolean> = _isRefreshing

    private val _hasMore = MutableLiveData<Boolean>(true)
    val hasMore: LiveData<Boolean> = _hasMore

    fun setExpenseType(expense: Boolean) {
        this.isExpense = expense
    }

    /**
     * 核心方法：开始搜索（用于首次进入和下拉刷新）
     */
    private var currentFilter = SearchFilter()

    fun doSearch(keyword: String, filter: SearchFilter) {
        if (isLoading) return
        currentKeyword = keyword
        currentFilter = filter

        currentPage = 0
        isAllLoaded = false
        _hasMore.value = true
        _isRefreshing.value = true

        if (isExpense) _rawExpenseBills.clear() else _rawIncomeBills.clear()

        viewModelScope.launch {
            try {
                if (!isRefreshReady || categoryMap.isEmpty()) {
                    withContext(Dispatchers.IO) {
                        val categories = dictRepository.getAllByKey(Constant.DICT_KEY_CONSUME_CATEGORY) +
                                dictRepository.getAllByKey(Constant.DICT_KEY_INCOME_CATEGORY)
                        categoryMap = categories.associate { it.id.toInt() to it.dictValue }
                        val channels = dictRepository.getAllByKey(Constant.DICT_KEY_PAY_CHANNEL)
                        channelMap = channels.associate { it.id.toInt() to it.dictValue }
                    }
                    isRefreshReady = true
                }
                loadNextPageInternal()
            } catch (e: Exception) {
                e.printStackTrace()
                _isRefreshing.value = false
            }
        }
    }

    /**
     * 加载下一页（供 UI 上滑触发）
     */
    fun loadNextPage() {
        if (isLoading || isAllLoaded || !isRefreshReady) return
        viewModelScope.launch {
            loadNextPageInternal()
        }
    }

    private suspend fun loadNextPageInternal() {
        isLoading = true
        try {
            val offset = currentPage * pageSize
            if (isExpense) {
                val newBills = consumeRepository.searchBills(
                    currentFilter.startDate, currentFilter.endDate,
                    currentFilter.minAmount, currentFilter.maxAmount,
                    currentFilter.categoryId, currentFilter.channelId,
                    currentKeyword, pageSize, offset
                )
                _rawExpenseBills.addAll(newBills)

                val hasMoreNow = newBills.size == pageSize
                isAllLoaded = !hasMoreNow
                _hasMore.postValue(hasMoreNow)
                currentPage++

                val items = withContext(Dispatchers.IO) { convertExpenseList(_rawExpenseBills, hasMoreNow) }
                _expenseResults.postValue(items)
                if (offset == 0) _isEmpty.postValue(items.isEmpty() || (items.size == 1 && items[0] is BillListAdapter.LoadingPlaceholder))
            } else {
                val newBills = incomeRepository.searchBills(
                    currentFilter.startDate, currentFilter.endDate,
                    currentFilter.minAmount, currentFilter.maxAmount,
                    currentFilter.categoryId,
                    currentKeyword, pageSize, offset
                )
                _rawIncomeBills.addAll(newBills)

                val hasMoreNow = newBills.size == pageSize
                isAllLoaded = !hasMoreNow
                _hasMore.postValue(hasMoreNow)
                currentPage++

                val items = withContext(Dispatchers.IO) { convertIncomeList(_rawIncomeBills, hasMoreNow) }
                _incomeResults.postValue(items)
                if (offset == 0) _isEmpty.postValue(items.isEmpty() || (items.size == 1 && items[0] is IncomeListAdapter.IncomeListItem.LoadingPlaceholder))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            isLoading = false
            _isRefreshing.postValue(false)
        }
    }

    private fun convertExpenseList(bills: List<cn.yangwanhao.billapp.entity.ConsumeBill>, hasMore: Boolean): List<Any> {
        val items = mutableListOf<Any>()
        for (bill in bills) {
            val categoryName = categoryMap[bill.categoryId] ?: "未知分类"
            val channelName = channelMap[bill.payChannelId] ?: "未知渠道"

            // 🆕 计算 displayDate
            val displayDate = getDisplayDate(bill.billMonth, bill.payDate)

            items.add(
                BillListAdapter.BillItem(
                    id = bill.id,
                    categoryName = categoryName,
                    channelName = channelName,
                    amount = bill.amount,
                    isIncome = false,
                    remark = bill.remark,
                    payDate = bill.payDate,
                    billMonth = bill.billMonth,
                    displayDate = displayDate // 🆕 传入
                )
            )
        }
        if (bills.isNotEmpty()) {
            items.add(BillListAdapter.LoadingPlaceholder(isLoading = hasMore))
        }
        return items
    }

    private fun convertIncomeList(bills: List<cn.yangwanhao.billapp.entity.IncomeBill>, hasMore: Boolean): List<IncomeListAdapter.IncomeListItem> {
        val items = mutableListOf<IncomeListAdapter.IncomeListItem>()
        for (bill in bills) {
            val categoryName = categoryMap[bill.categoryId] ?: "未知分类"

            // 🆕 计算 displayDate
            val displayDate = getDisplayDate(bill.billMonth, bill.postDate)

            items.add(
                IncomeListAdapter.IncomeListItem.IncomeItem(
                    id = bill.id,
                    categoryName = categoryName,
                    amount = bill.amount,
                    postDate = bill.postDate,
                    billMonth = bill.billMonth,
                    displayDate = displayDate, // 🆕 传入
                    remark = bill.remark,
                    createTime = bill.createTime
                )
            )
        }
        if (bills.isNotEmpty()) {
            items.add(IncomeListAdapter.IncomeListItem.LoadingPlaceholder(isLoading = hasMore))
        }
        return items
    }

    // 🆕 核心工具方法：合并 billMonth 和 日期，生成虚拟日期 yyyyMMdd
    private fun getDisplayDate(billMonth: Int, date: Int): Int {
        val year = billMonth / 100
        val month = billMonth % 100
        var day = date % 100

        val cal = Calendar.getInstance().apply { set(year, month - 1, 1) }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        if (day > maxDay) day = maxDay

        return billMonth * 100 + day
    }

    fun deleteExpenseBill(billId: Long, onSuccess: () -> Unit) {
        viewModelScope.launch {
            try {
                consumeRepository.deleteBillById(billId)
                withContext(Dispatchers.Main) { onSuccess() }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun deleteIncomeBill(billId: Long, onSuccess: () -> Unit) {
        viewModelScope.launch {
            try {
                incomeRepository.deleteBillById(billId)
                withContext(Dispatchers.Main) { onSuccess() }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}