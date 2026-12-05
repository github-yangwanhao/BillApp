package cn.yangwanhao.billapp.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import cn.yangwanhao.billapp.common.Constant
import cn.yangwanhao.billapp.database.BillDatabase
import cn.yangwanhao.billapp.entity.IncomeBill
import cn.yangwanhao.billapp.repository.DictRepository
import cn.yangwanhao.billapp.repository.IncomeBillRepository
import cn.yangwanhao.billapp.ui.adapter.IncomeListAdapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class IncomeBillViewModel(application: Application) : AndroidViewModel(application) {

    private val database = BillDatabase.getDatabase(application)
    private val incomeBillDao = database.incomeBillDao()
    private val dictDao = database.dictDao()
    private val incomeBillRepository = IncomeBillRepository(incomeBillDao)
    private val dictRepository = DictRepository(dictDao)

    private val pageSize = 20
    private var currentPage = 0
    private var isAllLoaded = false

    private val _rawBills = mutableListOf<IncomeBill>()

    private var categoryMap: Map<Int, String> = emptyMap()

    // 🔥 日汇总缓存池 & 已加载月份记录
    private val dayTotalsMap = mutableMapOf<Int, Int>()
    private val loadedMonths = mutableSetOf<Int>()

    private val _adapterItems = MutableLiveData<List<IncomeListAdapter.IncomeListItem>?>()
    val adapterItems: LiveData<List<IncomeListAdapter.IncomeListItem>?> = _adapterItems

    private val _hasMore = MutableLiveData(true)
    val hasMore: LiveData<Boolean> = _hasMore

    private val _monthlyTotal = MutableLiveData(0)
    val monthlyTotal: LiveData<Int> = _monthlyTotal

    private val _monthlyCount = MutableLiveData(0)
    val monthlyCount: LiveData<Int> = _monthlyCount

    private val _crossMonthCount = MutableLiveData(0)
    val crossMonthCount: LiveData<Int> = _crossMonthCount

    private var isLoadingNextPage = false

    fun loadFirstPage() {
        currentPage = 0
        isAllLoaded = false
        isLoadingNextPage = false
        _rawBills.clear()
        _adapterItems.value = null
        dayTotalsMap.clear()
        loadedMonths.clear()

        viewModelScope.launch {
            try {
                if (categoryMap.isEmpty()) {
                    withContext(Dispatchers.IO) {
                        val categories = dictRepository.getAllByKey(Constant.DICT_KEY_INCOME_CATEGORY)
                        categoryMap = categories.associate { it.id.toInt() to it.dictValue }
                    }
                }
                loadNextPageInternal()
            } catch (e: Exception) {
                e.printStackTrace()
                _adapterItems.postValue(emptyList())
            }
        }
    }

    fun loadNextPage() {
        if (isAllLoaded || isLoadingNextPage) return
        viewModelScope.launch {
            loadNextPageInternal()
        }
    }

    private suspend fun loadNextPageInternal() {
        if (isAllLoaded || isLoadingNextPage) return
        isLoadingNextPage = true

        try {
            val offset = currentPage * pageSize
            val newBills = incomeBillRepository.getBillsPaged(pageSize, offset)

            // 🔥 按需加载日汇总
            val newMonths = newBills.map { it.billMonth }.distinct().filter { !loadedMonths.contains(it) }
            if (newMonths.isNotEmpty()) {
                val totals = incomeBillRepository.getDayTotalsByMonths(newMonths)
                totals.forEach { dayTotalsMap[it.date] = it.total }
                loadedMonths.addAll(newMonths)
            }

            _rawBills.addAll(newBills)

            if (newBills.size < pageSize) {
                isAllLoaded = true
                _hasMore.postValue(false)
            } else {
                _hasMore.postValue(true)
            }
            currentPage++

            val items = withContext(Dispatchers.IO) {
                convertToAdapterItems(_rawBills)
            }
            _adapterItems.postValue(items)

        } catch (e: Exception) {
            e.printStackTrace()
            _adapterItems.postValue(emptyList())
        } finally {
            isLoadingNextPage = false
        }
    }

    private fun convertToAdapterItems(bills: List<IncomeBill>): List<IncomeListAdapter.IncomeListItem> {
        if (bills.isEmpty()) return emptyList()

        val items = mutableListOf<IncomeListAdapter.IncomeListItem>()
        var lastDisplayDate = 0

        for (bill in bills) {
            val displayDate = getDisplayDate(bill.billMonth, bill.postDate)

            if (displayDate != lastDisplayDate) {
                lastDisplayDate = displayDate
                val total = dayTotalsMap[displayDate] ?: 0
                items.add(IncomeListAdapter.IncomeListItem.DayHeader(displayDate = displayDate, billMonth = bill.billMonth, total = total, isIncome = true))
            }

            val categoryName = categoryMap[bill.categoryId] ?: "未知分类"
            val item = IncomeListAdapter.IncomeListItem.IncomeItem(
                id = bill.id,
                categoryName = categoryName,
                amount = bill.amount,
                postDate = bill.postDate,
                billMonth = bill.billMonth,
                displayDate = displayDate,
                remark = bill.remark,
                createTime = bill.createTime
            )
            items.add(item)
        }

        if (_hasMore.value == true) {
            items.add(IncomeListAdapter.IncomeListItem.LoadingPlaceholder(isLoading = true))
        } else if (bills.isNotEmpty()) {
            items.add(IncomeListAdapter.IncomeListItem.LoadingPlaceholder(isLoading = false))
        }
        return items
    }

    private fun getDisplayDate(billMonth: Int, postDate: Int): Int {
        return if (billMonth == postDate / 100) {
            postDate
        } else {
            billMonth * 100 + 1
        }
    }

    fun loadMonthStats(billMonth: Int) {
        viewModelScope.launch {
            try {
                val total = incomeBillRepository.getMonthTotal(billMonth)
                val count = incomeBillRepository.countByBillMonth(billMonth)
                val cross = incomeBillRepository.countCrossMonthByBillMonth(billMonth)
                _monthlyTotal.postValue(total)
                _monthlyCount.postValue(count)
                _crossMonthCount.postValue(cross)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun refresh() = loadFirstPage()

    fun deleteBill(billId: Long) {
        viewModelScope.launch {
            incomeBillRepository.deleteBillById(billId)
            refresh()
        }
    }
}