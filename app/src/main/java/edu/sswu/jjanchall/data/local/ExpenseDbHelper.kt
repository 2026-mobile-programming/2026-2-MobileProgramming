package edu.sswu.jjanchall.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.google.firebase.auth.FirebaseAuth

// 지출은 지금 로그인한 계정(uid) 것만 저장·조회·수정·삭제
class ExpenseDbHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    private val currentUid: String
        get() = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()

    companion object {
        private const val DATABASE_NAME = "jjanchall.db"
        // 2: uid 컬럼 추가
        private const val DATABASE_VERSION = 2

        private const val TABLE_EXPENSES = "expenses"
        private const val COL_ID = "_id"
        private const val COL_CATEGORY = "category"
        private const val COL_STORE = "store"
        private const val COL_MEMO = "memo"
        private const val COL_AMOUNT = "amount"
        private const val COL_DATE = "date"
        private const val COL_TIME = "time"
        private const val COL_UID = "uid"
    }

    // 데이터베이스와 지출 테이블 생성
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_EXPENSES (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_CATEGORY TEXT NOT NULL,
                $COL_STORE TEXT NOT NULL,
                $COL_MEMO TEXT NOT NULL,
                $COL_AMOUNT INTEGER NOT NULL,
                $COL_DATE TEXT NOT NULL,
                $COL_TIME TEXT NOT NULL DEFAULT '00:00',
                $COL_UID TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
    }

    // 이후 테이블 구조가 바뀌면 여기에 데이터베이스 마이그레이션 추가
    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE $TABLE_EXPENSES ADD COLUMN $COL_UID TEXT NOT NULL DEFAULT ''")
            // 기존 지출은 업데이트할 때 로그인한 계정 것으로
            db.execSQL(
                "UPDATE $TABLE_EXPENSES SET $COL_UID = ? WHERE $COL_UID = ''",
                arrayOf(currentUid)
            )
        }
    }

    // 지출 추가
    fun insertExpense(expense: Expense): Long {
        val values = ContentValues().apply {
            put(COL_CATEGORY, expense.category)
            put(COL_STORE, expense.store)
            put(COL_MEMO, expense.memo)
            put(COL_AMOUNT, expense.amount)
            put(COL_DATE, expense.date)
            put(COL_TIME, expense.time)
            put(COL_UID, currentUid)
        }

        return writableDatabase.insert(
            TABLE_EXPENSES,
            null,
            values
        )
    }

    // 기존 지출 수정
    fun updateExpense(expense: Expense): Int {
        val values = ContentValues().apply {
            put(COL_CATEGORY, expense.category)
            put(COL_STORE, expense.store)
            put(COL_MEMO, expense.memo)
            put(COL_AMOUNT, expense.amount)
            put(COL_DATE, expense.date)
            put(COL_TIME, expense.time)
        }

        return writableDatabase.update(
            TABLE_EXPENSES,
            values,
            "$COL_ID = ? AND $COL_UID = ?",
            arrayOf(expense.id.toString(), currentUid)
        )
    }

    // 지출 삭제
    fun deleteExpense(id: Long): Int {
        return writableDatabase.delete(
            TABLE_EXPENSES,
            "$COL_ID = ? AND $COL_UID = ?",
            arrayOf(id.toString(), currentUid)
        )
    }

    // 계정 삭제: 이 계정(uid)의 지출을 모두 삭제
    fun deleteAllForUser(uid: String): Int {
        return writableDatabase.delete(TABLE_EXPENSES, "$COL_UID = ?", arrayOf(uid))
    }

    // 해당 카테고리를 사용 중인 지출이 있는지 확인
    fun hasExpensesWithCategory(category: String): Boolean {
        val cursor = readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM $TABLE_EXPENSES WHERE $COL_CATEGORY = ? AND $COL_UID = ?",
            arrayOf(category, currentUid)
        )

        return cursor.use {
            it.moveToFirst() && it.getInt(0) > 0
        }
    }

    // 모든 지출 조회
    fun getAllExpenses(): List<Expense> {
        return readExpenses(null, null)
    }

    // 특정 월의 지출 조회: 예) "2026-10"
    fun getExpensesForMonth(yearMonth: String): List<Expense> {
        return readExpenses(
            "$COL_DATE LIKE ?",
            arrayOf("$yearMonth%")
        )
    }

    // 지출 한 건 조회 (수정 화면용)
    fun getExpenseById(id: Long): Expense? {
        return readExpenses(
            "$COL_ID = ?",
            arrayOf(id.toString())
        ).firstOrNull()
    }

    // 데이터베이스에서 지출 목록 읽기 (현재 계정 조건을 항상 붙임)
    private fun readExpenses(
        selection: String?,
        selectionArgs: Array<String>?
    ): List<Expense> {
        val result = mutableListOf<Expense>()

        val uidSelection =
            if (selection == null) "$COL_UID = ?" else "$COL_UID = ? AND ($selection)"
        val uidArgs = arrayOf(currentUid) + selectionArgs.orEmpty()

        readableDatabase.query(
            TABLE_EXPENSES,
            arrayOf(
                COL_ID,
                COL_CATEGORY,
                COL_STORE,
                COL_MEMO,
                COL_AMOUNT,
                COL_DATE,
                COL_TIME
            ),
            uidSelection,
            uidArgs,
            null,
            null,
            "$COL_DATE DESC, $COL_TIME DESC"
        ).use { cursor ->

            while (cursor.moveToNext()) {
                result.add(
                    Expense(
                        id = cursor.getLong(
                            cursor.getColumnIndexOrThrow(COL_ID)
                        ),
                        category = cursor.getString(
                            cursor.getColumnIndexOrThrow(COL_CATEGORY)
                        ),
                        store = cursor.getString(
                            cursor.getColumnIndexOrThrow(COL_STORE)
                        ),
                        memo = cursor.getString(
                            cursor.getColumnIndexOrThrow(COL_MEMO)
                        ),
                        amount = cursor.getInt(
                            cursor.getColumnIndexOrThrow(COL_AMOUNT)
                        ),
                        date = cursor.getString(
                            cursor.getColumnIndexOrThrow(COL_DATE)
                        ),
                        time = cursor.getString(
                            cursor.getColumnIndexOrThrow(COL_TIME)
                        )
                    )
                )
            }
        }

        return result
    }
}
