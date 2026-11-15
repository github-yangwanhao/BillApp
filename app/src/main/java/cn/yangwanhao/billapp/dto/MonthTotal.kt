package cn.yangwanhao.billapp.dto

/**
 * 月度汇总（用于首页月卡片的合计金额）
 * month: yyyyMM 格式整数
 * totalAmount: 当月所有账单金额之和（单位：分）
 */
data class MonthTotal(
    val month: Int,
    val totalAmount: Int
)