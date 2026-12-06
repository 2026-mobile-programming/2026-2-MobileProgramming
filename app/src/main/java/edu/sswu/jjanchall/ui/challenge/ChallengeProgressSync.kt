
package edu.sswu.jjanchall.ui.challenge

import android.content.Context
import android.util.Log
import edu.sswu.jjanchall.data.local.ExpenseDbHelper
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.time.LocalDate
import java.util.concurrent.Executors

object ChallengeProgressSync {

    // 동기화 요청을 순서대로 실행하는 단일 작업 스레드
    private val syncExecutor =
        Executors.newSingleThreadExecutor()

    fun sync(context: Context) {
        val uid = FirebaseAuth.getInstance()
            .currentUser?.uid ?: return

        val appContext = context.applicationContext

        syncExecutor.execute {

            // 동기화 대기 중 계정이 바뀌었다면 실행하지 않음
            if (FirebaseAuth.getInstance().currentUser?.uid != uid) {
                return@execute
            }

            // 1. SQLite에서 지출 날짜 조회
            val spentDates = try {
                ExpenseDbHelper(appContext).use { db ->
                    db.getAllExpenses()
                        .filter { it.amount > 0 }
                        .mapNotNull { expense ->
                            runCatching {
                                LocalDate.parse(expense.date)
                            }.getOrNull()
                        }
                        .toSet()
                }
            } catch (e: Exception) {
                Log.e(
                    "ChallengeProgressSync",
                    "지출 조회 실패",
                    e
                )
                return@execute
            }

            val firestore = FirebaseFirestore.getInstance()

            // 2. 현재 사용자가 참여한 챌린지 조회
            val members = try {
                Tasks.await(
                    firestore.collectionGroup("members")
                        .whereEqualTo("uid", uid)
                        .get()
                )
            } catch (e: Exception) {
                Log.e(
                    "ChallengeProgressSync",
                    "참여 챌린지 조회 실패",
                    e
                )
                return@execute
            }

            // 3. 각 챌린지 성공 일수 계산 및 저장
            for (member in members.documents) {

                if (FirebaseAuth.getInstance().currentUser?.uid != uid) {
                    return@execute
                }

                val challengeRef =
                    member.reference.parent.parent ?: continue

                try {
                    val challenge = Tasks.await(
                        challengeRef.get()
                    )

                    val startText =
                        challenge.getString("startDate") ?: continue

                    val endText =
                        challenge.getString("endDate") ?: continue

                    val start = ChallengeProgress.parseDate(startText)
                        ?: continue

                    val end = ChallengeProgress.parseDate(endText)
                        ?: continue

                    // 어제까지의 무지출 성공 일수 (오늘은 하루가 끝나야 인정)
                    val completedDays = ChallengeProgress.completedDays(
                        start,
                        end,
                        spentDates
                    )

                    // 바뀐 값만 모아서 저장 (예전에 참여한 사람은 닉네임도 채워 줌)
                    val updates = mutableMapOf<String, Any>()

                    if (member.getLong("completedDays") != completedDays.toLong()) {
                        updates["completedDays"] = completedDays
                    }

                    val nickname = ChallengeMemberNickname.current()
                    if (nickname != null &&
                        member.getString(ChallengeMemberNickname.FIELD) != nickname
                    ) {
                        updates[ChallengeMemberNickname.FIELD] = nickname
                    }

                    // 값이 그대로면 Firestore에 다시 쓰지 않음
                    if (updates.isEmpty()) {
                        continue
                    }

                    // 이전 업데이트 완료 후 다음 작업 진행
                    Tasks.await(member.reference.update(updates))

                } catch (e: Exception) {
                    Log.e(
                        "ChallengeProgressSync",
                        "챌린지 진행률 동기화 실패",
                        e
                    )
                }
            }
        }
    }
}
