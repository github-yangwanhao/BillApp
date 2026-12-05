package cn.yangwanhao.billapp.repository

import cn.yangwanhao.billapp.dao.ConsumeBillDao
import cn.yangwanhao.billapp.dto.DaySum
import cn.yangwanhao.billapp.dto.MonthSummary
import cn.yangwanhao.billapp.dto.MonthTotal
import cn.yangwanhao.billapp.entity.ConsumeBill

class ConsumeBillRepository(
    private val consumeBillDao: ConsumeBillDao
) {

    /** 新增一笔消费账单 */
    suspend fun addBill(bill: ConsumeBill): Long {
        return consumeBillDao.insert(bill)
    }

    /** 🔥 更新账单 */
    suspend fun updateBill(bill: ConsumeBill) {
        consumeBillDao.update(bill)
    }

    /** 🔥 按 ID 查询账单 */
    suspend fun getBillById(id: Long): ConsumeBill? {
        return consumeBillDao.getById(id)
    }

    suspend fun deleteBillById(id: Long) {
        consumeBillDao.deleteById(id)
    }

    /**
     * 分页查询支出账单
     */
    suspend fun getBillsPaged(limit: Int, offset: Int): List<ConsumeBill> {
        return consumeBillDao.getBillsPaged(limit, offset)
    }

    /** 批量插入账单 */
    suspend fun insertAll(bills: List<ConsumeBill>) {
        consumeBillDao.insertAll(bills)
    }

    /**
     * 按月份删除所有支出账单
     */
    suspend fun deleteByBillMonth(billMonth: Int) {
        consumeBillDao.deleteByBillMonth(billMonth)
    }

    /**
     * 按月份查询是否有支出账单
     */
    suspend fun countByBillMonth(billMonth: Int): Int {
        return consumeBillDao.countByBillMonth(billMonth)
    }

    /**
     * 查询某个月份的支出汇总（金额 + 笔数）
     */
    suspend fun getMonthSummary(billMonth: Int): MonthSummary {
        return consumeBillDao.getMonthSummary(billMonth)
    }

    /**
     * 查询最近 N 个有数据的月份
     */
    suspend fun getRecentMonths(limit: Int = 12): List<Int> {
        return consumeBillDao.getRecentMonths(limit)
    }

    suspend fun getAllByBillMonth(billMonth: Int): List<ConsumeBill> =
        consumeBillDao.getAllByBillMonth(billMonth)

    suspend fun getDistinctBillMonths(): List<Int> =
        consumeBillDao.getDistinctBillMonths()

    suspend fun getAllMonthTotals(): List<MonthTotal> =
        consumeBillDao.getAllMonthTotals()

    // ==================== 🆕 字典引用计数（删除校验用） ====================

    /** 某分类下有多少条支出账单 */
    suspend fun countByCategoryId(categoryId: Int): Int =
        consumeBillDao.countByCategoryId(categoryId)

    /** 某支付渠道下有多少条支出账单 */
    suspend fun countByChannelId(channelId: Int): Int =
        consumeBillDao.countByChannelId(channelId)

    /** 🆕 搜索支出 */
    suspend fun searchBills(startDate: Int?, endDate: Int?, minAmount: Int?, maxAmount: Int?,
                            categoryId: Int?, channelId: Int?, keyword: String, limit: Int, offset: Int): List<ConsumeBill> {
        return consumeBillDao.searchBills(startDate, endDate, minAmount, maxAmount, categoryId, channelId, keyword, limit, offset)
    }

    suspend fun getDayTotalsByMonths(months: List<Int>): List<DaySum> {
        return consumeBillDao.getDayTotalsByMonths(months)
    }
}