package cn.yangwanhao.billapp.common

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 金额单位转换工具
 *
 * 项目里统一用「分（Int）」存储，UI 层展示用「元（String）」。
 * 所有转换走 BigDecimal，避免 Double 的浮点精度问题
 * （例如 9.7 * 100 = 969.9999999999999，toInt() 会截断成 969）。
 */
object MoneyUtil {

    /**
     * 元字符串 → 分（Int）
     *
     * 例如：
     *   "9.7"   → 970
     *   "9.99"  → 999
     *   "0.1"   → 10
     *   "abc"   → null
     */
    fun yuanStrToFen(yuan: String): Int? {
        val trimmed = yuan.trim()
        if (trimmed.isEmpty()) return null
        return try {
            BigDecimal(trimmed)
                .multiply(BigDecimal(100))
                .setScale(0, RoundingMode.HALF_UP)
                .toInt()
        } catch (e: NumberFormatException) {
            null
        }
    }

    /**
     * 元 Double → 分（Int）
     *
     * 用于 Excel 单元格读出来的数值（POI 返回 Double）。
     * 先 toString() 再走 BigDecimal，能过滤掉大部分浮点噪声。
     */
    fun yuanDoubleToFen(yuan: Double): Int {
        return BigDecimal(yuan.toString())
            .multiply(BigDecimal(100))
            .setScale(0, RoundingMode.HALF_UP)
            .toInt()
    }

    /**
     * 分（Int）→ 元字符串（保留 2 位小数）
     *
     * 例如：970 → "9.70"
     */
    fun fenToYuanStr(fen: Int): String {
        return BigDecimal(fen)
            .divide(BigDecimal(100), 2, RoundingMode.HALF_UP)
            .toPlainString()
    }
}