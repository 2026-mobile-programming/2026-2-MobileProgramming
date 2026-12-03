package edu.sswu.jjanchall

import android.app.Application

/**
 * 앱 시작 시 한 번 실행되는 Application
 * - Firebase App Check 설정: AI 리포트(Firebase AI Logic)는 App Check 토큰이 있어야 호출돼요.
 *   빌드 종류마다 다른 확인 방식을 써요. (debug: 디버그 토큰, release: Play Integrity)
 */
class JjanChallApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppCheckSetup.install()
    }
}
