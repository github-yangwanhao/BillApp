package cn.yangwanhao.billapp.ui.profile.dict

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import cn.yangwanhao.billapp.database.BillDatabase
import cn.yangwanhao.billapp.databinding.DialogDictEditBinding
import cn.yangwanhao.billapp.entity.Dict
import cn.yangwanhao.billapp.repository.DictRepository
import kotlinx.coroutines.launch
import java.util.Date

/**
 * 字典项 新增/编辑 对话框
 * 2.2 只接新增入口；2.3 接编辑入口时无需改本文件
 */
class DictEditDialogFragment : DialogFragment() {

    companion object {
        private const val MODE_CREATE = 0
        private const val MODE_EDIT = 1

        private const val ARG_MODE = "mode"
        private const val ARG_DICT_KEY = "dictKey"
        private const val ARG_TYPE_LABEL = "typeLabel"
        private const val ARG_ID = "id"
        private const val ARG_VALUE = "value"
        private const val ARG_STATUS = "status"
        private const val ARG_SORT = "sort"
        private const val ARG_CREATE_TIME = "createTime"

        /** 新增模式 */
        fun newInstanceForCreate(dictKey: String, typeLabel: String): DictEditDialogFragment {
            return DictEditDialogFragment().apply {
                arguments = Bundle().apply {
                    putInt(ARG_MODE, MODE_CREATE)
                    putString(ARG_DICT_KEY, dictKey)
                    putString(ARG_TYPE_LABEL, typeLabel)
                }
            }
        }

        /** 编辑模式（2.3 用，2.2 先写好备用） */
        fun newInstanceForEdit(dict: Dict, typeLabel: String): DictEditDialogFragment {
            return DictEditDialogFragment().apply {
                arguments = Bundle().apply {
                    putInt(ARG_MODE, MODE_EDIT)
                    putString(ARG_DICT_KEY, dict.dictKey)
                    putString(ARG_TYPE_LABEL, typeLabel)
                    putLong(ARG_ID, dict.id)
                    putString(ARG_VALUE, dict.dictValue)
                    putString(ARG_STATUS, dict.status)
                    putInt(ARG_SORT, dict.sort)
                    putLong(ARG_CREATE_TIME, dict.createTime.time)
                }
            }
        }
    }

    /** 保存成功回调，Fragment 里用来 refresh 列表 */
    var onSaved: (() -> Unit)? = null

    private var _binding: DialogDictEditBinding? = null
    private val binding get() = _binding!!

    private val repository by lazy {
        DictRepository(BillDatabase.getDatabase(requireContext()).dictDao())
    }

    private var isSaving = false

    private val mode: Int get() = requireArguments().getInt(ARG_MODE)
    private val dictKey: String get() = requireArguments().getString(ARG_DICT_KEY) ?: ""
    private val typeLabel: String get() = requireArguments().getString(ARG_TYPE_LABEL) ?: ""

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        _binding = DialogDictEditBinding.inflate(layoutInflater)
        initViews()
        return AlertDialog.Builder(requireContext())
            .setView(binding.root)
            .create()
    }

    private fun initViews() {
        val isEdit = mode == MODE_EDIT
        binding.tvDialogTitle.text = if (isEdit) "编辑$typeLabel" else "新增$typeLabel"

        if (isEdit) {
            val args = requireArguments()
            binding.etName.setText(args.getString(ARG_VALUE))
            binding.etName.setSelection(binding.etName.text?.length ?: 0)
            val status = args.getString(ARG_STATUS) ?: "1"
            if (status == "1") binding.rbEnabled.isChecked = true else binding.rbDisabled.isChecked = true
        } else {
            binding.rbEnabled.isChecked = true
        }

        binding.btnCancel.setOnClickListener { dismiss() }
        binding.btnSave.setOnClickListener { handleSave() }
    }

    private fun handleSave() {
        if (isSaving) return
        val name = binding.etName.text?.toString()?.trim().orEmpty()
        if (name.isEmpty()) {
            binding.tilName.error = "名称不能为空"
            return
        }
        binding.tilName.error = null

        val status = if (binding.rbEnabled.isChecked) "1" else "0"
        val isEdit = mode == MODE_EDIT
        val args = requireArguments()
        val excludeId = if (isEdit) args.getLong(ARG_ID) else 0L

        isSaving = true
        binding.btnSave.isEnabled = false
        lifecycleScope.launch {
            try {
                // 重名校验
                if (repository.isNameExists(dictKey, name, excludeId)) {
                    binding.tilName.error = "该名称已存在"
                    return@launch
                }

                val now = Date()
                if (isEdit) {
                    repository.update(
                        Dict(
                            id = args.getLong(ARG_ID),
                            dictKey = dictKey,
                            dictValue = name,
                            sort = args.getInt(ARG_SORT),
                            status = status,
                            createTime = Date(args.getLong(ARG_CREATE_TIME)),
                            updateTime = now
                        )
                    )
                } else {
                    val maxSort = repository.getMaxSort(dictKey)
                    repository.insert(
                        Dict(
                            dictKey = dictKey,
                            dictValue = name,
                            sort = maxSort + 1,
                            status = status,
                            createTime = now,
                            updateTime = now
                        )
                    )
                }

                onSaved?.invoke()
                dismiss()
            } catch (e: Exception) {
                e.printStackTrace()
                _binding?.tilName?.error = "保存失败：${e.message}"
            } finally {
                isSaving = false
                _binding?.btnSave?.isEnabled = true
            }
        }
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            setLayout(
                (resources.displayMetrics.widthPixels * 0.9).toInt(),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }
}