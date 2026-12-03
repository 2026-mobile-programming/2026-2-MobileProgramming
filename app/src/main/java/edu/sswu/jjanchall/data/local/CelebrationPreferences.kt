package edu.sswu.jjanchall.data.local

import android.content.Context
import androidx.core.content.edit
import com.google.firebase.auth.FirebaseAuth

/**
 * 챌린지별로 효과음을 이미 들려줬는지 계정(uid)별로 저장해요.
 * 화면에 다시 들어올 때마다 같은 효과음이 반복되지 않게 하려는 용도예요.
 */
class CelebrationPreferences(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    private val uid: String
        get() = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()

    /** 마지막으로 효과음을 들려준 시점의 무지출 성공 일수 */
    fun lastCelebratedDays(challengeId: String): Int =
        prefs.getInt(key(KEY_DAYS, challengeId), 0)

    fun setLastCelebratedDays(challengeId: String, days: Int) =
        prefs.edit { putInt(key(KEY_DAYS, challengeId), days) }

    /** 챌린지 목표 달성 효과음을 이미 들려줬는지 */
    fun isSuccessCelebrated(challengeId: String): Boolean =
        prefs.getBoolean(key(KEY_SUCCESS, challengeId), false)

    fun setSuccessCelebrated(challengeId: String, celebrated: Boolean) =
        prefs.edit { putBoolean(key(KEY_SUCCESS, challengeId), celebrated) }

    private fun key(name: String, challengeId: String) =
        "${name}_${uid}_$challengeId"

    companion object {
        private const val PREF_NAME = "jjanchall_celebration"
        private const val KEY_DAYS = "last_celebrated_days"
        private const val KEY_SUCCESS = "success_celebrated"
    }
}
