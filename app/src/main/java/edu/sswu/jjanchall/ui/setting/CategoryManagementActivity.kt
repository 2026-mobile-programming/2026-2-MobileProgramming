package edu.sswu.jjanchall.ui.setting

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.InputFilter
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import edu.sswu.jjanchall.R
import edu.sswu.jjanchall.data.local.CategoryPreferences
import edu.sswu.jjanchall.data.local.ExpenseCategory
import edu.sswu.jjanchall.data.local.ExpenseDbHelper
import edu.sswu.jjanchall.databinding.ActivityCategoryManagementBinding
import edu.sswu.jjanchall.util.applySystemBarsPadding
import edu.sswu.jjanchall.util.enableLightEdgeToEdge
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class CategoryManagementActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCategoryManagementBinding
    private lateinit var categoryPreferences: CategoryPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableLightEdgeToEdge()

        binding = ActivityCategoryManagementBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()

        categoryPreferences = CategoryPreferences(this)

        binding.appBar.tvAppBarTitle.text = "카테고리 관리"
        binding.appBar.btnBack.setOnClickListener { finish() }
        binding.btnAddCategory.setOnClickListener { showAddDialog() }

        renderCategories()
    }

    private fun renderCategories() {
        binding.layoutCategories.removeAllViews()

        categoryPreferences.getCategories().forEach { category ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(8), dp(8), dp(8))
                setBackgroundResource(R.drawable.bg_card_outline)
            }

            val nameView = TextView(this).apply {
                text = category
                setTextAppearance(R.style.TextAppearance_JjanChall_Body)
                setTextColor(
                    ContextCompat.getColor(
                        this@CategoryManagementActivity,
                        R.color.text_primary
                    )
                )
            }

            row.addView(
                nameView,
                LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                )
            )

            val actionView = TextView(this).apply {
                gravity = Gravity.CENTER
                minWidth = dp(56)
                minHeight = dp(48)
                setPadding(dp(8), 0, dp(8), 0)
                setTextAppearance(R.style.TextAppearance_JjanChall_Label)

                if (category == ExpenseCategory.DEFAULT) {
                    text = "기본"
                    setTextColor(
                        ContextCompat.getColor(
                            this@CategoryManagementActivity,
                            R.color.text_secondary
                        )
                    )
                    isEnabled = false
                } else {
                    text = "삭제"
                    setTextColor(
                        ContextCompat.getColor(
                            this@CategoryManagementActivity,
                            R.color.text_danger
                        )
                    )
                    setOnClickListener {
                        showDeleteDialog(category)
                    }
                }
            }

            row.addView(actionView)

            val rowParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(8)
            }

            binding.layoutCategories.addView(row, rowParams)
        }
    }

    private fun showAddDialog() {
        val input = EditText(this).apply {
            hint = "카테고리 이름"
            filters = arrayOf(
                InputFilter.LengthFilter(
                    CategoryPreferences.MAX_NAME_LENGTH
                )
            )
            setSingleLine(true)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("카테고리 추가")
            .setMessage("새 카테고리 이름을 입력해 주세요. (최대 10자)")
            .setView(input)
            .setNegativeButton("취소", null)
            .setPositiveButton("추가", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(
                androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE
            ).setOnClickListener {

                val name = input.text.toString().trim()

                when {
                    name.isEmpty() -> {
                        Toast.makeText(
                            this,
                            "카테고리 이름을 입력해 주세요.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    !categoryPreferences.addCategory(name) -> {
                        Toast.makeText(
                            this,
                            "이미 있거나 사용할 수 없는 카테고리 이름이에요.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    else -> {
                        renderCategories()
                        Toast.makeText(
                            this,
                            "카테고리를 추가했어요.",
                            Toast.LENGTH_SHORT
                        ).show()
                        dialog.dismiss()
                    }
                }
            }
        }

        dialog.show()
    }

    private fun showDeleteDialog(category: String) {
        MaterialAlertDialogBuilder(this)
            .setTitle("카테고리 삭제")
            .setMessage(
                "'$category' 카테고리를 삭제할까요? " +
                        "기존 지출에 사용 중이면 삭제할 수 없어요."
            )
            .setNegativeButton("취소", null)
            .setPositiveButton("삭제") { _, _ ->
                deleteCategory(category)
            }
            .show()
    }

    private fun deleteCategory(category: String) {
        Thread {
            val usageCheck = runCatching {
                ExpenseDbHelper(applicationContext).use { db ->
                    db.hasExpensesWithCategory(category)
                }
            }

            runOnUiThread {
                if (isFinishing || isDestroyed) {
                    return@runOnUiThread
                }

                when {
                    usageCheck.isFailure -> {
                        Toast.makeText(
                            this,
                            "지출 내역을 확인하지 못해 삭제할 수 없어요.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    usageCheck.getOrDefault(true) -> {
                        Toast.makeText(
                            this,
                            "이 카테고리를 사용 중인 지출이 있어 삭제할 수 없어요.",
                            Toast.LENGTH_LONG
                        ).show()
                    }

                    categoryPreferences.removeCategory(category) -> {
                        renderCategories()
                        Toast.makeText(
                            this,
                            "카테고리를 삭제했어요.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    else -> {
                        Toast.makeText(
                            this,
                            "카테고리를 삭제하지 못했어요.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }.start()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        fun newIntent(context: Context) =
            Intent(context, CategoryManagementActivity::class.java)
    }
}