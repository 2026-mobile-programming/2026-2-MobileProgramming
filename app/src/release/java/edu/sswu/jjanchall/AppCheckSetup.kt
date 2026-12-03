package edu.sswu.jjanchall

import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/**
 * 출시용(release) App Check: Play Integrity
 * Play 스토어에서 받은 진짜 짠챌 앱인지 Google이 확인해 줘요.
 * Firebase 콘솔 > App Check > 앱(edu.sswu.jjanchall)을 Play Integrity로 등록하고
 * 업로드 키와 Play 앱 서명 키의 SHA-256 지문을 넣어야 해요.
 */
object AppCheckSetup {
    fun install() {
        FirebaseAppCheck.getInstance()
            .installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
    }
}
