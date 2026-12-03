package edu.sswu.jjanchall

import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * 개발용(debug) App Check: 디버그 토큰 방식
 * 처음 실행하면 Logcat에 "Enter this debug secret into the allow list..." 와 함께 토큰이 찍혀요.
 * 그 토큰을 Firebase 콘솔 > App Check > 앱(edu.sswu.jjanchall) > 디버그 토큰 관리에 등록하면
 * 그 기기에서 AI 리포트를 쓸 수 있어요.
 */
object AppCheckSetup {
    fun install() {
        FirebaseAppCheck.getInstance()
            .installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
    }
}
