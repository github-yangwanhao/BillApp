package cn.yangwanhao.billapp.repository

import cn.yangwanhao.billapp.dao.DictDao
import cn.yangwanhao.billapp.entity.Dict

class DictRepository(
    private val dictDao: DictDao
) {

    /** 获取所有启用的数据字典 */
    suspend fun getAllDictValue(dictKey: String): List<Dict> {
        return dictDao.getByKey(dictKey)
    }

    /**
     * 🔥 管理页用：获取某类型的全部字典项（含已停用），按 SORT 升序
     */
    suspend fun getAllByKey(dictKey: String): List<Dict> {
        return dictDao.getByKeyAll(dictKey)
    }

    /**
     * 根据字典值查询字典条目
     * @param dictKey 字典类型
     * @param dictValue 字典值
     * @return 匹配的 Dict，找不到返回 null
     */
    suspend fun getByValue(dictKey: String, dictValue: String): Dict? {
        return dictDao.getByValue(dictKey, dictValue)
    }

    /** 根据分类ID获取分类名称 */
    suspend fun getCategoryName(categoryId: Int): String {
        return dictDao.getById(categoryId.toLong())?.dictValue ?: "未知分类"
    }

    /** 根据支付渠道ID获取渠道名称 */
    suspend fun getChannelName(channelId: Int): String {
        return dictDao.getById(channelId.toLong())?.dictValue ?: "未知渠道"
    }

    // ==================== 🆕 字典管理：增删改 ====================

    /** 新增字典项 */
    suspend fun insert(dict: Dict): Long = dictDao.insert(dict)

    /** 更新字典项 */
    suspend fun update(dict: Dict) = dictDao.update(dict)

    /** 按 ID 删除 */
    suspend fun deleteById(id: Long) = dictDao.deleteById(id)

    /**
     * 判断同类型下名称是否已存在
     * @param excludeId 编辑时传自己的 ID（不跟自己比），新增时传 0
     */
    suspend fun isNameExists(
        dictKey: String,
        dictValue: String,
        excludeId: Long = 0L
    ): Boolean = dictDao.countByKeyAndValue(dictKey, dictValue, excludeId) > 0

    /** 取该类型当前最大 SORT（新增时用） */
    suspend fun getMaxSort(dictKey: String): Int = dictDao.getMaxSort(dictKey)

    /**
     * 🆕 批量保存排序（拖拽结束后调用）
     * 把传入的列表按顺序重新编号 sort = 1, 2, 3...
     * 一个 DAO 调用搞定，Room 会包在一个事务里
     */
    suspend fun updateSortBatch(orderedItems: List<Dict>) {
        if (orderedItems.isEmpty()) return
        val now = java.util.Date()
        val renumbered = orderedItems.mapIndexed { idx, item ->
            item.copy(sort = idx + 1, updateTime = now)
        }
        dictDao.updateAll(renumbered)
    }
}