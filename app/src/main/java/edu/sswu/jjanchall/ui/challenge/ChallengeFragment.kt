package edu.sswu.jjanchall.ui.challenge

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import edu.sswu.jjanchall.R
import edu.sswu.jjanchall.databinding.FragmentChallengeBinding
import android.content.Intent
import edu.sswu.jjanchall.databinding.DialogJoinChallengeBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.core.widget.doAfterTextChanged
import android.widget.PopupMenu
import android.widget.Toast
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import com.google.firebase.firestore.FieldValue
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.AggregateSource


/** CHALLENGE-01 무지출 챌린지 탭 */
class ChallengeFragment : Fragment() {

    // Fragment는 화면(View)이 먼저 사라질 수 있어서 binding을 onDestroyView에서 비워요
    private var _binding: FragmentChallengeBinding? = null

    private var challengesListener: ListenerRegistration? = null

    private var challengeQueryVersion = 0

    // 수정 화면에서 돌아오면 목록을 다시 불러오기 (이름·기간 변경 반영)
    private var reloadOnResume = false
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentChallengeBinding.inflate(
            inflater, container, false
        )
        return binding.root
    }

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)
        binding.header.tvHeaderTitle.setText(R.string.challenge_title)

        // RecyclerView 설정
        binding.rvOngoingChallenges.layoutManager =
            LinearLayoutManager(requireContext())
        binding.rvCompletedChallenges.layoutManager =
            LinearLayoutManager(requireContext())

        // 지출 기록이 없어도 날짜가 지나면 성공 일수가 바뀌므로 탭을 열 때 다시 계산
        ChallengeProgressSync.sync(requireContext())

        // Firestore에서 내 챌린지 목록 불러오기
        observeMyChallenges()

        // 챌린지 만들기 화면으로 이동
        binding.btnCreateChallenge.setOnClickListener {
            val intent = Intent(
                requireContext(),
                CreateChallengeActivity::class.java
            )
            startActivity(intent)
        }

        // 초대 코드로 참여하기 다이얼로그 열기
        binding.btnJoinChallenge.setOnClickListener {
            showJoinChallengeDialog()
        }
    }


    override fun onResume() {
        super.onResume()

        // 챌린지 수정 후 돌아왔을 때 바뀐 정보로 목록 갱신
        if (reloadOnResume && _binding != null) {
            reloadOnResume = false
            observeMyChallenges()
        }
    }

    // 하단 탭은 Fragment를 숨겼다 보여주는 방식이라 탭이 다시 보일 때도 진행률 갱신
    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden && _binding != null) {
            ChallengeProgressSync.sync(requireContext())
        }
    }

    private fun observeMyChallenges() {

        val uid = FirebaseAuth.getInstance()
            .currentUser?.uid

        if (uid == null) {
            Toast.makeText(
                requireContext(),
                "로그인이 필요해요",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val db = FirebaseFirestore.getInstance()

        challengesListener?.remove()

        // 내가 참여자로 등록된 모든 챌린지 검색
        challengesListener = db.collectionGroup("members")
            .whereEqualTo("uid", uid)
            .addSnapshotListener { snapshot, error ->

                val viewBinding = _binding
                    ?: return@addSnapshotListener

                if (error != null) {
                    Log.e(
                        "ChallengeFragment",
                        "참여 챌린지 조회 실패",
                        error
                    )

                    Toast.makeText(
                        viewBinding.root.context,
                        "챌린지 목록을 불러오지 못했어요",
                        Toast.LENGTH_SHORT
                    ).show()

                    return@addSnapshotListener
                }

                val currentVersion = ++challengeQueryVersion

                val memberDocuments =
                    snapshot?.documents.orEmpty()

                // 참여 중인 챌린지가 없는 경우
                if (memberDocuments.isEmpty()) {
                    viewBinding.rvOngoingChallenges.adapter =
                        ChallengeAdapter(emptyList()) { }
                    viewBinding.rvCompletedChallenges.adapter =
                        CompletedChallengeAdapter(emptyList()) { }

                    showEmptyStates(
                        hasOngoing = false,
                        hasCompleted = false
                    )

                    return@addSnapshotListener
                }

                // 참여자 문서에서 상위 챌린지 문서를 찾기
                val memberMap = memberDocuments.associateBy {
                    it.reference.parent.parent?.id
                }

                val challengeTasks = memberDocuments.mapNotNull {
                    it.reference.parent.parent?.get()
                }

                // 챌린지 상세 정보 조회
                Tasks.whenAllSuccess<DocumentSnapshot>(
                    challengeTasks
                ).addOnSuccessListener { documents ->

                    val currentBinding = _binding
                        ?: return@addOnSuccessListener

                    if (currentVersion != challengeQueryVersion) {
                        return@addOnSuccessListener
                    }

                    // 존재하는 챌린지 문서만 사용
                    val validDocuments = documents.filter { document ->
                        document.exists() &&
                                document.getString("title") != null
                    }

                    // 종료일 다음 날부터 끝난 챌린지
                    val (completedDocuments, ongoingDocuments) =
                        validDocuments.partition { document ->
                            ChallengeProgress.isFinished(
                                document.getString("endDate")
                            )
                        }

                    // 끝난 챌린지: 최근에 끝난 순
                    val completedChallenges = completedDocuments
                        .sortedByDescending { it.getString("endDate").orEmpty() }
                        .map { document ->

                            val targetDays = (
                                    document.getLong("targetDays") ?: 1L
                                    ).toInt().coerceAtLeast(1)

                            val completedDays = (
                                    memberMap[document.id]
                                        ?.getLong("completedDays") ?: 0L
                                    ).toInt().coerceAtLeast(0)

                            CompletedChallengeUiModel(
                                id = document.id,
                                title = document.getString("title").orEmpty(),
                                completedDays = completedDays,
                                targetDays = targetDays,
                                isSuccess = ChallengeProgress.isSuccess(
                                    completedDays,
                                    targetDays
                                ),
                                isOwner = document.getString("createdBy") == uid
                            )
                        }

                    val completedAdapter =
                        CompletedChallengeAdapter(completedChallenges) { challenge ->
                            openChallengeDetail(challenge.id, challenge.title)
                        }

                    // 끝난 챌린지 꾹 누르기: 삭제(만든 사람) / 나가기(참여자)
                    completedAdapter.onChallengeLongClick = { challenge, anchor ->
                        showChallengeMenu(
                            anchor = anchor,
                            challengeId = challenge.id,
                            isOwner = challenge.isOwner,
                            canEdit = false
                        )
                    }

                    currentBinding.rvCompletedChallenges.adapter = completedAdapter

                    // 진행 중인 챌린지: 종료일이 가까운 순
                    val challenges = ongoingDocuments
                        .sortedBy { it.getString("endDate").orEmpty() }
                        .mapNotNull { document ->

                        if (!document.exists()) {
                            return@mapNotNull null
                        }

                        val title = document.getString("title")
                            ?: return@mapNotNull null

                        val targetDays = (
                                document.getLong("targetDays") ?: 1L
                                ).toInt().coerceAtLeast(1)

                        val completedDays = (
                                memberMap[document.id]
                                    ?.getLong("completedDays") ?: 0L
                                ).toInt().coerceAtLeast(0)

                        val endDate = document.getString("endDate")

                        ChallengeCardUiModel(
                            id = document.id,
                            title = title,
                            dDay = getChallengeDday(endDate),
                            completedDays = completedDays,
                            targetDays = targetDays,
                            progressText =
                                "나 $completedDays / ${targetDays}일",
                            participantsText = "참여 중",
                            isOwner = document.getString("createdBy") == uid
                        )
                    }


// RecyclerView에 실제 챌린지 표시
                    val adapter = ChallengeAdapter(challenges) { challenge ->
                        openChallengeDetail(challenge.id, challenge.title)
                    }

                    // 진행 중 챌린지 꾹 누르기: 수정·삭제(만든 사람) / 나가기(참여자)
                    adapter.onChallengeLongClick = { challenge, anchor ->
                        showChallengeMenu(
                            anchor = anchor,
                            challengeId = challenge.id,
                            isOwner = challenge.isOwner,
                            canEdit = true
                        )
                    }

                    currentBinding.rvOngoingChallenges.adapter = adapter

                    showEmptyStates(
                        hasOngoing = challenges.isNotEmpty(),
                        hasCompleted = completedChallenges.isNotEmpty()
                    )

                    // 각 챌린지의 실제 참여 인원수 조회
                    challenges.forEach { challenge ->

                        db.collection("challenges")
                            .document(challenge.id)
                            .collection("members")
                            .count()
                            .get(AggregateSource.SERVER)
                            .addOnSuccessListener { snapshot ->

                                // 이전 화면이나 오래된 조회 결과라면 무시
                                if (
                                    _binding?.rvOngoingChallenges?.adapter !== adapter ||
                                    currentVersion != challengeQueryVersion
                                ) {
                                    return@addOnSuccessListener
                                }

                                // 실제 참여 인원수 반영
                                adapter.updateParticipantCount(
                                    challenge.id,
                                    snapshot.count
                                )
                            }
                            .addOnFailureListener { exception ->

                                Log.e(
                                    "ChallengeFragment",
                                    "참여 인원수 조회 실패",
                                    exception
                                )
                            }
                    }

                }.addOnFailureListener { exception ->

                    if (_binding == null ||
                        currentVersion != challengeQueryVersion
                    ) {
                        return@addOnFailureListener
                    }

                    Log.e(
                        "ChallengeFragment",
                        "챌린지 정보 조회 실패",
                        exception
                    )

                    Toast.makeText(
                        requireContext(),
                        "챌린지 정보를 불러오지 못했어요",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
    }

    /**
     * 챌린지 카드를 꾹 눌렀을 때 나오는 메뉴
     * - 만든 사람: (진행 중이면) 수정 + 삭제
     * - 초대로 참여한 사람: 나가기
     */
    private fun showChallengeMenu(
        anchor: View,
        challengeId: String,
        isOwner: Boolean,
        canEdit: Boolean
    ) {
        val popup = PopupMenu(requireContext(), anchor)

        if (isOwner) {
            if (canEdit) {
                popup.menu.add(0, MENU_EDIT, 0, R.string.challenge_menu_edit)
            }
            popup.menu.add(0, MENU_DELETE, 1, R.string.challenge_menu_delete)
        } else {
            popup.menu.add(0, MENU_LEAVE, 0, R.string.challenge_menu_leave)
        }

        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                MENU_EDIT -> {
                    reloadOnResume = true
                    startActivity(
                        CreateChallengeActivity.editIntent(requireContext(), challengeId)
                    )
                }
                MENU_DELETE -> confirmDeleteChallenge(challengeId)
                MENU_LEAVE -> confirmLeaveChallenge(challengeId)
            }
            true
        }

        popup.show()
    }

    // 삭제 확인 창
    private fun confirmDeleteChallenge(challengeId: String) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.challenge_delete_title)
            .setMessage(R.string.challenge_delete_message)
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(R.string.challenge_menu_delete) { _, _ ->
                deleteChallenge(challengeId)
            }
            .show()
    }

    // 나가기 확인 창
    private fun confirmLeaveChallenge(challengeId: String) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.challenge_leave_title)
            .setMessage(R.string.challenge_leave_message)
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(R.string.challenge_menu_leave) { _, _ ->
                leaveChallenge(challengeId)
            }
            .show()
    }

    /**
     * 챌린지 삭제 (만든 사람만)
     * 참여자 정보 → 초대 코드 → 챌린지 문서를 한 번에(batch) 삭제해요.
     */
    private fun deleteChallenge(challengeId: String) {
        val appContext = requireContext().applicationContext
        val db = FirebaseFirestore.getInstance()
        val challengeRef = db.collection("challenges").document(challengeId)

        challengeRef.get()
            .continueWithTask { challengeTask ->
                val inviteCode = challengeTask.result?.getString("inviteCode")

                challengeRef.collection("members").get()
                    .continueWithTask { membersTask ->
                        val batch = db.batch()

                        // 모든 참여자 정보 삭제
                        membersTask.result?.documents?.forEach { member ->
                            batch.delete(member.reference)
                        }

                        // 초대 코드 삭제
                        if (!inviteCode.isNullOrBlank()) {
                            batch.delete(
                                db.collection("inviteCodes").document(inviteCode)
                            )
                        }

                        // 챌린지 삭제
                        batch.delete(challengeRef)
                        batch.commit()
                    }
            }
            .addOnSuccessListener {
                Toast.makeText(appContext, R.string.challenge_deleted, Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { exception ->
                Log.e("ChallengeFragment", "챌린지 삭제 실패", exception)
                Toast.makeText(appContext, R.string.challenge_delete_failed, Toast.LENGTH_SHORT).show()
            }
    }

    // 챌린지 나가기 (내 참여 정보만 삭제)
    private fun leaveChallenge(challengeId: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val appContext = requireContext().applicationContext

        FirebaseFirestore.getInstance()
            .collection("challenges")
            .document(challengeId)
            .collection("members")
            .document(uid)
            .delete()
            .addOnSuccessListener {
                Toast.makeText(appContext, R.string.challenge_left, Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { exception ->
                Log.e("ChallengeFragment", "챌린지 나가기 실패", exception)
                Toast.makeText(appContext, R.string.challenge_leave_failed, Toast.LENGTH_SHORT).show()
            }
    }

    // 챌린지 상세 화면으로 이동
    private fun openChallengeDetail(challengeId: String, title: String) {
        val intent = Intent(
            requireContext(),
            ChallengeDetailActivity::class.java
        )
        intent.putExtra("challenge_id", challengeId)
        intent.putExtra("challenge_title", title)
        startActivity(intent)
    }

    // 목록이 비어 있으면 안내 문구 표시
    private fun showEmptyStates(hasOngoing: Boolean, hasCompleted: Boolean) {
        val viewBinding = _binding ?: return
        viewBinding.tvEmptyOngoing.visibility =
            if (hasOngoing) View.GONE else View.VISIBLE
        viewBinding.tvEmptyCompleted.visibility =
            if (hasCompleted) View.GONE else View.VISIBLE
    }

    private fun getChallengeDday(endDate: String?): String {

        if (endDate == null) return ""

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

    override fun onDestroyView() {
        challengesListener?.remove()
        challengeQueryVersion++
        challengesListener = null

        super.onDestroyView()
        binding.rvOngoingChallenges.adapter = null
        binding.rvCompletedChallenges.adapter = null
        _binding = null
    }


    private fun showJoinChallengeDialog() {

        val dialogBinding = DialogJoinChallengeBinding.inflate(
            layoutInflater
        )

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setView(dialogBinding.root)
            .create()

        val db = FirebaseFirestore.getInstance()

        // 현재 입력값으로 찾은 챌린지 ID
        var foundChallengeId: String? = null
        var foundInviteCode: String? = null

        // 이전 조회 결과가 뒤늦게 도착하는 문제 방지
        var requestVersion = 0

        // 처음에는 찾은 챌린지 숨기기
        dialogBinding.layoutFoundChallenge.visibility = View.GONE

        // 입력한 코드로 실제 Firestore 조회
        dialogBinding.etInviteCode.doAfterTextChanged { editable ->

            val enteredCode = editable
                ?.toString()
                ?.trim()
                ?.uppercase()
                .orEmpty()

            dialogBinding.tilInviteCode.error = null

            foundChallengeId = null
            foundInviteCode = null
            dialogBinding.layoutFoundChallenge.visibility = View.GONE

            requestVersion++
            val currentVersion = requestVersion

            // 영문·숫자 6자리가 아니면 조회하지 않음
            if (!enteredCode.matches(Regex("[A-Z0-9]{6}"))) {
                return@doAfterTextChanged
            }


            // 초대 코드로 챌린지 정보 조회
            db.collection("inviteCodes")
                .document(enteredCode)
                .get()
                .addOnSuccessListener codeResult@{ codeDocument ->

                    if (!dialog.isShowing ||
                        currentVersion != requestVersion
                    ) {
                        return@codeResult
                    }

                    val challengeId =
                        codeDocument.getString("challengeId")
                            ?: return@codeResult

                    val title = codeDocument.getString("title")

                    if (title != null) {
                        // 새로 생성한 챌린지: 초대 코드 문서에서 이름 조회
                        foundChallengeId = challengeId
                        foundInviteCode = enteredCode

                        dialogBinding.tvFoundChallenge.text = title
                        dialogBinding.layoutFoundChallenge.visibility =
                            View.VISIBLE

                    } else {
                        // 기존 챌린지: title 필드가 없으므로 이전 방식으로 조회
                        db.collection("challenges")
                            .document(challengeId)
                            .get()
                            .addOnSuccessListener oldChallenge@{ document ->

                                if (!dialog.isShowing ||
                                    currentVersion != requestVersion
                                ) {
                                    return@oldChallenge
                                }

                                if (!document.exists() ||
                                    document.getString("inviteCode") != enteredCode
                                ) {
                                    return@oldChallenge
                                }

                                val oldTitle = document.getString("title")
                                    ?: return@oldChallenge

                                foundChallengeId = challengeId
                                foundInviteCode = enteredCode

                                dialogBinding.tvFoundChallenge.text = oldTitle
                                dialogBinding.layoutFoundChallenge.visibility =
                                    View.VISIBLE
                            }
                            .addOnFailureListener {
                                if (dialog.isShowing &&
                                    currentVersion == requestVersion
                                ) {
                                    dialogBinding.tilInviteCode.error =
                                        getString(R.string.challenge_join_lookup_failed)
                                }
                            }
                    }
                }
                .addOnFailureListener {
                    if (dialog.isShowing &&
                        currentVersion == requestVersion
                    ) {
                        dialogBinding.tilInviteCode.error =
                            getString(R.string.challenge_join_lookup_failed)
                    }
                }

        }
            // 취소 버튼
            dialogBinding.btnCancelJoin.setOnClickListener {
                dialog.dismiss()
            }

            // 실제 챌린지 참여하기
            dialogBinding.btnConfirmJoin.setOnClickListener {

                val enteredCode = dialogBinding.etInviteCode.text
                    ?.toString()
                    ?.trim()
                    ?.uppercase()
                    .orEmpty()

                val uid = FirebaseAuth.getInstance().currentUser?.uid
                val challengeId = foundChallengeId

                dialogBinding.tilInviteCode.error = null

                when {
                    enteredCode.isBlank() -> {
                        dialogBinding.tilInviteCode.error =
                            getString(R.string.challenge_join_code_required)
                    }

                    !enteredCode.matches(Regex("[A-Z0-9]{6}")) -> {
                        dialogBinding.tilInviteCode.error =
                            getString(R.string.challenge_join_code_invalid)
                    }

                    uid == null -> {
                        Toast.makeText(
                            requireContext(),
                            R.string.challenge_join_login_required,
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    challengeId == null ||
                            foundInviteCode != enteredCode -> {

                        dialogBinding.tilInviteCode.error =
                            getString(R.string.challenge_join_code_not_found)
                    }

                    else -> {

                        val challengeRef = db.collection("challenges")
                            .document(challengeId)

                        val memberRef = challengeRef
                            .collection("members")
                            .document(uid)

                        // 중복 클릭 방지
                        dialogBinding.btnConfirmJoin.isEnabled = false

                        db.runTransaction { transaction ->


                            val codeRef = db.collection("inviteCodes")
                                .document(enteredCode)

                            // 초대 코드가 실제 챌린지와 연결되는지 재확인
                            val codeDocument = transaction.get(codeRef)

                            if (!codeDocument.exists() ||
                                codeDocument.getString("challengeId") != challengeId) {
                                throw IllegalStateException("Invalid invite code")
                            }


                            // 이미 참여했는지 확인
                            val existingMember =
                                transaction.get(memberRef)

                            if (existingMember.exists()) {
                                false
                            } else {
                                // 닉네임은 다른 참여자 순위에 표시
                                val memberData = mutableMapOf<String, Any>(
                                    "uid" to uid,
                                    "completedDays" to 0,
                                    "joinedAt" to FieldValue.serverTimestamp(),
                                    "joinCode" to enteredCode
                                )
                                ChallengeMemberNickname.current()?.let {
                                    memberData[ChallengeMemberNickname.FIELD] = it
                                }

                                transaction.set(memberRef, memberData)


                                true
                            }

                        }.addOnSuccessListener { joined ->

                            if (!dialog.isShowing) {
                                return@addOnSuccessListener
                            }

                            Toast.makeText(
                                requireContext(),
                                if (joined) {
                                    R.string.challenge_join_success
                                } else {
                                    R.string.challenge_join_already_member
                                },
                                Toast.LENGTH_SHORT
                            ).show()

                            dialog.dismiss()

                        }.addOnFailureListener {

                            if (dialog.isShowing) {
                                dialogBinding.btnConfirmJoin.isEnabled = true

                                Toast.makeText(
                                    requireContext(),
                                    R.string.challenge_join_failed,
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                }
            }
            dialog.show()
        }

    
    companion object {
        private const val MENU_EDIT = 1
        private const val MENU_DELETE = 2
        private const val MENU_LEAVE = 3
    }
}
