package cn.yangwanhao.billapp.ui.search

data class SearchFilter(
    val startDate: Int? = null,   // yyyyMMdd
    val endDate: Int? = null,     // yyyyMMdd
    val minAmount: Int? = null,   // 分
    val maxAmount: Int? = null,   // 分
    val categoryId: Int? = null,  // 单选，为 null 代表全部
    val channelId: Int? = null    // 单选，为 null 代表全部
)