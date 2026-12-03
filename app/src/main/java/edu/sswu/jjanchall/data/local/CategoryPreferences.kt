package edu.sswu.jjanchall.data.local

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import org.json.JSONArray

class CategoryPreferences(context: Context) {

    private val preferences = context.applicationContext.getSharedPreferences(
        PREF_NAME,
        Context.MODE_PRIVATE
    )

    private val storageKey: String
        get() = KEY_CATEGORIES_PREFIX +
                (FirebaseAuth.getInstance().currentUser?.uid ?: "guest")

    fun getCategories(): List<String> {
        val saved = preferences.getString(storageKey, null)
            ?: return ExpenseCategory.names

        return runCatching {
            val jsonArray = JSONArray(saved)
            val categories = (0 until jsonArray.length())
                .mapNotNull { index ->
                    jsonArray.optString(index).trim()
                        .takeIf { it.isNotEmpty() }
                }
                .distinct()

            if (ExpenseCategory.DEFAULT in categories) {
                categories
            } else {
                categories + ExpenseCategory.DEFAULT
            }
        }.getOrDefault(ExpenseCategory.names)
    }

    fun addCategory(name: String): Boolean {
        val normalizedName = name.trim()

        if (normalizedName.isEmpty() ||
            normalizedName.length > MAX_NAME_LENGTH
        ) return false

        if (normalizedName.equals(ALL_CATEGORIES_LABEL, ignoreCase = true)) {
            return false
        }

        val current = getCategories()

        if (current.any {
                it.equals(normalizedName, ignoreCase = true)
            }
        ) return false

        saveCategories(current + normalizedName)
        return true
    }

    fun removeCategory(name: String): Boolean {
        if (name == ExpenseCategory.DEFAULT) return false

        val current = getCategories()

        if (name !in current) return false

        saveCategories(current.filterNot { it == name })
        return true
    }

    private fun saveCategories(categories: List<String>) {
        preferences.edit()
            .putString(storageKey, JSONArray(categories).toString())
            .apply()
    }

    companion object {
        const val MAX_NAME_LENGTH = 10
        const val ALL_CATEGORIES_LABEL = "전체 카테고리"

        private const val PREF_NAME = "jjanchall_categories"
        private const val KEY_CATEGORIES_PREFIX = "categories_"
    }
}