package cn.yangwanhao.billapp.ui.profile.dict

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import cn.yangwanhao.billapp.common.Constant
import cn.yangwanhao.billapp.database.BillDatabase
import cn.yangwanhao.billapp.entity.Dict
import cn.yangwanhao.billapp.repository.DictRepository
import kotlinx.coroutines.launch
import cn.yangwanhao.billapp.repository.ConsumeBillRepository
import cn.yangwanhao.billapp.repository.IncomeBillRepository
import java.util.Date

/**
 * 5 种字典类型（跟 Constant 里定义保持一致）
 */
enum class DictTab(val key: String, val label: String) {
    CONSUME_CATEGORY(Constant.DICT_KEY_CONSUME_CATEGORY, "支出分类"),
    INCOME_CATEGORY(Constant.DICT_KEY_INCOME_CATEGORY, "收入分类"),
    PAY_CHANNEL(Constant.DICT_KEY_PAY_CHANNEL, "支付方式"),
    CONSUME_REMARK(Constant.DICT_KEY_CONSUME_REMARK, "支出备注"),
    INCOME_REMARK(Constant.DICT_KEY_INCOME_REMARK, "收入备注")
}

data class DictManageUiState(
    val currentTab: DictTab = DictTab.CONSUME_CATEGORY,
    val items: List<Dict> = emptyList(),
    val isLoading: Boolean = false
)

class DictManageViewModel(application: Application) : AndroidViewModel(application) {

    private val db = BillDatabase.getDatabase(application)
    private val dictRepository = DictRepository(db.dictDao())
    private val consumeBillRepository = ConsumeBillRepository(db.consumeBillDao())
    private val incomeBillRepository = IncomeBillRepository(db.incomeBillDao())

    private val _uiState = MutableLiveData(DictManageUiState())
    val uiState: LiveData<DictManageUiState> = _uiState

    init {
        loadByTab(DictTab.CONSUME_CATEGORY)
    }

    fun setTab(tab: DictTab) {
        val state = _uiState.value ?: return
        if (state.currentTab == tab) return
        _uiState.value = state.copy(currentTab = tab)
        loadByTab(tab)
    }

    fun refresh() {
        val state = _uiState.value ?: return
        loadByTab(state.currentTab)
    }

    /**
     * 🆕 切换启用/停用状态
     */
    fun toggleStatus(item: Dict) {
        viewModelScope.launch {
            try {
                val newStatus = if (item.status == "1") "0" else "1"
                dictRepository.update(
                    item.copy(status = newStatus, updateTime = Date())
                )
                loadByTab(_uiState.value?.currentTab ?: DictTab.CONSUME_CATEGORY)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    /**
     * 🆕 统计某字典项被多少条账单引用
     *  - 支出分类 → 查 consume_bill.CATEGORY_ID
     *  - 收入分类 → 查 income_bill.CATEGORY_ID
     *  - 支付方式 → 查 consume_bill.PAY_CHANNEL_ID
     *  - 备注类   → 无引用（备注是纯文本，不存 ID）
     */
    suspend fun countReference(item: Dict): Int {
        return try {
            when (item.dictKey) {
                Constant.DICT_KEY_CONSUME_CATEGORY ->
                    consumeBillRepository.countByCategoryId(item.id.toInt())
                Constant.DICT_KEY_INCOME_CATEGORY ->
                    incomeBillRepository.countByCategoryId(item.id.toInt())
                Constant.DICT_KEY_PAY_CHANNEL ->
                    consumeBillRepository.countByChannelId(item.id.toInt())
                else -> 0
            }
        } catch (e: Exception) {
            e.printStackTrace()
            0
        }
    }

    /**
     * 🆕 删除字典项（引用校验在 Fragment 层做，这里只管删）
     */
    fun deleteDict(item: Dict) {
        viewModelScope.launch {
            try {
                dictRepository.deleteById(item.id)
                loadByTab(_uiState.value?.currentTab ?: DictTab.CONSUME_CATEGORY)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    /**
     * 🆕 保存拖拽后的顺序
     * 成功：不动本地列表（已是最新顺序）
     * 失败：重新从 DB 加载，回滚到正确顺序
     */
    fun saveSortOrder(orderedItems: List<Dict>) {
        viewModelScope.launch {
            try {
                dictRepository.updateSortBatch(orderedItems)
            } catch (e: Exception) {
                e.printStackTrace()
                // 失败回滚：重新加载，把本地顺序纠正回来
                loadByTab(_uiState.value?.currentTab ?: DictTab.CONSUME_CATEGORY)
            }
        }
    }

    private fun loadByTab(tab: DictTab) {
        val state = _uiState.value ?: return
        _uiState.value = state.copy(isLoading = true)
        viewModelScope.launch {
            try {
                val list = dictRepository.getAllByKey(tab.key)
                _uiState.value = (_uiState.value ?: state).copy(
                    items = list,
                    isLoading = false
                )
            } catch (e: Exception) {
                e.printStackTrace()
                _uiState.value = (_uiState.value ?: state).copy(
                    items = emptyList(),
                    isLoading = false
                )
            }
        }
    }
}