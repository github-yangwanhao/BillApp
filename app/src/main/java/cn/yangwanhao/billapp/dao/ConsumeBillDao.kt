package cn.yangwanhao.billapp.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import cn.yangwanhao.billapp.dto.DaySum
import cn.yangwanhao.billapp.dto.MonthSummary
import cn.yangwanhao.billapp.dto.MonthTotal
import cn.yangwanhao.billapp.entity.ConsumeBill

@Dao
interface ConsumeBillDao {

    /** 插入一条消费账单 */
    @Insert
    suspend fun insert(bill: ConsumeBill): Long

    /** 🔥 更新一条消费账单（按主键 ID 覆盖） */
    @Update
    suspend fun update(bill: ConsumeBill)

    /** 🔥 按 ID 查询单条（编辑时预填数据用） */
    @Query("SELECT * FROM consume_bill WHERE ID = :id LIMIT 1")
    suspend fun getById(id: Long): ConsumeBill?

    /** 批量插入（用于文件导入） */
    @Insert
    suspend fun insertAll(bills: List<ConsumeBill>)

    @Query("DELETE FROM consume_bill WHERE ID = :id")
    suspend fun deleteById(id: Long)

    /**
     * 分页查询支出账单（按日期倒序）
     * @param limit  每页取多少条
     * @param offset 跳过前面多少条（第一页传0，第二页传20，第三页传40...）
     */
    @Query("SELECT * FROM consume_bill ORDER BY bill_month DESC, pay_date DESC, create_time DESC LIMIT :limit OFFSET :offset")
    suspend fun getBillsPaged(limit: Int, offset: Int): List<ConsumeBill>

    @Query("DELETE FROM consume_bill WHERE BILL_MONTH = :billMonth")
    suspend fun deleteByBillMonth(billMonth: Int)

    @Query("SELECT COUNT(*) FROM consume_bill WHERE BILL_MONTH = :billMonth")
    suspend fun countByBillMonth(billMonth: Int): Int

    /**
     * 查询某个月份的支出汇总
     */
    @Query("SELECT COALESCE(SUM(AMOUNT), 0) as totalAmount, COUNT(*) as count FROM consume_bill WHERE BILL_MONTH = :billMonth")
    suspend fun getMonthSummary(billMonth: Int): MonthSummary

    /**
     * 查询最近 N 个有数据的月份
     */
    @Query("SELECT DISTINCT BILL_MONTH FROM consume_bill ORDER BY BILL_MONTH DESC LIMIT :limit")
    suspend fun getRecentMonths(limit: Int = 12): List<Int>

    // ==================== 🔥 统计相关 ====================

    /** 区间内支出总额 */
    @Query("SELECT COALESCE(SUM(AMOUNT), 0) FROM consume_bill WHERE BILL_MONTH BETWEEN :start AND :end")
    suspend fun sumByRange(start: Int, end: Int): Int

    /** 区间内支出笔数 */
    @Query("SELECT COUNT(*) FROM consume_bill WHERE BILL_MONTH BETWEEN :start AND :end")
    suspend fun countByRange(start: Int, end: Int): Int

    /** 区间内按 BILL_MONTH 分月聚合（用于年度折线图，X 轴 = 月） */
    @Query("""
        SELECT BILL_MONTH AS period, COALESCE(SUM(AMOUNT), 0) AS total
        FROM consume_bill
        WHERE BILL_MONTH BETWEEN :start AND :end
        GROUP BY BILL_MONTH
        ORDER BY BILL_MONTH
    """)
    suspend fun sumGroupByBillMonth(start: Int, end: Int): List<PeriodSum>

    /** 区间内按 POST_DATE 的「日」聚合（用于月度折线图，X 轴 = 日） */
    @Query("""
        SELECT PAY_DATE AS period, COALESCE(SUM(AMOUNT), 0) AS total
        FROM consume_bill
        WHERE BILL_MONTH BETWEEN :start AND :end
        GROUP BY PAY_DATE
        ORDER BY PAY_DATE
    """)
    suspend fun sumGroupByPostDate(start: Int, end: Int): List<PeriodSum>

    /** 汇总模式：按年聚合（BILL_MONTH / 100） */
    @Query("""
        SELECT BILL_MONTH / 100 AS period, COALESCE(SUM(AMOUNT), 0) AS total
        FROM consume_bill
        GROUP BY BILL_MONTH / 100
        ORDER BY period
    """)
    suspend fun sumGroupByYear(): List<PeriodSum>

    /** 区间内按分类聚合（分类排行） */
    @Query("""
        SELECT CATEGORY_ID AS categoryId, COALESCE(SUM(AMOUNT), 0) AS total
        FROM consume_bill
        WHERE BILL_MONTH BETWEEN :start AND :end
        GROUP BY CATEGORY_ID
        ORDER BY total DESC
    """)
    suspend fun sumGroupByCategory(start: Int, end: Int): List<CategorySumRaw>

    /** 区间内按支付方式聚合 */
    @Query("""
        SELECT PAY_CHANNEL_ID AS channelId, COALESCE(SUM(AMOUNT), 0) AS total
        FROM consume_bill
        WHERE BILL_MONTH BETWEEN :start AND :end
        GROUP BY PAY_CHANNEL_ID
        ORDER BY total DESC
    """)
    suspend fun sumGroupByChannel(start: Int, end: Int): List<ChannelSumRaw>

    /** 下钻：某个分类在区间内的所有明细 */
    @Query("""
        SELECT ID AS id, PAY_DATE AS date, REMARK AS remark, AMOUNT AS amount
        FROM consume_bill
        WHERE BILL_MONTH BETWEEN :start AND :end AND CATEGORY_ID = :categoryId
        ORDER BY PAY_DATE DESC, CREATE_TIME DESC
    """)
    suspend fun drillByCategory(categoryId: Int, start: Int, end: Int): List<DrillItemRaw>

    /** 🔥 全表最早的 BILL_MONTH */
    @Query("SELECT MIN(BILL_MONTH) FROM consume_bill")
    suspend fun getMinBillMonth(): Int?

    /** 🔥 全表最晚的 BILL_MONTH */
    @Query("SELECT MAX(BILL_MONTH) FROM consume_bill")
    suspend fun getMaxBillMonth(): Int?

    /** 🔥 导出：某月全部支出（不分页，按日期升序） */
    @Query("SELECT * FROM consume_bill WHERE BILL_MONTH = :billMonth ORDER BY PAY_DATE ASC, CREATE_TIME ASC")
    suspend fun getAllByBillMonth(billMonth: Int): List<ConsumeBill>

    /** 🔥 导出：所有有数据的月份，降序 */
    @Query("SELECT DISTINCT BILL_MONTH FROM consume_bill ORDER BY BILL_MONTH DESC")
    suspend fun getDistinctBillMonths(): List<Int>

    /**
     * 🔥 全量月度汇总（用于首页月卡片合计）
     * 一次性查出所有月的 SUM，不分页，跟列表分页彻底解耦
     */
    @Query("""
        SELECT BILL_MONTH AS month, COALESCE(SUM(AMOUNT), 0) AS totalAmount
        FROM consume_bill
        GROUP BY BILL_MONTH
    """)
    suspend fun getAllMonthTotals(): List<MonthTotal>

    /** 🔥 下钻：某个支付渠道在区间内的所有明细（收入无渠道概念，只有支出用） */
    @Query("""
        SELECT ID AS id, PAY_DATE AS date, REMARK AS remark, AMOUNT AS amount
        FROM consume_bill
        WHERE BILL_MONTH BETWEEN :start AND :end AND PAY_CHANNEL_ID = :channelId
        ORDER BY PAY_DATE DESC, CREATE_TIME DESC
    """)
    suspend fun drillByChannel(channelId: Int, start: Int, end: Int): List<DrillItemRaw>

    // ==================== 🆕 字典引用计数（删除校验用） ====================

    /** 某分类下有多少条支出账单 */
    @Query("SELECT COUNT(*) FROM consume_bill WHERE CATEGORY_ID = :categoryId")
    suspend fun countByCategoryId(categoryId: Int): Int

    /** 某支付渠道下有多少条支出账单 */
    @Query("SELECT COUNT(*) FROM consume_bill WHERE PAY_CHANNEL_ID = :channelId")
    suspend fun countByChannelId(channelId: Int): Int

    /**
     * 🆕 搜索支出账单
     * @param start 起始月份（yyyyMM）
     * @param end 结束月份（yyyyMM）
     * @param keyword 关键词（匹配备注或分类名）
     */
    @Query("""
        SELECT * FROM consume_bill 
        WHERE (:startDate IS NULL OR PAY_DATE >= :startDate)
          AND (:endDate IS NULL OR PAY_DATE <= :endDate)
          AND (:minAmount IS NULL OR AMOUNT >= :minAmount)
          AND (:maxAmount IS NULL OR AMOUNT <= :maxAmount)
          AND (:categoryId IS NULL OR CATEGORY_ID = :categoryId)
          AND (:channelId IS NULL OR PAY_CHANNEL_ID = :channelId)
          AND (
              :keyword = '' OR 
              REMARK LIKE '%' || :keyword || '%' OR 
              CATEGORY_ID IN (SELECT ID FROM dict WHERE DICT_VALUE LIKE '%' || :keyword || '%')
          )
        ORDER BY BILL_MONTH DESC, PAY_DATE DESC, CREATE_TIME DESC
        LIMIT :limit OFFSET :offset
    """)
    suspend fun searchBills(
        startDate: Int?, endDate: Int?, minAmount: Int?, maxAmount: Int?,
        categoryId: Int?, channelId: Int?, keyword: String, limit: Int, offset: Int
    ): List<ConsumeBill>

    /**
     * 🔥 按需查询：只获取指定月份集合的日汇总
     */
    @Query("""
        SELECT 
            (CASE WHEN BILL_MONTH = PAY_DATE / 100 THEN PAY_DATE ELSE BILL_MONTH * 100 + 1 END) AS date, 
            COALESCE(SUM(AMOUNT), 0) AS total 
        FROM consume_bill 
        WHERE BILL_MONTH IN (:months)
        GROUP BY date
    """)
    suspend fun getDayTotalsByMonths(months: List<Int>): List<DaySum>
}