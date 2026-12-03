package edu.sswu.jjanchall.ui.main

import android.content.Intent
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import edu.sswu.jjanchall.R
import edu.sswu.jjanchall.data.auth.AuthRepository
import edu.sswu.jjanchall.databinding.ActivityMainBinding
import edu.sswu.jjanchall.ui.challenge.ChallengeFragment
import edu.sswu.jjanchall.ui.home.HomeFragment
import edu.sswu.jjanchall.ui.login.LoginActivity
import edu.sswu.jjanchall.ui.record.RecordFragment
import edu.sswu.jjanchall.ui.setting.SettingFragment
import edu.sswu.jjanchall.util.applySystemBarsPadding
import edu.sswu.jjanchall.util.enableLightEdgeToEdge

/**
 * 메인 화면: 하단 탭 + 탭별 Fragment
 * - 탭 4개 Fragment를 처음에 한 번만 만들고, 탭을 누르면 보여주기/숨기기만 해요.
 *   (다른 탭에 갔다 와도 입력하던 내용·스크롤 위치가 그대로 남아요)
 * - 홈이 아닌 탭에서 뒤로가기를 누르면 홈 탭으로 돌아가요.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    /** 하단 탭 메뉴 id → 보여줄 Fragment */
    private val tabs: Map<Int, () -> Fragment> = linkedMapOf(
        R.id.tab_home to ::HomeFragment,
        R.id.tab_record to ::RecordFragment,
        R.id.tab_challenge to ::ChallengeFragment,
        R.id.tab_setting to ::SettingFragment,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!AuthRepository(this).isLoggedIn()) {
            goToLogin()
            return
        }

        // 상태바·내비게이션 바 투명 + 아이콘 어둡게 → 하단 탭 색이 이어지게
        enableLightEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        // 아래 여백은 하단 탭이 처리
        binding.root.applySystemBarsPadding(includeBottom = false)

        if (savedInstanceState == null) {
            addAllTabs()
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            showTab(item.itemId)
            true
        }
        binding.bottomNav.setOnItemReselectedListener { }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (binding.bottomNav.selectedItemId != R.id.tab_home) {
                    binding.bottomNav.selectedItemId = R.id.tab_home
                } else {
                    finish()
                }
            }
        })
    }

    /** 4개 탭 Fragment를 모두 붙이고 홈만 보이게 */
    private fun addAllTabs() {
        val transaction = supportFragmentManager.beginTransaction()
        tabs.forEach { (tabId, create) ->
            val fragment = create()
            transaction.add(R.id.fragment_container, fragment, tagOf(tabId))
            if (tabId != R.id.tab_home) transaction.hide(fragment)
        }
        transaction.commit()
    }

    private fun showTab(tabId: Int) {
        val transaction = supportFragmentManager.beginTransaction()
        tabs.keys.forEach { id ->
            val fragment = supportFragmentManager.findFragmentByTag(tagOf(id)) ?: return@forEach
            if (id == tabId) transaction.show(fragment) else transaction.hide(fragment)
        }
        transaction.commit()
    }

    private fun tagOf(tabId: Int) = "tab_$tabId"

    private fun goToLogin() {
        val intent = Intent(this, LoginActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        startActivity(intent)
        finish()
    }
}
