package cn.yangwanhao.billapp.utils

/**
 * 首字头像工具：提供稳定色池 + 取首字
 * 用于「无内置图标的分类/渠道」的兜底展示
 */
object AvatarHelper {

    private val COLOR_POOL = listOf(
        0xFFFA5252.toInt(), // 红
        0xFFFD7E14.toInt(), // 橙
        0xFFFAB005.toInt(), // 黄
        0xFF40C057.toInt(), // 绿
        0xFF15AABF.toInt(), // 青
        0xFF228BE6.toInt(), // 蓝
        0xFF7048E8.toInt(), // 紫
        0xFFE64980.toInt(), // 粉
        0xFF00CEC9.toInt(), // 青绿
        0xFF868E96.toInt()  // 灰
    )

    /**
     * 根据文本生成稳定颜色：同一文本永远同色
     * 原理：取 hashCode 绝对值对色池取模
     */
    fun colorFor(text: String): Int {
        if (text.isEmpty()) return COLOR_POOL.last()
        val idx = (text.hashCode() and 0x7FFFFFFF) % COLOR_POOL.size
        return COLOR_POOL[idx]
    }

    /** 取首字符，空文本返回 "?" */
    fun firstCharOf(text: String): String {
        return text.firstOrNull()?.toString() ?: "?"
    }
}