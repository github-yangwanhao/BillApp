package cn.yangwanhao.billapp.utils

import cn.yangwanhao.billapp.R

object CategoryIconHelper {

    // ============ 内部匹配器（null 表示无内置图标） ============

    private fun matchBillListIcon(categoryName: String): Pair<Int, Int>? {
        return when {
            categoryName.contains("餐饮") || categoryName.contains("美食") ->
                Pair(R.drawable.ic_bill_list_category_food, 0xFFFF922B.toInt())
            categoryName.contains("交通") || categoryName.contains("出行") ->
                Pair(R.drawable.ic_bill_list_category_transport, 0xFF4DABF7.toInt())
            categoryName.contains("住房") || categoryName.contains("物业") ->
                Pair(R.drawable.ic_bill_list_category_house, 0xFF51CF66.toInt())
            categoryName.contains("生活") || categoryName.contains("日用") ->
                Pair(R.drawable.ic_bill_list_category_daily_goods, 0xFF51CF66.toInt())
            categoryName.contains("休闲") || categoryName.contains("娱乐") ->
                Pair(R.drawable.ic_bill_list_home_category_funny, 0xFFF06595.toInt())
            categoryName.contains("医疗") || categoryName.contains("保健") ->
                Pair(R.drawable.ic_bill_list_category_medical, 0xFFFF6B6B.toInt())
            categoryName.contains("图书") || categoryName.contains("教育") ->
                Pair(R.drawable.ic_bill_list_category_education, 0xFFFFD93D.toInt())
            categoryName.contains("充值") || categoryName.contains("缴费") ->
                Pair(R.drawable.ic_bill_list_category_recharge, 0xFF20C997.toInt())
            categoryName.contains("电子") || categoryName.contains("通讯") ->
                Pair(R.drawable.ic_bill_list_category_phone, 0xFF20C997.toInt())
            categoryName.contains("服饰") || categoryName.contains("美容") ->
                Pair(R.drawable.ic_bill_list_category_fashion_beauty, 0xFFCC5DE8.toInt())
            categoryName.contains("人情") || categoryName.contains("礼金") ->
                Pair(R.drawable.ic_bill_list_category_gift, 0xFFFF922B.toInt())
            categoryName.contains("酒店") || categoryName.contains("旅行") ->
                Pair(R.drawable.ic_bill_list_category_travel, 0xFF20C997.toInt())
            else -> null
        }
    }

    private fun matchIncomeIcon(categoryName: String): Pair<Int, Int>? {
        return when {
            categoryName.contains("工资") || categoryName.contains("薪资") ->
                Pair(R.drawable.ic_income_salary, 0xFF2B8A3E.toInt())
            categoryName.contains("奖金") || categoryName.contains("提成") ->
                Pair(R.drawable.ic_income_bonus, 0xFFFCC419.toInt())
            categoryName.contains("补贴") || categoryName.contains("津贴") ||
                    categoryName.contains("补助") ->
                Pair(R.drawable.ic_income_subsidy, 0xFFFF922B.toInt())
            categoryName.contains("红包") || categoryName.contains("礼金") ->
                Pair(R.drawable.ic_income_gift, 0xFFFA5252.toInt())
            categoryName.contains("理财") || categoryName.contains("投资") ||
                    categoryName.contains("基金") ->
                Pair(R.drawable.ic_income_finance, 0xFF4DABF7.toInt())
            categoryName.contains("兼职") || categoryName.contains("副业") ->
                Pair(R.drawable.ic_income_parttime, 0xFF20C997.toInt())
            else -> null
        }
    }

    private fun matchChannelIcon(channelName: String): Pair<Int, Int>? {
        return when {
            channelName.contains("支付宝") ->
                Pair(R.drawable.ic_channel_alipay, 0xFF1677FF.toInt())
            channelName.contains("微信") ->
                Pair(R.drawable.ic_channel_wechat, 0xFF07C160.toInt())
            channelName.contains("信用卡") ->
                Pair(R.drawable.ic_channel_credit, 0xFF845EF7.toInt())
            channelName.contains("银行卡") ->
                Pair(R.drawable.ic_channel_bank, 0xFF4DABF7.toInt())
            channelName.contains("现金") ->
                Pair(R.drawable.ic_channel_cash, 0xFF51CF66.toInt())
            else -> null
        }
    }

    // ============ 🆕 对外：是否内置图标 ============

    /** 支出分类是否有内置图标（false 时应显示首字色块） */
    fun hasBuiltinBillListIcon(categoryName: String): Boolean =
        matchBillListIcon(categoryName) != null

    /** 收入分类是否有内置图标 */
    fun hasBuiltinIncomeIcon(categoryName: String): Boolean =
        matchIncomeIcon(categoryName) != null

    /** 支付方式是否有内置图标 */
    fun hasBuiltinChannelIcon(channelName: String): Boolean =
        matchChannelIcon(channelName) != null

    // ============ 对外：取图标（原签名保留，向后兼容） ============

    fun getBillListIcon(categoryName: String): Pair<Int, Int> =
        matchBillListIcon(categoryName)
            ?: Pair(R.drawable.ic_bill_list_category_other, 0xFF868E96.toInt())

    fun getIncomeIcon(categoryName: String): Pair<Int, Int> =
        matchIncomeIcon(categoryName)
            ?: Pair(R.drawable.ic_income_other, 0xFF868E96.toInt())

    fun getChannelIcon(channelName: String): Pair<Int, Int> =
        matchChannelIcon(channelName)
            ?: Pair(R.drawable.ic_channel_other, 0xFF868E96.toInt())
}