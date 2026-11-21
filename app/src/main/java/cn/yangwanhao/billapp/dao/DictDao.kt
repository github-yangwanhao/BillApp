package cn.yangwanhao.billapp.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import cn.yangwanhao.billapp.entity.Dict

@Dao
interface DictDao {

    /** 批量插入（初始化预填数据用） */
    @Insert
    fun insertAll(dicts: List<Dict>)

    /** 按字典类型Key查询，只返回启用状态的，按排序序号排列 */
    @Query("SELECT * FROM dict WHERE DICT_KEY = :dictKey AND STATUS = '1' ORDER BY SORT")
    fun getByKey(dictKey: String): List<Dict>

    /**
     * 🔥 管理页用：按类型查全部（含已停用），按 SORT 升序
     */
    @Query("SELECT * FROM dict WHERE DICT_KEY = :dictKey ORDER BY SORT, ID")
    suspend fun getByKeyAll(dictKey: String): List<Dict>

    /** 根据ID查询单条 */
    @Query("SELECT * FROM dict WHERE ID = :id")
    fun getById(id: Long): Dict?

    @Query("SELECT * FROM dict WHERE DICT_KEY = :dictKey AND DICT_VALUE = :dictValue AND STATUS = '1' LIMIT 1")
    suspend fun getByValue(dictKey: String, dictValue: String): Dict?

    // ==================== 🆕 字典管理：增删改 ====================

    /** 新增一条 */
    @Insert
    suspend fun insert(dict: Dict): Long

    /** 更新一条（按主键覆盖） */
    @Update
    suspend fun update(dict: Dict)

    /** 按 ID 删除 */
    @Query("DELETE FROM dict WHERE ID = :id")
    suspend fun deleteById(id: Long)

    /**
     * 重名校验：同类型下，名称是否已存在（排除自身 ID，编辑时传自己的 ID）
     * 返回 > 0 表示重名
     */
    @Query("""
        SELECT COUNT(*) FROM dict
        WHERE DICT_KEY = :dictKey AND DICT_VALUE = :dictValue AND ID != :excludeId
    """)
    suspend fun countByKeyAndValue(dictKey: String, dictValue: String, excludeId: Long): Int

    /** 取某类型下当前最大 SORT，新增时排到最后 */
    @Query("SELECT COALESCE(MAX(SORT), 0) FROM dict WHERE DICT_KEY = :dictKey")
    suspend fun getMaxSort(dictKey: String): Int

    /**
     * 🆕 批量更新（拖拽排序后回写 SORT 用）
     * Room 原生支持传 List，按 ID 逐条覆盖
     */
    @Update
    suspend fun updateAll(dicts: List<Dict>)
}