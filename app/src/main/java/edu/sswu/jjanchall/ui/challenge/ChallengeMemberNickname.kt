package edu.sswu.jjanchall.ui.challenge

import com.google.firebase.auth.FirebaseAuth
import edu.sswu.jjanchall.util.AuthValidator

/**
 * 챌린지 참여자 문서(members/{uid})에 함께 저장하는 닉네임
 *
 * 닉네임은 Firebase Auth의 displayName에 있지만, 이 값은 본인만 읽을 수 있어요.
 * 다른 참여자도 순위에서 볼 수 있도록 참여자 문서에 복사해 둬요.
 */
object ChallengeMemberNickname {

    const val FIELD = "nickname"

    /** 현재 로그인한 사용자의 닉네임 (형식이 맞지 않으면 null) */
    fun current(): String? =
        FirebaseAuth.getInstance().currentUser
            ?.displayName
            ?.trim()
            ?.takeIf { AuthValidator.isValidNickname(it) }
}
