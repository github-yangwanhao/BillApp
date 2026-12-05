package cn.yangwanhao.billapp.repository

import cn.yangwanhao.billapp.dao.IncomeBillDao
import cn.yangwanhao.billapp.dto.DaySum
import cn.yangwanhao.billapp.entity.IncomeBill

class IncomeBillRepository(
    private val incomeBillDao: IncomeBillDao
) {
    suspend fun addBill(bill: IncomeBill): Long = incomeBillDao.insert(bill)

    suspend fun insertAll(bills: List<IncomeBill>) = incomeBillDao.insertAll(bills)

    /** 🔥 更新收入账单 */
    suspend fun updateBill(bill: IncomeBill) {
        incomeBillDao.update(bill)
    }

    /** 🔥 按 ID 查询收入账单 */
    suspend fun getBillById(id: Long): IncomeBill? {
        return incomeBillDao.getById(id)
    }

    suspend fun deleteBillById(id: Long) = incomeBillDao.deleteById(id)

    suspend fun deleteByBillMonth(billMonth: Int) = incomeBillDao.deleteByBillMonth(billMonth)

    suspend fun getBillsPaged(limit: Int, offset: Int): List<IncomeBill> =
        incomeBillDao.getBillsPaged(limit, offset)

    suspend fun getMonthTotal(billMonth: Int): Int =
        incomeBillDao.getMonthTotal(billMonth)

    suspend fun countByBillMonth(billMonth: Int): Int =
        incomeBillDao.countByBillMonth(billMonth)

    suspend fun countCrossMonthByBillMonth(billMonth: Int): Int =
        incomeBillDao.countCrossMonthByBillMonth(billMonth)

    suspend fun getAllForExport(): List<IncomeBill> =
        incomeBillDao.getAllForExport()

    // ==================== 🆕 字典引用计数（删除校验用） ====================

    /** 某分类下有多少条收入账单 */
    suspend fun countByCategoryId(categoryId: Int): Int =
        incomeBillDao.countByCategoryId(categoryId)

    /** 🆕 搜索收入 */
    suspend fun searchBills(startDate: Int?, endDate: Int?, minAmount: Int?, maxAmount: Int?,
                            categoryId: Int?, keyword: String, limit: Int, offset: Int): List<IncomeBill> {
        return incomeBillDao.searchBills(startDate, endDate, minAmount, maxAmount, categoryId, keyword, limit, offset)
    }

    suspend fun getDayTotalsByMonths(months: List<Int>): List<DaySum> {
        return incomeBillDao.getDayTotalsByMonths(months)
    }
}