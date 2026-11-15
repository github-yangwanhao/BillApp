package cn.yangwanhao.billapp.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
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

    // ========== 分页相关 ==========
    private val pageSize = 20
    private var currentPage = 0
    private var isAllLoaded = false

    // ========== 原始数据 ==========
    private val _rawBills = mutableListOf<ConsumeBill>()

    // ========== 🔥 新增：全量月份汇总 map（month -> 月合计金额） ==========
    // 来自 SQL 的 SUM 结果，不受分页截断影响
    private var monthTotalsMap: Map<Int, Int> = emptyMap()

    // ========== 转换后的 Adapter 数据 ==========
    private val _adapterItems = MutableLiveData<List<Any>?>(null)
    val adapterItems: LiveData<List<Any>?> = _adapterItems

    private val _hasMore = MutableLiveData(true)
    val hasMore: LiveData<Boolean> = _hasMore

    private val _monthSummary = MutableLiveData<MonthSummary?>(null)
    val monthSummary: LiveData<MonthSummary?> = _monthSummary

    // 🔥 分页加载锁：防止并发请求导致数据重复
    private var isLoadingNextPage = false

    /**
     * 加载某个月的汇总数据
     */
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

    /**
     * 🔥 关键改动：
     * 先异步拉取全量月度汇总，再加载第一页明细
     * 这样 header 的合计永远来自 SQL，不受分页影响
     */
    fun loadFirstPage() {
        currentPage = 0
        isAllLoaded = false
        isLoadingNextPage = false
        _rawBills.clear()
        _adapterItems.value = null

        viewModelScope.launch {
            // ① 先拉全量月汇总
            try {
                val totals = consumeBillRepository.getAllMonthTotals()
                monthTotalsMap = totals.associate { it.month to it.totalAmount }
            } catch (e: Exception) {
                e.printStackTrace()
                monthTotalsMap = emptyMap()
            }
            // ② 再加载第一页明细（此时 map 已就绪）
            loadNextPage()
        }
    }

    fun loadNextPage() {
        if (isAllLoaded || isLoadingNextPage) return

        isLoadingNextPage = true
        _isLoadingMore.value = true

        viewModelScope.launch {
            try {
                val offset = currentPage * pageSize
                val newBills = consumeBillRepository.getBillsPaged(pageSize, offset)

                _rawBills.addAll(newBills)

                if (newBills.size < pageSize) {
                    isAllLoaded = true
                    _hasMore.value = false
                } else {
                    _hasMore.value = true
                }

                val items = withContext(Dispatchers.IO) {
                    convertToAdapterItems(_rawBills)
                }
                _adapterItems.postValue(items)

                currentPage++
            } catch (e: Exception) {
                e.printStackTrace()
                _adapterItems.postValue(emptyList())
            } finally {
                isLoadingNextPage = false
                _isLoadingMore.value = false
            }
        }
    }

    /**
     * 将 ConsumeBill 列表转换为 DateHeader + BillItem 混合列表
     * 🔥 关键改动：月合计从 monthTotalsMap 取，不再用前端 monthTotal 累加
     */
    private suspend fun convertToAdapterItems(
        bills: List<ConsumeBill>
    ): List<Any> {
        if (bills.isEmpty()) return emptyList()

        val items = mutableListOf<Any>()

        val sortedBills = bills.sortedWith(
            compareByDescending<ConsumeBill> { it.billMonth }
                .thenByDescending { it.payDate }
        )

        var lastMonth = 0
        var monthBills = mutableListOf<BillListAdapter.BillItem>()

        for (bill in sortedBills) {
            val categoryName = dictRepository.getCategoryName(bill.categoryId)
            val channelName = dictRepository.getChannelName(bill.payChannelId)

            val billItem = BillListAdapter.BillItem(
                id = bill.id,
                categoryName = categoryName,
                channelName = channelName,
                amount = bill.amount,
                isIncome = false,
                remark = bill.remark,
                payDate = bill.payDate,
                billMonth = bill.billMonth,
                isFirstInDay = false
            )

            if (bill.billMonth != lastMonth && lastMonth != 0) {
                markFirstInDay(monthBills)
                // 🔥 用 SQL 全量合计（如果 map 里没有，才 fallback，理论上不会）
                val realTotal = monthTotalsMap[lastMonth] ?: 0
                items.add(BillListAdapter.MonthHeader(lastMonth, realTotal))
                items.addAll(monthBills)
                monthBills = mutableListOf()
            }

            lastMonth = bill.billMonth
            monthBills.add(billItem)
        }

        if (lastMonth != 0) {
            markFirstInDay(monthBills)
            // 🔥 同上：最后一个月的 header 也用 SQL 全量合计
            val realTotal = monthTotalsMap[lastMonth] ?: 0
            items.add(BillListAdapter.MonthHeader(lastMonth, realTotal))
            items.addAll(monthBills)
        }

        if (_hasMore.value == true) {
            items.add(BillListAdapter.LoadingPlaceholder(isLoading = true))
        } else if (bills.isNotEmpty()) {
            items.add(BillListAdapter.LoadingPlaceholder(isLoading = false))
        }

        return items
    }

    /**
     * 标记每天的第一条账单
     */
    private fun markFirstInDay(bills: MutableList<BillListAdapter.BillItem>) {
        if (bills.isEmpty()) return
        var lastPayDate = 0
        for (bill in bills) {
            if (bill.payDate != lastPayDate) {
                // 新的一天
                bill.isFirstInDay = true
                lastPayDate = bill.payDate
            }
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