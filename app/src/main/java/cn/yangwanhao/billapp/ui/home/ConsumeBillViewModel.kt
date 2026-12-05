package cn.yangwanhao.billapp.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import cn.yangwanhao.billapp.common.Constant
import cn.yangwanhao.billapp.database.BillDatabase
import cn.yangwanhao.billapp.dto.MonthSummary
import cn.yangwanhao.billapp.entity.ConsumeBill
import cn.yangwanhao.billapp.repository.ConsumeBillRepository
import cn.yangwanhao.billapp.repository.DictRepository
import cn.yangwanhao.billapp.ui.adapter.BillListAdapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ConsumeBillViewModel(application: Application) : AndroidViewModel(application) {

    private val database = BillDatabase.getDatabase(application)
    private val consumeBillDao = database.consumeBillDao()
    private val dictDao = database.dictDao()
    val consumeBillRepository = ConsumeBillRepository(consumeBillDao)
    private val dictRepository = DictRepository(dictDao)

    private val _isLoadingMore = MutableLiveData(false)

    private val pageSize = 20
    private var currentPage = 0
    private var isAllLoaded = false

    private val _rawBills = mutableListOf<ConsumeBill>()

    private var categoryMap: Map<Int, String> = emptyMap()
    private var channelMap: Map<Int, String> = emptyMap()

    // 🔥 日汇总缓存池 & 已加载月份记录
    private val dayTotalsMap = mutableMapOf<Int, Int>()
    private val loadedMonths = mutableSetOf<Int>()

    private val _adapterItems = MutableLiveData<List<Any>?>()
    val adapterItems: LiveData<List<Any>?> = _adapterItems

    private val _hasMore = MutableLiveData(true)
    val hasMore: LiveData<Boolean> = _hasMore

    private val _monthSummary = MutableLiveData<MonthSummary?>(null)
    val monthSummary: LiveData<MonthSummary?> = _monthSummary

    private var isLoadingNextPage = false

    fun getMonthSummary(month: Int) {
        viewModelScope.launch {
            try {
                val summary = consumeBillRepository.getMonthSummary(month)
                _monthSummary.postValue(summary)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun loadFirstPage() {
        currentPage = 0
        isAllLoaded = false
        isLoadingNextPage = false
        _rawBills.clear()
        _adapterItems.value = null
        dayTotalsMap.clear()
        loadedMonths.clear() // 刷新时清空缓存

        viewModelScope.launch {
            try {
                if (categoryMap.isEmpty() || channelMap.isEmpty()) {
                    withContext(Dispatchers.IO) {
                        val categories = dictRepository.getAllByKey(Constant.DICT_KEY_CONSUME_CATEGORY)
                        categoryMap = categories.associate { it.id.toInt() to it.dictValue }

                        val channels = dictRepository.getAllByKey(Constant.DICT_KEY_PAY_CHANNEL)
                        channelMap = channels.associate { it.id.toInt() to it.dictValue }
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
        _isLoadingMore.postValue(true)

        try {
            val offset = currentPage * pageSize
            val newBills = consumeBillRepository.getBillsPaged(pageSize, offset)

            // 🔥 按需加载日汇总：提取这页数据涉及的月份
            val newMonths = newBills.map { it.billMonth }.distinct().filter { !loadedMonths.contains(it) }
            if (newMonths.isNotEmpty()) {
                val totals = consumeBillRepository.getDayTotalsByMonths(newMonths)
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
            _isLoadingMore.postValue(false)
        }
    }

    private fun convertToAdapterItems(bills: List<ConsumeBill>): List<Any> {
        if (bills.isEmpty()) return emptyList()

        val items = mutableListOf<Any>()
        var lastDisplayDate = 0

        for (bill in bills) {
            val displayDate = getDisplayDate(bill.billMonth, bill.payDate)

            if (displayDate != lastDisplayDate) {
                lastDisplayDate = displayDate
                val total = dayTotalsMap[displayDate] ?: 0
                items.add(BillListAdapter.DayHeader(displayDate = displayDate, billMonth = bill.billMonth, total = total, isIncome = false))
            }

            val categoryName = categoryMap[bill.categoryId] ?: "未知分类"
            val channelName = channelMap[bill.payChannelId] ?: "未知渠道"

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
                    displayDate = displayDate,
                    isFirstInDay = false
                )
            )
        }

        if (_hasMore.value == true) {
            items.add(BillListAdapter.LoadingPlaceholder(isLoading = true))
        } else if (bills.isNotEmpty()) {
            items.add(BillListAdapter.LoadingPlaceholder(isLoading = false))
        }

        return items
    }

    private fun getDisplayDate(billMonth: Int, payDate: Int): Int {
        return if (billMonth == payDate / 100) {
            payDate
        } else {
            billMonth * 100 + 1
        }
    }

    fun refresh() {
        loadFirstPage()
    }

    fun deleteBill(billId: Long) {
        viewModelScope.launch {
            consumeBillRepository.deleteBillById(billId)
            refresh()
        }
    }
}