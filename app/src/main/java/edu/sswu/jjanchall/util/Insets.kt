package edu.sswu.jjanchall.util

import android.graphics.Color
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * 화면을 상태바·내비게이션바 밑까지 채우고, 시스템 바 아이콘은 항상 어둡게 해요.
 *
 * 그냥 enableEdgeToEdge()를 쓰면 휴대폰이 다크 모드일 때 아이콘이 흰색이 돼서
 * 짠챌의 흰 배경 위에서 시계·배터리가 안 보여요. (짠챌은 라이트 모드만 써요)
 * 모든 화면의 onCreate에서 setContentView 전에 호출하고,
 * 루트 뷰에는 applySystemBarsPadding()을 같이 써요.
 */
fun ComponentActivity.enableLightEdgeToEdge() {
    enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        // 안드로이드 8.0은 어두운 내비게이션 아이콘을 못 써서 반투명 회색 배경으로 대신해요
        navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, NAV_BAR_FALLBACK_SCRIM),
    )
}

private val NAV_BAR_FALLBACK_SCRIM = Color.argb(0x80, 0x1B, 0x1B, 0x1B)

/**
 * 화면이 상태바·내비게이션바·키보드 밑으로 들어가지 않도록 여백을 넣어요.
 * (enableLightEdgeToEdge()를 쓴 화면의 루트 뷰에서 호출)
 *
 * @param includeBottom 아래쪽(내비게이션 바·키보드) 여백도 넣을지.
 *   하단 탭이 있는 화면은 하단 탭이 직접 내비게이션 바 영역을 채우므로 false로 써요.
 */
fun View.applySystemBarsPadding(includeBottom: Boolean = true) {
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
        val bottom = if (includeBottom) maxOf(bars.bottom, ime.bottom) else 0
        v.setPadding(bars.left, bars.top, bars.right, bottom)
        insets
    }
}
