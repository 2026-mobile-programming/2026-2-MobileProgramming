package edu.sswu.jjanchall.ui.challenge

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import edu.sswu.jjanchall.R
import edu.sswu.jjanchall.databinding.ActivityCreateChallengeBinding
import android.app.DatePickerDialog
import android.widget.TextView
import java.util.Calendar
import java.util.Locale
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.TimeZone

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import java.security.SecureRandom

/**
 * CHALLENGE-02 챌린지 만들기 화면
 * - EXTRA_CHALLENGE_ID와 함께 열면 기존 챌린지 수정 모드 (만든 사람만)
 */
class CreateChallengeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCreateChallengeBinding

    private var selectedStartDate: String? = null
    private var selectedEndDate: String? = null

    private var targetDays = 10

    // 챌린지 생성에 성공하면 저장되는 초대 코드 (공유하기에 사용)
    private var createdInviteCode: String? = null

    // 수정 모드: 수정할 챌린지 ID (null이면 새로 만들기)
    private var editChallengeId: String? = null

    // 수정 모드: 이미 시작한 챌린지라 시작일을 바꿀 수 없는지
    private var startDateLocked = false


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // XML 레이아웃 연결
        binding = ActivityCreateChallengeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        editChallengeId = intent.getStringExtra(EXTRA_CHALLENGE_ID)

        // 상단 바 제목 설정
        binding.appBar.tvAppBarTitle.setText(
            if (isEditMode()) R.string.challenge_edit_title
            else R.string.challenge_create_title
        )

        // 수정 모드면 버튼 문구 변경 후 기존 정보 불러오기
        if (isEditMode()) {
            binding.btnStartChallenge.setText(R.string.challenge_edit_save)
            loadChallengeForEdit()
        }

        // 뒤로가기 버튼
        binding.appBar.btnBack.setOnClickListener {
            finish()
        }

        // 시작일 선택 (이미 시작한 챌린지는 시작일 변경 불가)
        binding.tvStartDate.setOnClickListener {
            if (startDateLocked) {
                Toast.makeText(
                    this,
                    R.string.challenge_edit_start_locked,
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                showDatePicker(binding.tvStartDate)
            }
        }

        // 종료일 선택
        binding.tvEndDate.setOnClickListener {
            showDatePicker(binding.tvEndDate)
        }

// 목표 일수 초기 표시
        updateTargetDays()

// 목표 일수 감소
        binding.btnTargetMinus.setOnClickListener {
            targetDays = (targetDays - 1).coerceAtLeast(1)
            updateTargetDays()
        }

// 목표 일수 증가

        binding.btnTargetPlus.setOnClickListener {

            val maxDays = getMaxTargetDays()

            if (maxDays == null || targetDays < maxDays) {

                targetDays += 1
                updateTargetDays()

            } else {

                Toast.makeText(
                    this,
                    R.string.challenge_target_limit_error,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }


        // 초대 코드 공유하기
        binding.btnShareCode.setOnClickListener {
            shareInviteCode()
        }

        // 챌린지 시작하기 버튼
        binding.btnStartChallenge.setOnClickListener {

            // 입력한 챌린지 이름 가져오기
            val challengeName = binding.etChallengeName.text
                ?.toString()
                ?.trim()
                .orEmpty()

            val startDate = selectedStartDate
            val endDate = selectedEndDate
            val maxDays = getMaxTargetDays()

            // 이전 이름 오류 메시지 초기화
            binding.tilChallengeName.error = null

            when {

                // 1. 챌린지 이름이 비어 있는 경우
                challengeName.isBlank() -> {
                    binding.tilChallengeName.error =
                        getString(R.string.challenge_name_required)

                    binding.etChallengeName.requestFocus()
                }

                // 2. 시작일을 선택하지 않은 경우
                startDate == null -> {
                    Toast.makeText(
                        this,
                        R.string.challenge_start_date_required,
                        Toast.LENGTH_SHORT
                    ).show()
                }

                // 3. 종료일을 선택하지 않은 경우
                endDate == null -> {
                    Toast.makeText(
                        this,
                        R.string.challenge_end_date_required,
                        Toast.LENGTH_SHORT
                    ).show()
                }

                // 4. 종료일이 시작일보다 빠른 경우
                endDate < startDate -> {
                    Toast.makeText(
                        this,
                        R.string.challenge_date_order_error,
                        Toast.LENGTH_SHORT
                    ).show()
                }

                // 5. 목표 일수가 유효하지 않은 경우
                maxDays == null || targetDays !in 1..maxDays -> {
                    Toast.makeText(
                        this,
                        R.string.challenge_target_invalid,
                        Toast.LENGTH_SHORT
                    ).show()
                }

                // 6. 수정 모드면 기존 챌린지 수정
                isEditMode() -> {
                    updateChallenge(
                        title = challengeName,
                        startDate = startDate,
                        endDate = endDate,
                        targetDays = targetDays
                    )
                }

                // 7. 모든 입력값이 올바르면 Firestore에 저장
                else -> {
                    saveChallenge(
                        title = challengeName,
                        startDate = startDate,
                        endDate = endDate,
                        targetDays = targetDays
                    )
                }

            }
        }


    }

    private fun showDatePicker(target: TextView) {

        val today = Calendar.getInstance()

        val datePicker = DatePickerDialog(
            this,
            { _, year, month, day ->

                val selectedDate = String.format(
                    Locale.KOREA,
                    "%04d.%02d.%02d",
                    year,
                    month + 1,
                    day
                )

                if (target == binding.tvStartDate) {

                    // 시작일 저장
                    selectedStartDate = selectedDate
                    binding.tvStartDate.text = selectedDate

                    // 기존 종료일이 새 시작일보다 빠르면 초기화
                    if (selectedEndDate != null &&
                        selectedEndDate!! < selectedDate) {

                        selectedEndDate = null
                        binding.tvEndDate.setText(
                            R.string.challenge_end_date
                        )

                        Toast.makeText(
                            this,
                            R.string.challenge_date_reset,
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                } else if (target == binding.tvEndDate) {

                    // 종료일이 시작일보다 빠른 경우
                    if (selectedStartDate != null &&
                        selectedDate < selectedStartDate!!) {

                        Toast.makeText(
                            this,
                            R.string.challenge_date_order_error,
                            Toast.LENGTH_SHORT
                        ).show()

                    } else {

                        // 정상적인 종료일 저장
                        selectedEndDate = selectedDate
                        binding.tvEndDate.text = selectedDate
                    }
                }
                syncTargetDaysWithPeriod()
            },
            today.get(Calendar.YEAR),
            today.get(Calendar.MONTH),
            today.get(Calendar.DAY_OF_MONTH)
        )


        // 오늘 날짜의 00:00:00을 최소 선택 날짜로 설정
        val minCalendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // 종료일 선택 시 시작일보다 빠른 날짜를 선택할 수 없도록 제한
        if (target == binding.tvEndDate) {
            selectedStartDate?.let { startDate ->

                val parts = startDate.split('.')

                val startCalendar = Calendar.getInstance().apply {
                    set(
                        parts[0].toInt(),
                        parts[1].toInt() - 1,
                        parts[2].toInt(),
                        0, 0, 0
                    )
                    set(Calendar.MILLISECOND, 0)
                }

                // 시작일이 오늘보다 미래라면 시작일을 최소 날짜로 설정
                if (startCalendar.after(minCalendar)) {
                    minCalendar.timeInMillis = startCalendar.timeInMillis
                }
            }
        }

        // 최소 날짜 적용
        datePicker.datePicker.minDate = minCalendar.timeInMillis

        // 달력 표시
        datePicker.show()

    }

    private fun updateTargetDays() {
        binding.tvTargetDays.text = getString(
            R.string.challenge_target_days_format,
            targetDays
        )
    }

    private fun getMaxTargetDays(): Int? {

        // 시작일과 종료일이 모두 선택되어야 계산
        val startDate = selectedStartDate ?: return null
        val endDate = selectedEndDate ?: return null

        // yyyy.MM.dd 문자열을 날짜로 변환
        val dateFormat = SimpleDateFormat(
            "yyyy.MM.dd",
            Locale.KOREA
        ).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }

        val start = dateFormat.parse(startDate) ?: return null
        val end = dateFormat.parse(endDate) ?: return null

        // 시작일과 종료일을 모두 포함한 일수
        val diffMillis = end.time - start.time
        val totalDays = (diffMillis / 86_400_000L + 1).toInt()

        return totalDays.coerceAtLeast(1)
    }


    private fun syncTargetDaysWithPeriod() {

        val maxDays = getMaxTargetDays()

        if (maxDays != null && targetDays > maxDays) {
            targetDays = maxDays
        }

        updateTargetDays()
    }

    // 6자리 초대 코드 생성
    private fun generateInviteCode(): String {
        val characters = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = SecureRandom()

        return (1..6)
            .map { characters[random.nextInt(characters.length)] }
            .joinToString("")
    }

    // 챌린지 Firestore 저장
    private fun saveChallenge(
        title: String,
        startDate: String,
        endDate: String,
        targetDays: Int
    ) {
        // 로그인 여부 확인
        val uid = FirebaseAuth.getInstance().currentUser?.uid

        if (uid == null) {
            Toast.makeText(
                this,
                "로그인 후 챌린지를 생성할 수 있어요",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val db = FirebaseFirestore.getInstance()

        // 새로운 챌린지 문서 ID
        val challengeRef = db.collection("challenges").document()

        // 6자리 초대 코드
        val inviteCode = generateInviteCode()
        val codeRef = db.collection("inviteCodes").document(inviteCode)

        // 생성자를 첫 참여자로 등록
        val memberRef = challengeRef
            .collection("members")
            .document(uid)

        // Firestore에 저장할 챌린지 데이터
        val challengeData = hashMapOf<String, Any>(
            "title" to title,
            "startDate" to startDate.replace('.', '-'),
            "endDate" to endDate.replace('.', '-'),
            "targetDays" to targetDays,
            "inviteCode" to inviteCode,
            "createdBy" to uid,
            "createdAt" to FieldValue.serverTimestamp()
        )

        // 중복 클릭 방지
        binding.btnStartChallenge.isEnabled = false

        db.runTransaction { transaction ->

            // 초대 코드 중복 확인
            if (transaction.get(codeRef).exists()) {
                throw IllegalStateException(
                    "초대 코드가 중복됐어요. 다시 시도해 주세요."
                )
            }

            // 챌린지 저장
            transaction.set(challengeRef, challengeData)

            // 초대 코드와 챌린지 정보 연결
            transaction.set(
                codeRef,
                mapOf(
                    "challengeId" to challengeRef.id,
                    "title" to title
                )
            )


            // 생성자를 첫 참여자로 저장 (닉네임은 다른 참여자 순위에 표시)
            val memberData = mutableMapOf<String, Any>(
                "uid" to uid,
                "completedDays" to 0,
                "joinedAt" to FieldValue.serverTimestamp()
            )
            ChallengeMemberNickname.current()?.let {
                memberData[ChallengeMemberNickname.FIELD] = it
            }

            transaction.set(memberRef, memberData)

            inviteCode

        }.addOnSuccessListener { code ->

            // 저장 성공 후 초대 코드 표시
            binding.tvInviteCode.text = code
            createdInviteCode = code

            Toast.makeText(
                this,
                "챌린지 생성 완료!",
                Toast.LENGTH_LONG
            ).show()

            // 중복 생성 방지: 성공 후 버튼 비활성화 유지

        }.addOnFailureListener { exception ->

            binding.btnStartChallenge.isEnabled = true

            Log.e(
                "ChallengeCreate",
                "Firestore 저장 실패",
                exception
            )

            Toast.makeText(
                this,
                "저장에 실패했어요. 다시 시도해 주세요.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun isEditMode(): Boolean = editChallengeId != null

    // 수정 모드: 기존 챌린지 정보를 화면에 채우기
    private fun loadChallengeForEdit() {
        val challengeId = editChallengeId ?: return

        FirebaseFirestore.getInstance()
            .collection("challenges")
            .document(challengeId)
            .get()
            .addOnSuccessListener { document ->

                if (isFinishing || isDestroyed) {
                    return@addOnSuccessListener
                }

                if (!document.exists()) {
                    Toast.makeText(
                        this,
                        R.string.challenge_edit_load_failed,
                        Toast.LENGTH_SHORT
                    ).show()
                    finish()
                    return@addOnSuccessListener
                }

                // Firestore는 yyyy-MM-dd, 화면은 yyyy.MM.dd
                val start = document.getString("startDate")?.replace('-', '.')
                val end = document.getString("endDate")?.replace('-', '.')

                binding.etChallengeName.setText(document.getString("title").orEmpty())

                selectedStartDate = start
                selectedEndDate = end
                start?.let { binding.tvStartDate.text = it }
                end?.let { binding.tvEndDate.text = it }

                targetDays = (document.getLong("targetDays") ?: 1L)
                    .toInt()
                    .coerceAtLeast(1)
                updateTargetDays()

                // 오늘 이전에 시작한 챌린지는 시작일 고정
                val today = SimpleDateFormat("yyyy.MM.dd", Locale.KOREA)
                    .format(Calendar.getInstance().time)
                startDateLocked = start != null && start <= today

                // 초대 코드 표시 (공유하기 가능)
                document.getString("inviteCode")?.let { code ->
                    createdInviteCode = code
                    binding.tvInviteCode.text = code
                }
            }
            .addOnFailureListener { exception ->
                Log.e("ChallengeEdit", "챌린지 불러오기 실패", exception)
                Toast.makeText(
                    this,
                    R.string.challenge_edit_load_failed,
                    Toast.LENGTH_SHORT
                ).show()
                finish()
            }
    }

    // 수정 모드: 챌린지와 초대 코드 문서의 이름을 함께 수정
    private fun updateChallenge(
        title: String,
        startDate: String,
        endDate: String,
        targetDays: Int
    ) {
        val challengeId = editChallengeId ?: return
        val inviteCode = createdInviteCode ?: return

        val db = FirebaseFirestore.getInstance()
        val batch = db.batch()

        batch.update(
            db.collection("challenges").document(challengeId),
            mapOf(
                "title" to title,
                "startDate" to startDate.replace('.', '-'),
                "endDate" to endDate.replace('.', '-'),
                "targetDays" to targetDays
            )
        )

        batch.update(
            db.collection("inviteCodes").document(inviteCode),
            "title",
            title
        )

        // 중복 클릭 방지
        binding.btnStartChallenge.isEnabled = false

        batch.commit()
            .addOnSuccessListener {
                Toast.makeText(
                    applicationContext,
                    R.string.challenge_edit_saved,
                    Toast.LENGTH_SHORT
                ).show()
                finish()
            }
            .addOnFailureListener { exception ->
                binding.btnStartChallenge.isEnabled = true
                Log.e("ChallengeEdit", "챌린지 수정 실패", exception)
                Toast.makeText(
                    this,
                    R.string.challenge_edit_failed,
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    /**
     * 초대 코드를 카카오톡·문자 등 다른 앱으로 보내요. (암시적 Intent + 앱 선택 창)
     * 챌린지를 만들기 전에는 코드가 없으니 안내만 해요.
     */
    private fun shareInviteCode() {
        val code = createdInviteCode
        if (code == null) {
            Toast.makeText(this, R.string.challenge_share_need_create, Toast.LENGTH_SHORT).show()
            return
        }

        val challengeName = binding.etChallengeName.text?.toString()?.trim().orEmpty()
        val message = getString(R.string.challenge_share_message, challengeName, code)

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        startActivity(Intent.createChooser(sendIntent, getString(R.string.challenge_share_chooser)))
    }

    companion object {
        private const val EXTRA_CHALLENGE_ID = "challenge_id"

        // 챌린지 수정 화면
        fun editIntent(context: android.content.Context, challengeId: String) =
            Intent(context, CreateChallengeActivity::class.java)
                .putExtra(EXTRA_CHALLENGE_ID, challengeId)
    }
}
