package edu.sswu.jjanchall.data.auth

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import edu.sswu.jjanchall.data.local.AuthPreferences
import edu.sswu.jjanchall.data.local.ExpenseDbHelper
import edu.sswu.jjanchall.data.local.SettingPreferences
import edu.sswu.jjanchall.service.ReminderScheduler

/**
 * 계정 삭제(회원 탈퇴)
 * 1. 비밀번호로 다시 로그인 확인 (Firebase는 최근 로그인한 사용자만 계정을 지울 수 있어요)
 * 2. 참여 중인 챌린지의 내 참여 정보 삭제 (Firestore)
 * 3. 기기 안 데이터 삭제: 지출 기록(SQLite), 계정별 예산·카테고리·효과음·AI 리포트 기록, 리마인더
 * 4. Firebase 계정 삭제
 * 결과는 메인 스레드에서 onResult로 전달돼요.
 */
class AccountDeleter(context: Context) {

    private val appContext = context.applicationContext
    private val auth = FirebaseAuth.getInstance()

    fun delete(password: String, onResult: (AuthRepository.Result) -> Unit) {
        val user = auth.currentUser
        val email = user?.email
        if (user == null || email == null) {
            onResult(AuthRepository.Result.Failure(AuthError.UNKNOWN))
            return
        }
        val uid = user.uid

        user.reauthenticate(EmailAuthProvider.getCredential(email, password))
            .onSuccessTask {
                // 챌린지 정보 삭제에 실패해도 계정 삭제는 계속 진행 (로그로 남김)
                deleteChallengeMemberships(uid).continueWith { task ->
                    if (!task.isSuccessful) Log.w(TAG, "챌린지 참여 정보 삭제 실패", task.exception)
                }
            }
            .onSuccessTask {
                clearLocalData(uid)
                user.delete()
            }
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    AuthPreferences(appContext).clear()
                    onResult(AuthRepository.Result.Success)
                } else {
                    Log.w(TAG, "계정 삭제 실패", task.exception)
                    onResult(AuthRepository.Result.Failure(AuthRepository.toAuthError(task.exception)))
                }
            }
    }

    /** 내가 참여한 모든 챌린지의 members/{uid} 문서 삭제 */
    private fun deleteChallengeMemberships(uid: String) =
        FirebaseFirestore.getInstance()
            .collectionGroup("members")
            .whereEqualTo("uid", uid)
            .get()
            .continueWithTask { task ->
                val docs = task.result?.documents.orEmpty()
                Tasks.whenAll(docs.map { it.reference.delete() })
            }

    private fun clearLocalData(uid: String) {
        ExpenseDbHelper(appContext).use { it.deleteAllForUser(uid) }

        // 계정(uid)별로 저장한 값만 지워요 (같은 폰의 다른 계정 값은 그대로)
        listOf("jjanchall_budget", "jjanchall_categories", "jjanchall_celebration", "ai_report_cache").forEach { name ->
            val prefs = appContext.getSharedPreferences(name, Context.MODE_PRIVATE)
            val keys = prefs.all.keys.filter { it.contains(uid) }
            if (keys.isNotEmpty()) prefs.edit().apply { keys.forEach { remove(it) } }.apply()
        }

        // 매일 기록 리마인더 끄기
        SettingPreferences(appContext).dailyReminder = false
        ReminderScheduler.cancel(appContext)
    }

    private companion object {
        const val TAG = "AccountDeleter"
    }
}
