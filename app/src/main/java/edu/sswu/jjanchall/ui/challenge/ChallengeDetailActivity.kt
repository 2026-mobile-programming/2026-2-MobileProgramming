package edu.sswu.jjanchall.ui.challenge

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import edu.sswu.jjanchall.R
import edu.sswu.jjanchall.databinding.ActivityChallengeDetailBinding
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.GridLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import java.util.Calendar
import androidx.recyclerview.widget.LinearLayoutManager
import android.util.Log
import android.widget.Toast
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Locale
import com.google.firebase.auth.FirebaseAuth
import edu.sswu.jjanchall.data.local.ExpenseDbHelper
import edu.sswu.jjanchall.data.local.CelebrationPreferences
import edu.sswu.jjanchall.util.SoundEffectPlayer

class ChallengeDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChallengeDetailBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityChallengeDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 무지출·챌린지 성공 효과음 미리 불러오기
        SoundEffectPlayer.preload(this)

        // 상단 제목
        // 선택한 챌린지 이름 가져오기
        val challengeTitle = intent.getStringExtra("challenge_title")
            ?: getString(R.string.challenge_detail_title)

        // 상단 제목에 표시
        binding.appBar.tvAppBarTitle.text = challengeTitle


        // 뒤로가기 버튼
        binding.appBar.btnBack.setOnClickListener {
            finish()
        }
        // 선택한 챌린지의 실제 데이터 불러오기
        loadChallengeDetail()

        //

            // 참여자 순위 RecyclerView 설정
            binding.rvChallengeRanking.layoutManager =
            LinearLayoutManager(this)

    }

    private fun setupCalendar(
        year: Int,
        month: Int,
        startDate: String,
        endDate: String
    ) {
        val grid = binding.gridNoSpendCalendar
        grid.removeAllViews()

        // 현재 달의 실제 지출 내역 조회
        val yearMonth = String.format(
            Locale.US,
            "%04d-%02d",
            year,
            month
        )

        val spentDays = ExpenseDbHelper(this).use { db ->
            db.getExpensesForMonth(yearMonth)
                .filter { it.amount > 0 }
                .mapNotNull { expense ->
                    expense.date
                        .takeIf {
                            it.matches(Regex("""\d{4}-\d{2}-\d{2}"""))
                        }
                        ?.substring(8)
                        ?.toIntOrNull()
                }
                .toSet()
        }

        val today = Calendar.getInstance()

        val todayDay = if (
            year == today.get(Calendar.YEAR) &&
            month == today.get(Calendar.MONTH) + 1
        ) {
            today.get(Calendar.DAY_OF_MONTH)
        } else {
            null
        }

        val calendar = Calendar.getInstance().apply {
            set(year, month - 1, 1)
        }

        val firstDayOfWeek = calendar.get(Calendar.DAY_OF_WEEK) - 1
        val lastDay = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)


        val todayDate = String.format(
            Locale.US,
            "%04d-%02d-%02d",
            today.get(Calendar.YEAR),
            today.get(Calendar.MONTH) + 1,
            today.get(Calendar.DAY_OF_MONTH)
        )

        // 지출이 없고 챌린지 기간에 포함된 지난 날짜만 무지출 성공
        // (오늘은 하루가 끝나야 성공으로 인정)
        val noSpendDays = (1..lastDay)
            .filter { day ->

                val date = String.format(
                    Locale.US,
                    "%04d-%02d-%02d",
                    year,
                    month,
                    day
                )

                date >= startDate &&
                        date <= endDate &&
                        date < todayDate &&
                        day !in spentDays
            }
            .toSet()


        val weekdays = listOf("일", "월", "화", "수", "목", "금", "토")

        // dp 단위를 실제 화면 픽셀로 변환
        fun dp(value: Int): Int =
            (value * resources.displayMetrics.density + 0.5f).toInt()

        // 달력 칸 하나 만들기
        fun addCell(text: String, day: Int? = null) {

            val position = grid.childCount
            val row = position / 7
            val column = position % 7

            val cell = TextView(this).apply {
                this.text = text
                textSize = if (day == null) 12f else 14f
                gravity = Gravity.CENTER
                includeFontPadding = false

                setTextColor(
                    ContextCompat.getColor(
                        this@ChallengeDetailActivity,
                        R.color.text_primary
                    )
                )

                if (day != null) {
                    val backgroundShape = GradientDrawable().apply {
                        cornerRadius = dp(8).toFloat()


                        when {
                            // 지출이 있는 날: 회색 배경
                            day in spentDays -> {
                                setColor(
                                    ContextCompat.getColor(
                                        this@ChallengeDetailActivity,
                                        R.color.border_default
                                    )
                                )
                            }

                            // 무지출 성공한 날: 초록색 배경
                            day in noSpendDays -> {
                                setColor(
                                    ContextCompat.getColor(
                                        this@ChallengeDetailActivity,
                                        R.color.bg_brand
                                    )
                                )
                            }

                            // 그 외 날짜: 흰색 배경
                            else -> {
                                setColor(
                                    ContextCompat.getColor(
                                        this@ChallengeDetailActivity,
                                        R.color.bg_default
                                    )
                                )

                                setStroke(
                                    dp(1),
                                    ContextCompat.getColor(
                                        this@ChallengeDetailActivity,
                                        R.color.border_default
                                    ),
                                    dp(3).toFloat(),
                                    dp(3).toFloat()
                                )
                            }
                        }

                        // 오늘 날짜라면 배경색과 무관하게 초록색 테두리
                        if (day == todayDay) {
                            setStroke(
                                dp(2),
                                ContextCompat.getColor(
                                    this@ChallengeDetailActivity,
                                    R.color.border_brand
                                )
                            )
                        }

                    }

                    background = backgroundShape

                    if (day in noSpendDays) {
                        setTextColor(
                            ContextCompat.getColor(
                                this@ChallengeDetailActivity,
                                R.color.text_on_brand
                            )
                        )
                    }
                }
            }

            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = dp(36)
                rowSpec = GridLayout.spec(row)
                columnSpec = GridLayout.spec(
                    column, 1, GridLayout.FILL, 1f
                )
                setMargins(dp(2), dp(2), dp(2), dp(2))
            }

            grid.addView(cell, params)
        }

        // 1. 요일 표시
        weekdays.forEach { addCell(it) }

        // 2. 1일 이전 빈칸
        repeat(firstDayOfWeek) {
            addCell("")
        }

        // 3. 실제 날짜 표시
        for (day in 1..lastDay) {
            addCell(day.toString(), day)
        }
    }

    private fun loadChallengeDetail() {

        // 이전 화면에서 전달받은 챌린지 ID
        val challengeId = intent.getStringExtra("challenge_id")

        if (challengeId.isNullOrBlank()) {
            Toast.makeText(
                this,
                "챌린지 정보를 찾을 수 없어요",
                Toast.LENGTH_SHORT
            ).show()
            finish()
            return
        }

        // Firestore에서 해당 챌린지 조회
        FirebaseFirestore.getInstance()
            .collection("challenges")
            .document(challengeId)
            .get()
            .addOnSuccessListener { document ->

                if (!document.exists()) {
                    Toast.makeText(
                        this,
                        "존재하지 않는 챌린지예요",
                        Toast.LENGTH_SHORT
                    ).show()
                    finish()
                    return@addOnSuccessListener
                }
                // 선택한 챌린지의 실제 참여자 순위 조회
                loadChallengeRanking(challengeId)

                // 실제 데이터 가져오기
                val title = document.getString("title").orEmpty()
                val startDate = document.getString("startDate").orEmpty()
                val endDate = document.getString("endDate").orEmpty()
                val inviteCode = document.getString("inviteCode").orEmpty()
                val targetDays = document.getLong("targetDays")
                    ?.toInt() ?: 0

                // 상단 챌린지 제목
                binding.appBar.tvAppBarTitle.text = title

                // 초대 코드
                binding.tvDetailInviteCode.text = getString(
                    R.string.challenge_detail_invite_format,
                    inviteCode
                )

                // 무지출 목표 표시
                // 실제 무지출 기록은 아직 연결 전이므로 0일
                binding.tvCalendarProgress.text = getString(
                    R.string.challenge_calendar_progress_format,
                    0,
                    targetDays
                )

                // 기간과 달력 월 설정
                if (startDate.length == 10 && endDate.length == 10) {

                    val startText = startDate.replace('-', '.')
                    val endText = endDate.substring(5).replace('-', '.')

                    binding.tvDetailPeriod.text = getString(
                        R.string.challenge_detail_period_format,
                        startText,
                        endText,
                        calculateDetailDday(endDate)
                    )

                    // 챌린지 시작일의 연도와 월로 달력 생성
                    val parts = startDate.split("-")
                    val year = parts[0].toIntOrNull()
                    val month = parts[1].toIntOrNull()

                    if (year != null && month != null &&
                        month in 1..12) {
                        setupCalendar(year, month, startDate, endDate)

                        syncMyCompletedDays(
                            challengeId,
                            startDate,
                            endDate,
                            targetDays
                        )

                    }
                }
            }
            .addOnFailureListener { exception ->

                Log.e(
                    "ChallengeDetail",
                    "챌린지 상세 조회 실패",
                    exception
                )

                Toast.makeText(
                    this,
                    "챌린지 정보를 불러오지 못했어요",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    private fun calculateDetailDday(endDate: String): String {

        return try {
            val format = SimpleDateFormat(
                "yyyy-MM-dd",
                Locale.KOREA
            ).apply {
                isLenient = false
            }

            val end = format.parse(endDate) ?: return ""

            val today = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            val days = (
                    (end.time - today.timeInMillis) / 86_400_000L
                    ).toInt()

            when {
                days > 0 -> "D-$days"
                days == 0 -> "D-Day"
                else -> "D+${-days}"
            }

        } catch (e: Exception) {
            ""
        }
    }

    private fun loadChallengeRanking(challengeId: String) {

        val currentUid =
            FirebaseAuth.getInstance().currentUser?.uid

        FirebaseFirestore.getInstance()
            .collection("challenges")
            .document(challengeId)
            .collection("members")
            .get()
            .addOnSuccessListener { snapshot ->

                if (isFinishing || isDestroyed) {
                    return@addOnSuccessListener
                }

                // 무지출 성공 일수 내림차순 정렬
                val sortedMembers = snapshot.documents
                    .sortedByDescending { document ->
                        document.getLong("completedDays") ?: 0L
                    }

                // Firestore 문서를 순위 UI 데이터로 변환
                val ranking = sortedMembers.mapIndexed {
                        index, member ->

                    val isMe = member.id == currentUid

                    ChallengeRankingUiModel(
                        rank = index + 1,
                        // 나는 "나", 다른 사람은 닉네임
                        // (닉네임이 아직 저장되지 않은 참여자는 "참여자 N")
                        name = if (isMe) {
                            getString(R.string.challenge_ranking_me)
                        } else {
                            member.getString(ChallengeMemberNickname.FIELD)
                                ?.takeIf { it.isNotBlank() }
                                ?: getString(
                                    R.string.challenge_ranking_member_format,
                                    index + 1
                                )
                        },
                        days = (
                                member.getLong("completedDays") ?: 0L
                                ).toInt().coerceAtLeast(0),
                        isMe = isMe
                    )
                }

                // 실제 참여자 순위 표시
                binding.rvChallengeRanking.adapter =
                    ChallengeRankingAdapter(ranking)
            }
            .addOnFailureListener { exception ->

                Log.e(
                    "ChallengeDetail",
                    "참여자 순위 조회 실패",
                    exception
                )

                if (!isFinishing && !isDestroyed) {
                    Toast.makeText(
                        this,
                        R.string.challenge_ranking_load_error,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
    }

    private fun calculateCompletedDays(
        startDate: String,
        endDate: String
    ): Int {
        val start = ChallengeProgress.parseDate(startDate) ?: return 0
        val end = ChallengeProgress.parseDate(endDate) ?: return 0

        // 실제 지출이 발생한 날짜 목록
        val spentDates = ExpenseDbHelper(this).use { db ->
            db.getAllExpenses()
                .filter { it.amount > 0 }
                .mapNotNull { ChallengeProgress.parseDate(it.date) }
                .toSet()
        }

        // 어제까지의 무지출 성공 일수 (오늘은 하루가 끝나야 인정)
        return ChallengeProgress.completedDays(start, end, spentDates)
    }

    private fun syncMyCompletedDays(
        challengeId: String,
        startDate: String,
        endDate: String,
        targetDays: Int
    ) {
        val uid = FirebaseAuth.getInstance()
            .currentUser?.uid ?: return

        // SQLite 지출 기록을 바탕으로 성공 일수 계산
        val completedDays = calculateCompletedDays(
            startDate,
            endDate
        )

        // 성공 일수와 닉네임(다른 참여자 순위에 표시)을 함께 저장
        val updates = mutableMapOf<String, Any>(
            "completedDays" to completedDays
        )
        ChallengeMemberNickname.current()?.let {
            updates[ChallengeMemberNickname.FIELD] = it
        }

        // Firestore의 내 참여자 정보 업데이트
        FirebaseFirestore.getInstance()
            .collection("challenges")
            .document(challengeId)
            .collection("members")
            .document(uid)
            .update(updates)
            .addOnSuccessListener {

                if (isFinishing || isDestroyed) {
                    return@addOnSuccessListener
                }

                // 화면의 실제 진행률 표시
                binding.tvCalendarProgress.text =
                    "$completedDays / ${targetDays}일"

                // 무지출 달성·챌린지 성공 효과음
                playCelebrationIfNeeded(
                    challengeId,
                    completedDays,
                    targetDays,
                    endDate
                )

                // 최신 데이터로 참여자 순위 다시 조회
                loadChallengeRanking(challengeId)
            }
            .addOnFailureListener { exception ->
                Log.e(
                    "ChallengeDetailActivity",
                    "무지출 성공 일수 동기화 실패",
                    exception
                )
            }
    }
    /**
     * - 끝난 성공 챌린지: 열 때마다 '챌린지 성공' 효과음
     * - 진행 중 목표 첫 달성: '챌린지 성공' 효과음 한 번
     * - 진행 중 무지출 일수 증가: '무지출 달성' 효과음
     */
    private fun playCelebrationIfNeeded(
        challengeId: String,
        completedDays: Int,
        targetDays: Int,
        endDate: String
    ) {
        val prefs = CelebrationPreferences(this)
        val lastDays = prefs.lastCelebratedDays(challengeId)
        val isGoalReached = ChallengeProgress.isSuccess(completedDays, targetDays)
        val isFinished = ChallengeProgress.isFinished(endDate)

        when {
            // 끝난 성공 챌린지는 열 때마다 축하
            isFinished && isGoalReached -> {
                SoundEffectPlayer.play(
                    this,
                    SoundEffectPlayer.Effect.CHALLENGE_SUCCESS
                )
            }

            // 진행 중 목표 첫 달성
            !isFinished && isGoalReached &&
                    !prefs.isSuccessCelebrated(challengeId) -> {
                SoundEffectPlayer.play(
                    this,
                    SoundEffectPlayer.Effect.CHALLENGE_SUCCESS
                )
                prefs.setSuccessCelebrated(challengeId, true)
            }

            // 진행 중 무지출 일수 증가
            !isFinished && completedDays > lastDays -> {
                SoundEffectPlayer.play(
                    this,
                    SoundEffectPlayer.Effect.NO_SPEND
                )
            }
        }

        // 지출이 추가돼 목표 아래로 내려가면 다시 달성했을 때 효과음을 들려줌
        if (!isGoalReached) {
            prefs.setSuccessCelebrated(challengeId, false)
        }

        prefs.setLastCelebratedDays(challengeId, completedDays)
    }

}
